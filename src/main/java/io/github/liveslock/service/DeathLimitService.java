package io.github.liveslock.service;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import io.github.liveslock.LifeLockPlugin;
import io.github.liveslock.config.ConfigService;
import io.github.liveslock.config.Settings;
import io.github.liveslock.data.PlayerDataStore;
import io.github.liveslock.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

public final class DeathLimitService {

    private final LifeLockPlugin plugin;
    private final ConfigService configService;
    private final LanguageService languageService;
    private final PlayerDataStore playerDataStore;
    private final PlayerDisplayService playerDisplayService;
    private final Set<UUID> managedSpectators = new HashSet<>();

    public DeathLimitService(LifeLockPlugin plugin, ConfigService configService, LanguageService languageService, PlayerDataStore playerDataStore,
                             PlayerDisplayService playerDisplayService) {
        this.plugin = plugin;
        this.configService = configService;
        this.languageService = languageService;
        this.playerDataStore = playerDataStore;
        this.playerDisplayService = playerDisplayService;
    }

    public DeathResult registerDeath(Player player) {
        playerDataStore.remember(player);
        Settings settings = configService.settings();
        UUID uuid = player.getUniqueId();

        if (!shouldTrack(player)) {
            return new DeathResult(uuid, player.getName(), getDeaths(uuid), getRemainingLives(uuid), shouldLock(player));
        }

        int updatedDeaths = playerDataStore.incrementDeaths(uuid);
        int remaining = Math.max(0, settings.gameplay().maxDeaths() - updatedDeaths);
        boolean locked = updatedDeaths >= settings.gameplay().maxDeaths();

        playerDisplayService.updatePlayer(player);
        sendPlayer(player, "messages.life-lost",
            "<gray>Your life slips away. <white>{remaining}</white> lives remain.</gray>",
            placeholders(player.getName(), updatedDeaths, remaining));

        if (!locked && remaining == 1) {
            playLastLifeEffects(player);
        } else if (!locked && remaining <= settings.gameplay().warningThreshold()) {
            playWarningEffects(player, remaining);
        }
        if (locked) {
            playerDataStore.incrementEliminations(uuid);
            broadcastEliminatedTitle(player.getName());
        }

        return new DeathResult(uuid, player.getName(), updatedDeaths, remaining, locked);
    }

    public void applyRespawnState(Player player) {
        if (!shouldLock(player)) {
            return;
        }

        int delay = configService.settings().gameplay().spectatorDelayTicks();
        Bukkit.getScheduler().runTaskLater(plugin, () -> forceSpectator(player), delay);
    }

    public void applyOnlineStates() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            syncPlayerState(player);
        }
    }

    public void handleJoin(Player player) {
        playerDataStore.remember(player);
        syncPlayerState(player);
        playerDisplayService.updateAllPlayers();
    }

    public void syncPlayerState(Player player) {
        playerDataStore.remember(player);
        player.setInvulnerable(isPluginEnabled() && isGodMode(player));
        playerDisplayService.updatePlayer(player);

        if (!isPluginEnabled()) {
            if (managedSpectators.contains(player.getUniqueId())) {
                restorePlayer(player);
            }
            return;
        }

        if (shouldLock(player)) {
            forceSpectator(player);
            return;
        }

        if (managedSpectators.contains(player.getUniqueId())) {
            restorePlayer(player);
        }
    }

    public void forceSpectator(Player player) {
        if (!player.isOnline() || !shouldLock(player)) {
            return;
        }

        UUID uuid = player.getUniqueId();
        boolean newlyManaged = managedSpectators.add(uuid);
        boolean changedMode = player.getGameMode() != GameMode.SPECTATOR;
        if (changedMode) {
            player.setGameMode(GameMode.SPECTATOR);
        }

        if (newlyManaged || changedMode) {
            playLockedEffects(player);
            sendPlayer(player, "messages.locked-reminder",
                "<gray>Your lives are spent. Spectator mode keeps you among the dead.</gray>");
        }
    }

    public void restorePlayer(Player player) {
        if (!player.isOnline()) {
            return;
        }

        boolean restoredManagedState = managedSpectators.remove(player.getUniqueId());
        if (!restoredManagedState) {
            return;
        }

        if (player.getGameMode() == GameMode.SPECTATOR) {
            player.setGameMode(parseGameMode(configService.settings().gameplay().restoredGameMode()));
        }
        playRestoredEffects(player);
    }

    public void sendLockedReminder(Player player) {
        sendPlayer(player, "messages.locked-reminder",
            "<gray>Your lives are spent. Spectator mode keeps you among the dead.</gray>");
    }

    public boolean shouldPreventGamemodeChange(Player player, GameMode newGameMode) {
        return shouldLock(player)
            && configService.settings().gameplay().lockPlayersInSpectator()
            && newGameMode != GameMode.SPECTATOR;
    }

    public boolean isPluginEnabled() {
        return configService.settings().gameplay().enabled();
    }

    public boolean isGodMode(Player player) {
        return isGodMode(player.getUniqueId());
    }

    public boolean isGodMode(UUID uuid) {
        return playerDataStore.isGodMode(uuid);
    }

    public void setPluginEnabled(boolean enabled) {
        configService.settings().gameplay().setEnabled(enabled);
        applyOnlineStates();
    }

    public boolean shouldTrack(Player player) {
        return isPluginEnabled()
            && !player.hasPermission(configService.settings().gameplay().bypassPermission())
            && !isGodMode(player)
            && player.getGameMode() != GameMode.SPECTATOR;
    }

    public boolean shouldLock(Player player) {
        return isPluginEnabled()
            && !player.hasPermission(configService.settings().gameplay().bypassPermission())
            && !isGodMode(player)
            && isLocked(player.getUniqueId());
    }

    public boolean isLocked(UUID uuid) {
        return getDeaths(uuid) >= configService.settings().gameplay().maxDeaths();
    }

    public int getDeaths(UUID uuid) {
        return playerDataStore.getDeaths(uuid);
    }

    public int getRemainingLives(UUID uuid) {
        return Math.max(0, configService.settings().gameplay().maxDeaths() - getDeaths(uuid));
    }

    public String status(UUID uuid) {
        return switch (statusKey(uuid)) {
            case "disabled" -> "Disabled";
            case "godmode" -> "Godmode";
            case "last_life" -> "Last Life";
            case "eliminated" -> "Eliminated";
            default -> "Active";
        };
    }

    public String localizedStatus(org.bukkit.OfflinePlayer viewer, UUID uuid) {
        return languageService.translate(viewer, "status." + statusKey(uuid), status(uuid));
    }

    private String statusKey(UUID uuid) {
        if (!isPluginEnabled()) {
            return "disabled";
        }
        if (isGodMode(uuid)) {
            return "godmode";
        }
        if (getRemainingLives(uuid) == 1) {
            return "last_life";
        }
        if (isLocked(uuid)) {
            return "eliminated";
        }
        return "active";
    }

    public Set<UUID> eliminatedPlayers() {
        return playerDataStore.eliminatedPlayers(configService.settings().gameplay().maxDeaths());
    }

    public void setDeaths(Player player, int deaths) {
        playerDataStore.remember(player);
        setDeaths(player.getUniqueId(), deaths);
    }

    public void setDeaths(UUID uuid, int deaths) {
        playerDataStore.setDeaths(uuid, deaths);
        syncIfOnline(uuid);
    }

    public void addDeaths(Player player, int amount) {
        playerDataStore.remember(player);
        setDeaths(player.getUniqueId(), getDeaths(player.getUniqueId()) + amount);
    }

    public void setRemainingLives(Player player, int remainingLives) {
        playerDataStore.remember(player);
        setRemainingLives(player.getUniqueId(), remainingLives);
    }

    public void setRemainingLives(UUID uuid, int remainingLives) {
        int clampedLives = Math.max(0, Math.min(configService.settings().gameplay().maxDeaths(), remainingLives));
        setDeaths(uuid, configService.settings().gameplay().maxDeaths() - clampedLives);
    }

    public void adjustRemainingLives(UUID uuid, int delta) {
        setRemainingLives(uuid, getRemainingLives(uuid) + delta);
    }

    public void resetPlayer(Player player) {
        playerDataStore.remember(player);
        resetPlayer(player.getUniqueId());
    }

    public void resetPlayer(UUID uuid) {
        playerDataStore.reset(uuid);
        syncIfOnline(uuid);
    }

    public void setGodMode(Player player, boolean enabled) {
        playerDataStore.remember(player);
        setGodMode(player.getUniqueId(), enabled);
    }

    public void setGodMode(UUID uuid, boolean enabled) {
        playerDataStore.setGodMode(uuid, enabled);
        syncIfOnline(uuid);
    }

    public boolean toggleGodMode(Player player) {
        playerDataStore.remember(player);
        return toggleGodMode(player.getUniqueId());
    }

    public boolean toggleGodMode(UUID uuid) {
        boolean enabled = playerDataStore.toggleGodMode(uuid);
        syncIfOnline(uuid);
        return enabled;
    }

    public void revivePlayer(UUID uuid) {
        playerDataStore.setGodMode(uuid, false);
        setRemainingLives(uuid, 1);
        playerDataStore.incrementRevivals(uuid);
    }

    public void broadcastEliminatedTitle(String playerName) {
        showGlobalTitle(
            "titles.global-eliminated.title",
            "<gradient:#fda4af:#fecdd3>{player} Was Eliminated</gradient>",
            "titles.global-eliminated.subtitle",
            "<gray>Their final life has been claimed.</gray>",
            Map.of("player", playerName)
        );
    }

    public void broadcastRevivedTitle(String playerName) {
        showGlobalTitle(
            "titles.global-revived.title",
            "<gradient:#a7f3d0:#c4b5fd>{player} Was Revived</gradient>",
            "titles.global-revived.subtitle",
            "<gray>The altar has restored a life once lost.</gray>",
            Map.of("player", playerName)
        );
    }

    public void playGlobalDeathSound() {
        if (!isPluginEnabled()) {
            return;
        }

        Settings.Sounds sounds = configService.settings().effects().sounds();
        if (!sounds.enabled() || !sounds.globalDeathEnabled()) {
            return;
        }

        Sound sound = parseSound(sounds.globalDeathSound());
        if (sound == null) {
            return;
        }

        for (Player online : Bukkit.getOnlinePlayers()) {
            online.playSound(online.getLocation(), sound, sounds.globalDeathVolume(), sounds.globalDeathPitch());
        }
    }

    public Component buildDeathBroadcast(DeathResult result) {
        return Text.parse(languageService.translate(Bukkit.getPlayer(result.uuid()), "messages.death-broadcast",
            "<gray><white>{player}</white> died. <white>{remaining}</white> lives remain.</gray>"),
            Bukkit.getPlayer(result.uuid()),
            placeholders(result.playerName(), result.deaths(), result.remaining()));
    }

    public void broadcastDeathMessage(DeathResult result) {
        Map<String, String> placeholders = placeholders(result.playerName(), result.deaths(), result.remaining());
        for (Player online : Bukkit.getOnlinePlayers()) {
            Text.sendPlain(online, languageService.translate(online, "messages.death-broadcast",
                "<gray><white>{player}</white> died. <white>{remaining}</white> lives remain.</gray>"), placeholders);
        }
    }

    public void previewWarning(Player player, int remaining) {
        playWarningEffects(player, remaining);
    }

    public void previewLastLife(Player player) {
        playLastLifeEffects(player);
    }

    public void previewElimination(Player player, String playerName) {
        playLockedEffects(player);
        broadcastEliminatedTitle(playerName);
    }

    public void previewRevival(Player player, String playerName) {
        playRestoredEffects(player);
        broadcastRevivedTitle(playerName);
    }

    public void previewConfiguredSound(Player player, String soundName) {
        playSound(player, soundName);
    }

    private void playWarningEffects(Player player, int remaining) {
        Settings settings = configService.settings();
        if (settings.effects().titles().enabled()) {
            player.showTitle(Title.title(
                Text.parse(languageService.translate(player, "titles.warning.title",
                    "<gradient:#f9a8d4:#fdba74>Life Fractured</gradient>"), player, Map.of("remaining", String.valueOf(remaining))),
                Text.parse(languageService.translate(player, "titles.warning.subtitle",
                    "<gray><white>{remaining}</white> lives still remain. Hold yourself together.</gray>"), player, Map.of("remaining", String.valueOf(remaining)))
            ));
        }
        playSound(player, settings.effects().sounds().warningSound());
        spawnParticle(player, settings.effects().particles().warningParticle());
    }

    private void playLastLifeEffects(Player player) {
        Settings settings = configService.settings();
        if (settings.effects().titles().enabled()) {
            player.showTitle(Title.title(
                Text.parse(languageService.translate(player, "titles.last-life.title",
                    "<gradient:#fb7185:#ef4444>Last Life</gradient>"), player, Map.of("remaining", "1")),
                Text.parse(languageService.translate(player, "titles.last-life.subtitle",
                    "<gray>Only one life remains. Guard it well.</gray>"), player, Map.of("remaining", "1"))
            ));
        }
        playSound(player, settings.effects().sounds().lastLifeSound());
        spawnParticle(player, settings.effects().particles().warningParticle());
    }

    private void playLockedEffects(Player player) {
        Settings settings = configService.settings();
        if (settings.effects().titles().enabled()) {
            player.showTitle(Title.title(
                Text.parse(languageService.translate(player, "titles.locked.title",
                    "<gradient:#fda4af:#f9a8d4>Soul Severed</gradient>"), player),
                Text.parse(languageService.translate(player, "titles.locked.subtitle",
                    "<gray>Your last life is gone. The grave keeps you as a watcher.</gray>"), player)
            ));
        }
        playSound(player, settings.effects().sounds().lockedSound());
        spawnParticle(player, settings.effects().particles().lockedParticle());
    }

    private void playRestoredEffects(Player player) {
        Settings settings = configService.settings();
        if (settings.effects().titles().enabled()) {
            player.showTitle(Title.title(
                Text.parse(languageService.translate(player, "titles.restored.title",
                    "<gradient:#a7f3d0:#bae6fd>Life Returned</gradient>"), player),
                Text.parse(languageService.translate(player, "titles.restored.subtitle",
                    "<gray>The altar has called your soul back to the living.</gray>"), player)
            ));
        }
        playSound(player, settings.effects().sounds().restoredSound());
        spawnParticle(player, settings.effects().particles().restoredParticle());
    }

    private void playSound(Player player, String soundName) {
        Settings.Sounds sounds = configService.settings().effects().sounds();
        if (!sounds.enabled()) {
            return;
        }

        Sound sound = parseSound(soundName);
        if (sound != null) {
            player.playSound(player.getLocation(), sound, sounds.volume(), sounds.pitch());
        }
    }

    private void showGlobalTitle(String titleKey, String titleFallback, String subtitleKey, String subtitleFallback,
                                 Map<String, String> placeholders) {
        if (!configService.settings().effects().titles().enabled()) {
            return;
        }

        for (Player online : Bukkit.getOnlinePlayers()) {
            online.showTitle(Title.title(
                Text.parse(languageService.translate(online, titleKey, titleFallback), online, placeholders),
                Text.parse(languageService.translate(online, subtitleKey, subtitleFallback), online, placeholders)
            ));
        }
    }

    private void spawnParticle(Player player, String particleName) {
        Settings.Particles particles = configService.settings().effects().particles();
        if (!particles.enabled()) {
            return;
        }

        Particle particle = parseParticle(particleName);
        if (particle != null) {
            player.getWorld().spawnParticle(particle, player.getLocation().add(0.0D, 1.0D, 0.0D), particles.count(), 0.6D, 0.8D, 0.6D, 0.02D);
        }
    }

    private Map<String, String> placeholders(String playerName, int deaths, int remaining) {
        return Map.of(
            "player", playerName,
            "deaths", String.valueOf(deaths),
            "max_deaths", String.valueOf(configService.settings().gameplay().maxDeaths()),
            "remaining", String.valueOf(remaining),
            "status", statusForPlaceholder(playerName)
        );
    }

    private String statusForPlaceholder(String playerName) {
        UUID uuid = playerDataStore.findUuidByName(playerName).orElse(null);
        if (uuid == null) {
            Player online = Bukkit.getPlayerExact(playerName);
            if (online != null) {
                uuid = online.getUniqueId();
            }
        }
        return uuid == null ? "Unknown" : localizedStatus(Bukkit.getPlayer(uuid), uuid);
    }

    private void syncIfOnline(UUID uuid) {
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            syncPlayerState(online);
        } else {
            playerDisplayService.updateAllPlayers();
        }
    }

    private Sound parseSound(String soundName) {
        if (soundName == null || soundName.isBlank()) {
            return null;
        }

        String normalized = soundName.trim().toLowerCase();
        NamespacedKey key = normalized.contains(":") || normalized.contains(".")
            ? NamespacedKey.fromString(normalized)
            : NamespacedKey.minecraft(normalized.replace('_', '.'));
        if (key == null) {
            plugin.getLogger().warning("Unknown sound in config: " + soundName);
            return null;
        }

        Sound sound = Registry.SOUND_EVENT.get(key);
        if (sound == null) {
            sound = Registry.SOUNDS.get(key);
        }
        if (sound == null) {
            plugin.getLogger().warning("Unknown sound in config: " + soundName);
        }
        return sound;
    }

    private Particle parseParticle(String particleName) {
        try {
            return Particle.valueOf(particleName.toUpperCase());
        } catch (IllegalArgumentException exception) {
            plugin.getLogger().warning("Unknown particle in config: " + particleName);
            return null;
        }
    }

    private GameMode parseGameMode(String gameModeName) {
        try {
            return GameMode.valueOf(gameModeName.toUpperCase());
        } catch (IllegalArgumentException exception) {
            return GameMode.SURVIVAL;
        }
    }

    public record DeathResult(UUID uuid, String playerName, int deaths, int remaining, boolean locked) {
    }

    private void sendPlayer(Player player, String key, String fallback) {
        Text.sendPlain(player, languageService.translate(player, key, fallback));
    }

    private void sendPlayer(Player player, String key, String fallback, Map<String, String> placeholders) {
        Text.sendPlain(player, languageService.translate(player, key, fallback), placeholders);
    }
}
