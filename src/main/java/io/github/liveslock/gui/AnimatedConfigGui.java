package io.github.liveslock.gui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import io.github.liveslock.LifeLockPlugin;
import io.github.liveslock.config.ConfigService;
import io.github.liveslock.config.Settings;
import io.github.liveslock.data.PlayerDataStore;
import io.github.liveslock.service.DeathLimitService;
import io.github.liveslock.service.LanguageService;
import io.github.liveslock.service.MemorialService;
import io.github.liveslock.service.ReviveService;
import io.github.liveslock.util.ItemFactory;
import io.github.liveslock.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

public final class AnimatedConfigGui {

    private static final int SIZE = 54;
    private static final List<Integer> CONTENT_SLOTS = List.of(
        10, 11, 12, 13, 14, 15, 16,
        19, 20, 21, 22, 23, 24, 25,
        28, 29, 30, 31, 32, 33, 34,
        37, 38, 39, 40, 41, 42, 43
    );
    private static final int SLOT_PREV = 8;
    private static final int SLOT_NEXT = 17;
    private static final int SLOT_PREVIEW = 4;
    private static final int NAV_GAMEPLAY = 45;
    private static final int NAV_REVIVAL = 46;
    private static final int NAV_MESSAGES = 47;
    private static final int NAV_AUDIO = 48;
    private static final int NAV_PLAYERS = 49;
    private static final int NAV_TESTING = 50;
    private static final int NAV_MEMORIAL = 51;
    private static final int NAV_RELOAD = 52;
    private static final int NAV_CLOSE = 53;
    private static final List<String> SOUND_OPTIONS = List.of(
        "BLOCK_NOTE_BLOCK_PLING",
        "BLOCK_AMETHYST_BLOCK_CHIME",
        "BLOCK_AMETHYST_BLOCK_RESONATE",
        "UI_TOAST_CHALLENGE_COMPLETE",
        "ENTITY_PLAYER_LEVELUP",
        "BLOCK_RESPAWN_ANCHOR_CHARGE",
        "BLOCK_RESPAWN_ANCHOR_DEPLETE",
        "ENTITY_ALLAY_AMBIENT_WITHOUT_ITEM",
        "ITEM_TOTEM_USE",
        "ENTITY_WARDEN_HEARTBEAT",
        "ENTITY_EXPERIENCE_ORB_PICKUP"
    );

    private final LifeLockPlugin plugin;
    private final ConfigService configService;
    private final LanguageService languageService;
    private final DeathLimitService deathLimitService;
    private final PlayerDataStore playerDataStore;
    private final ReviveService reviveService;
    private final MemorialService memorialService;
    private final Map<UUID, GuiSession> sessions = new ConcurrentHashMap<>();
    private final Map<UUID, PendingTextEdit> pendingTextEdits = new ConcurrentHashMap<>();

    private BukkitTask animationTask;

    public AnimatedConfigGui(LifeLockPlugin plugin, ConfigService configService, LanguageService languageService,
                             DeathLimitService deathLimitService, PlayerDataStore playerDataStore,
                             ReviveService reviveService, MemorialService memorialService) {
        this.plugin = plugin;
        this.configService = configService;
        this.languageService = languageService;
        this.deathLimitService = deathLimitService;
        this.playerDataStore = playerDataStore;
        this.reviveService = reviveService;
        this.memorialService = memorialService;
    }

    public void start() {
        restartTask();
    }

    public void restartTask() {
        shutdownTask();
        long period = configService.settings().gui().refreshTicks();
        this.animationTask = Bukkit.getScheduler().runTaskTimer(plugin, this::refreshOpenGuis, period, period);
    }

    public void open(Player player) {
        open(player, Page.GAMEPLAY);
    }

    public void openEditor(Player player) {
        open(player, Page.MESSAGES);
    }

    public boolean isManagedInventory(Inventory inventory) {
        return inventory.getHolder() instanceof GuiHolder;
    }

    public void close(UUID playerId) {
        sessions.remove(playerId);
    }

    public boolean hasPendingTextEdit(UUID playerId) {
        return pendingTextEdits.containsKey(playerId);
    }

    public void handleChatInput(Player player, String message) {
        if (Bukkit.isPrimaryThread()) {
            processChatInput(player, message);
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> processChatInput(player, message));
    }

    public void handleClick(Player player, int slot, ClickType clickType) {
        GuiSession session = sessions.get(player.getUniqueId());
        if (session == null || slot < 0 || slot >= SIZE) {
            return;
        }

        if (handleGlobalNavigation(player, session, slot)) {
            playClick(player, 1.0F);
            return;
        }

        switch (session.page()) {
            case GAMEPLAY -> handleGameplayClick(player, session, slot, clickType);
            case REVIVAL -> handleRevivalClick(player, session, slot, clickType);
            case MESSAGES -> handleEditorClick(player, session, slot, clickType, EditorKind.TEXT);
            case AUDIO -> handleEditorClick(player, session, slot, clickType, EditorKind.SOUND);
            case PLAYERS -> handlePlayersClick(player, session, slot, clickType);
            case TESTING -> handleTestingClick(player, session, slot);
            case MEMORIAL -> handleMemorialClick(player, session, slot);
        }
    }

    public void shutdown() {
        shutdownTask();
        sessions.clear();
        pendingTextEdits.clear();
    }

    private void open(Player player, Page page) {
        if (!configService.settings().gui().enabled()) {
            Text.send(player, configService.settings().messages(), "<red>The GUI is disabled in config.</red>");
            return;
        }

        GuiHolder holder = new GuiHolder(player.getUniqueId());
        Inventory inventory = Bukkit.createInventory(holder, SIZE, Text.parse(configService.settings().gui().title(), player));
        holder.inventory = inventory;

        GuiSession session = new GuiSession(player.getUniqueId(), inventory);
        session.setPage(page);
        sessions.put(player.getUniqueId(), session);
        render(session, player);
        player.openInventory(inventory);
    }

    private boolean handleGlobalNavigation(Player player, GuiSession session, int slot) {
        switch (slot) {
            case NAV_GAMEPLAY -> session.setPage(Page.GAMEPLAY);
            case NAV_REVIVAL -> session.setPage(Page.REVIVAL);
            case NAV_MESSAGES -> session.setPage(Page.MESSAGES);
            case NAV_AUDIO -> session.setPage(Page.AUDIO);
            case NAV_PLAYERS -> session.setPage(Page.PLAYERS);
            case NAV_TESTING -> session.setPage(Page.TESTING);
            case NAV_MEMORIAL -> session.setPage(Page.MEMORIAL);
            case NAV_RELOAD -> {
                configService.reload();
                playerDataStore.load();
                restartTask();
                deathLimitService.applyOnlineStates();
                Text.send(player, configService.settings().messages(), configService.settings().messages().guiReloaded());
            }
            case NAV_CLOSE -> {
                player.closeInventory();
                return true;
            }
            default -> {
                return false;
            }
        }

        render(session, player);
        return true;
    }

    private void handleGameplayClick(Player player, GuiSession session, int slot, ClickType clickType) {
        Settings settings = configService.settings();
        Settings.Gameplay gameplay = settings.gameplay();
        boolean changed = true;

        switch (slot) {
            case 10 -> gameplay.setMaxDeaths(adjust(gameplay.maxDeaths(), clickType, 1, 1));
            case 11 -> gameplay.setWarningThreshold(adjust(gameplay.warningThreshold(), clickType, 1, 0));
            case 12 -> gameplay.setSpectatorDelayTicks(adjust(gameplay.spectatorDelayTicks(), clickType, 1, 0));
            case 13 -> {
                gameplay.setEnabled(!gameplay.enabled());
                Text.send(player, settings.messages(),
                    gameplay.enabled() ? settings.messages().pluginEnabled() : settings.messages().pluginDisabled());
            }
            case 14 -> gameplay.setLockPlayersInSpectator(!gameplay.lockPlayersInSpectator());
            case 15 -> settings.gui().setAnimated(!settings.gui().animated());
            case 16 -> settings.storage().setAutoSave(!settings.storage().autoSave());
            case 19 -> settings.effects().titles().setEnabled(!settings.effects().titles().enabled());
            case 20 -> settings.effects().sounds().setEnabled(!settings.effects().sounds().enabled());
            case 21 -> settings.effects().particles().setEnabled(!settings.effects().particles().enabled());
            case 23 -> {
                String nextLanguage = languageService.cyclePlayerLanguage(player.getUniqueId(), clickType.isRightClick() ? -1 : 1);
                Text.send(player, configService.settings().messages(),
                    "<gradient:#a7f3d0:#93c5fd>Your language is now <white>{language}</white>.</gradient>",
                    Map.of("language", languageService.languageLabel(nextLanguage)));
            }
            case 22 -> changed = false;
            default -> changed = false;
        }

        if (changed) {
            saveAndRefresh(player);
        } else {
            render(session, player);
        }
    }

    private void handleRevivalClick(Player player, GuiSession session, int slot, ClickType clickType) {
        Settings.Revival revival = configService.settings().revival();
        boolean changed = true;

        switch (slot) {
            case 10 -> revival.setDurationTicks(adjust(revival.durationTicks(), clickType, 10, 60));
            case 11 -> revival.setDesolationRadius(adjust(revival.desolationRadius(), clickType, 1, 4));
            case 12 -> revival.setDesolationStrength(adjust(revival.desolationStrength(), clickType, 1, 1));
            case 13 -> revival.setDesolationMaxBlocks(adjust(revival.desolationMaxBlocks(), clickType, 64, 64));
            case 14 -> revival.setAltarGuidanceEnabled(!revival.altarGuidanceEnabled());
            case 15 -> revival.setTestModeEnabled(!revival.testModeEnabled());
            case 16 -> revival.setRelicDropsEnabled(!revival.relicDropsEnabled());
            case 22 -> {
                Location altar = reviveService.findNearbyAltar(player);
                if (altar == null) {
                    Text.send(player, configService.settings().messages(), "<red>Stand near a valid altar to preview the ritual.</red>");
                } else {
                    reviveService.startPreviewRitual(player, altar);
                }
                changed = false;
            }
            case 23 -> {
                reviveService.showNearbyAltarGuidance(player);
                changed = false;
            }
            case 24 -> {
                boolean restored = reviveService.restoreNearestScar(player);
                Text.send(player, configService.settings().messages(), restored
                    ? "<gradient:#a7f3d0:#93c5fd>The nearest scarred altar has been restored.</gradient>"
                    : "<yellow>No scarred altar was close enough to restore.</yellow>");
                changed = false;
            }
            case 25 -> changed = false;
            default -> changed = false;
        }

        if (changed) {
            saveAndRefresh(player);
        } else {
            render(session, player);
        }
    }

    private void handleEditorClick(Player player, GuiSession session, int slot, ClickType clickType, EditorKind kind) {
        List<EditorTarget> targets = targets(kind);
        int index = CONTENT_SLOTS.indexOf(slot);
        if (index < 0 || index >= targets.size()) {
            return;
        }

        EditorTarget target = targets.get(index);
        session.setSelectedTarget(target);

        if (kind == EditorKind.SOUND) {
            if (clickType.isRightClick()) {
                previewEditorTarget(player, target);
                render(session, player);
                playClick(player, 0.92F);
                return;
            }

            String updated = cycleSound(target, clickType.isShiftClick() ? -1 : 1);
            configService.updateValue(target.path(), updated);
            restartTask();
            deathLimitService.applyOnlineStates();
            Text.send(player, configService.settings().messages(),
                "<gradient:#a7f3d0:#93c5fd>{label} is now <white>{value}</white>.</gradient>",
                Map.of("label", target.label(), "value", updated));
            render(session, player);
            playClick(player, 1.03F);
            return;
        }

        if (clickType.isRightClick()) {
            previewEditorTarget(player, target);
            render(session, player);
            playClick(player, 0.92F);
            return;
        }

        pendingTextEdits.put(player.getUniqueId(), new PendingTextEdit(target));
        player.closeInventory();
        Text.send(player, configService.settings().messages(),
            "<gray>Type the new value for <white>{label}</white> in chat. Type <white>cancel</white> to abort.</gray>",
            Map.of("label", target.label()));
        player.sendMessage(Component.text("Current raw value: " + currentValue(player, target)));
    }

    private void handlePlayersClick(Player player, GuiSession session, int slot, ClickType clickType) {
        List<UUID> players = managedPlayers();
        if (slot == SLOT_PREV) {
            session.previousPlayerPage();
            render(session, player);
            return;
        }
        if (slot == SLOT_NEXT) {
            session.nextPlayerPage(maxPage(players));
            render(session, player);
            return;
        }

        int index = CONTENT_SLOTS.indexOf(slot);
        if (index < 0) {
            return;
        }
        int actualIndex = session.playerPage() * CONTENT_SLOTS.size() + index;
        if (actualIndex >= players.size()) {
            return;
        }

        UUID targetId = players.get(actualIndex);
        String playerName = playerName(targetId);
        if (clickType.isShiftClick() && clickType.isLeftClick()) {
            deathLimitService.setRemainingLives(targetId, configService.settings().gameplay().maxDeaths());
            Text.send(player, configService.settings().messages(), configService.settings().messages().playerLives(),
                Map.of("player", playerName, "remaining", String.valueOf(deathLimitService.getRemainingLives(targetId))));
        } else if (clickType.isShiftClick() && clickType.isRightClick()) {
            boolean enabled = deathLimitService.toggleGodMode(targetId);
            Text.send(player, configService.settings().messages(),
                enabled ? configService.settings().messages().godmodeEnabled() : configService.settings().messages().godmodeDisabled(),
                Map.of("player", playerName));
        } else if (clickType.isLeftClick()) {
            deathLimitService.adjustRemainingLives(targetId, 1);
            Text.send(player, configService.settings().messages(), configService.settings().messages().playerLives(),
                Map.of("player", playerName, "remaining", String.valueOf(deathLimitService.getRemainingLives(targetId))));
        } else if (clickType.isRightClick()) {
            deathLimitService.adjustRemainingLives(targetId, -1);
            Text.send(player, configService.settings().messages(), configService.settings().messages().playerLives(),
                Map.of("player", playerName, "remaining", String.valueOf(deathLimitService.getRemainingLives(targetId))));
        } else {
            return;
        }

        render(session, player);
        playClick(player, 1.05F);
    }

    private void handleTestingClick(Player player, GuiSession session, int slot) {
        switch (slot) {
            case 10 -> runPreviewCommand(player, "all");
            case 11 -> runPreviewCommand(player, "warning");
            case 12 -> runPreviewCommand(player, "lastlife");
            case 13 -> runPreviewCommand(player, "death");
            case 14 -> runPreviewCommand(player, "eliminated");
            case 15 -> runPreviewCommand(player, "revived");
            case 16 -> runPreviewCommand(player, "ritual");
            case 19 -> memorialService.giveTo(player);
            case 20 -> reviveService.showNearbyAltarGuidance(player);
            case 21 -> {
                boolean restored = reviveService.restoreNearestScar(player);
                Text.send(player, configService.settings().messages(), restored
                    ? "<gradient:#a7f3d0:#93c5fd>The nearest scarred altar has been restored.</gradient>"
                    : "<yellow>No scarred altar was close enough to restore.</yellow>");
            }
            default -> {
                return;
            }
        }

        render(session, player);
        playClick(player, 1.0F);
    }

    private void handleMemorialClick(Player player, GuiSession session, int slot) {
        List<UUID> ranked = memorialService.rankedByEliminations();
        if (slot == SLOT_PREV) {
            session.previousMemorialPage();
            render(session, player);
            return;
        }
        if (slot == SLOT_NEXT) {
            session.nextMemorialPage(maxPage(ranked));
            render(session, player);
            return;
        }

        int index = CONTENT_SLOTS.indexOf(slot);
        if (index < 0) {
            return;
        }
        int actualIndex = session.memorialPage() * CONTENT_SLOTS.size() + index;
        if (actualIndex >= ranked.size()) {
            return;
        }

        UUID focus = ranked.get(actualIndex);
        memorialService.giveTo(player, focus);
        Text.send(player, configService.settings().messages(),
            "<gradient:#a7f3d0:#93c5fd>A focused memorial page for <white>{player}</white> has been written.</gradient>",
            Map.of("player", playerName(focus)));
        playClick(player, 1.05F);
    }

    private void processChatInput(Player player, String message) {
        PendingTextEdit edit = pendingTextEdits.remove(player.getUniqueId());
        if (edit == null) {
            return;
        }

        if ("cancel".equalsIgnoreCase(message.trim())) {
            Text.send(player, configService.settings().messages(), "<yellow>Editor input cancelled.</yellow>");
            open(player, Page.MESSAGES);
            return;
        }

        if (edit.target().kind() == EditorKind.SOUND) {
            configService.updateValue(edit.target().path(), message);
        } else {
            languageService.updateTranslation(languageService.resolveLanguage(player), edit.target().path(), message);
        }
        restartTask();
        deathLimitService.applyOnlineStates();
        Text.send(player, configService.settings().messages(),
            "<gradient:#a7f3d0:#93c5fd>{label} updated live.</gradient>",
            Map.of("label", edit.target().label()));
        open(player, edit.target().kind() == EditorKind.SOUND ? Page.AUDIO : Page.MESSAGES);
    }

    private void refreshOpenGuis() {
        sessions.values().removeIf(session -> {
            Player player = Bukkit.getPlayer(session.viewerId());
            return player == null || !player.isOnline() || player.getOpenInventory().getTopInventory() != session.inventory();
        });

        for (GuiSession session : sessions.values()) {
            Player viewer = Bukkit.getPlayer(session.viewerId());
            if (viewer == null) {
                continue;
            }
            session.advanceFrame();
            render(session, viewer);
        }
    }

    private void render(GuiSession session, Player viewer) {
        Inventory inventory = session.inventory();
        fillBackground(inventory, session.frame(), configService.settings().gui().animated(), viewer, session.page().label());
        renderNavigation(inventory, session.page(), viewer);

        switch (session.page()) {
            case GAMEPLAY -> renderGameplay(session, viewer);
            case REVIVAL -> renderRevival(session, viewer);
            case MESSAGES -> renderEditorPage(session, viewer, EditorKind.TEXT);
            case AUDIO -> renderEditorPage(session, viewer, EditorKind.SOUND);
            case PLAYERS -> renderPlayers(session, viewer);
            case TESTING -> renderTesting(session, viewer);
            case MEMORIAL -> renderMemorial(session, viewer);
        }
    }

    private void renderGameplay(GuiSession session, Player viewer) {
        Settings settings = configService.settings();
        Inventory inventory = session.inventory();
        inventory.setItem(SLOT_PREVIEW, ItemFactory.create(
            Material.HEART_OF_THE_SEA,
            "<gradient:#bae6fd:#c4b5fd>Gameplay Core</gradient>",
            buildPreviewLore(settings),
            viewer
        ));
        inventory.setItem(10, numberItem(Material.TOTEM_OF_UNDYING, "<gradient:#fecdd3:#93c5fd>Life Limit</gradient>",
            List.of("<gray>Current: <#fbcfe8>{value}</#fbcfe8>", "<gray>Left: <#bbf7d0>+1</#bbf7d0>", "<gray>Right: <#fecaca>-1</#fecaca>"),
            viewer, Map.of("value", String.valueOf(settings.gameplay().maxDeaths()))));
        inventory.setItem(11, numberItem(Material.BELL, "<gradient:#fdba74:#f9a8d4>Warning Threshold</gradient>",
            List.of("<gray>Current: <#fbcfe8>{value}</#fbcfe8>", "<gray>Triggers warning FX at or below this value.</gray>"),
            viewer, Map.of("value", String.valueOf(settings.gameplay().warningThreshold()))));
        inventory.setItem(12, numberItem(Material.CLOCK, "<gradient:#bfdbfe:#c4b5fd>Spectator Delay</gradient>",
            List.of("<gray>Current: <#fbcfe8>{value} ticks</#fbcfe8>", "<gray>Delay before forced spectator.</gray>"),
            viewer, Map.of("value", String.valueOf(settings.gameplay().spectatorDelayTicks()))));
        inventory.setItem(13, toggleItem(Material.LEVER, "Plugin Power", settings.gameplay().enabled(), viewer));
        inventory.setItem(14, toggleItem(Material.ENDER_EYE, "Spectator Lock", settings.gameplay().lockPlayersInSpectator(), viewer));
        inventory.setItem(15, toggleItem(Material.AMETHYST_SHARD, "Animated UI", settings.gui().animated(), viewer));
        inventory.setItem(16, toggleItem(Material.COMPARATOR, "Auto-save", settings.storage().autoSave(), viewer));
        inventory.setItem(19, toggleItem(Material.NAME_TAG, "Titles", settings.effects().titles().enabled(), viewer));
        inventory.setItem(20, toggleItem(Material.JUKEBOX, "Sounds", settings.effects().sounds().enabled(), viewer));
        inventory.setItem(21, toggleItem(Material.BLAZE_POWDER, "Particles", settings.effects().particles().enabled(), viewer));
        inventory.setItem(22, ItemFactory.create(
            Material.PLAYER_HEAD,
            "<gradient:#ddd6fe:#f9a8d4>Tracked Players</gradient>",
            List.of(
                "<gray>Tracked: <#bfdbfe>" + playerDataStore.trackedPlayerCount() + "</#bfdbfe>",
                "<gray>Locked: <#fda4af>" + playerDataStore.lockedPlayerCount(settings.gameplay().maxDeaths()) + "</#fda4af>",
                "<gray>Godmode: <#bae6fd>" + playerDataStore.godModeCount() + "</#bae6fd>"
            ),
            viewer
        ));
        inventory.setItem(23, ItemFactory.create(
            Material.GLOBE_BANNER_PATTERN,
            "<gradient:#bae6fd:#ddd6fe>My Language</gradient>",
            List.of(
                "<gray>Current:</gray> <white>" + languageService.languageLabel(languageService.resolveLanguage(viewer)) + "</white>",
                "<gray>Left click:</gray> <#bbf7d0>next language</#bbf7d0>",
                "<gray>Right click:</gray> <#fecaca>previous language</#fecaca>"
            ),
            viewer
        ));
    }

    private void renderRevival(GuiSession session, Player viewer) {
        Settings.Revival revival = configService.settings().revival();
        Inventory inventory = session.inventory();
        inventory.setItem(SLOT_PREVIEW, ItemFactory.create(
            Material.END_CRYSTAL,
            "<gradient:#fde68a:#ddd6fe>Revival Control</gradient>",
            List.of(
                "<gray>Worlds:</gray> <white>" + worldSummary(revival) + "</white>",
                "<gray>Scars waiting:</gray> <#fda4af>" + scarCount() + "</#fda4af>",
                "<gray>Relic drops:</gray> " + statusText(revival.relicDropsEnabled())
            ),
            viewer
        ));
        inventory.setItem(10, numberItem(Material.END_CRYSTAL, "<gradient:#fde68a:#ddd6fe>Ritual Length</gradient>",
            List.of("<gray>Current: <#fbcfe8>{value} ticks</#fbcfe8>", "<gray><#bfdbfe>{seconds}s</#bfdbfe> total ritual time.</gray>"),
            viewer, Map.of("value", String.valueOf(revival.durationTicks()), "seconds", String.format(Locale.ROOT, "%.1f", revival.durationTicks() / 20.0D))));
        inventory.setItem(11, numberItem(Material.COARSE_DIRT, "<gradient:#fda4af:#fde68a>Desolation Radius</gradient>",
            List.of("<gray>Current: <#fbcfe8>{value}</#fbcfe8>", "<gray>Maximum terrain spread.</gray>"),
            viewer, Map.of("value", String.valueOf(revival.desolationRadius()))));
        inventory.setItem(12, numberItem(Material.WITHER_ROSE, "<gradient:#fda4af:#c4b5fd>Desolation Strength</gradient>",
            List.of("<gray>Current: <#fbcfe8>{value}</#fbcfe8>", "<gray>Controls column depth and sweep density.</gray>"),
            viewer, Map.of("value", String.valueOf(revival.desolationStrength()))));
        inventory.setItem(13, numberItem(Material.OBSIDIAN, "<gradient:#d4d4d8:#fda4af>Scar Block Cap</gradient>",
            List.of("<gray>Current: <#fbcfe8>{value}</#fbcfe8>", "<gray>Hard cap for changed blocks per ritual.</gray>"),
            viewer, Map.of("value", String.valueOf(revival.desolationMaxBlocks()))));
        inventory.setItem(14, toggleItem(Material.SPYGLASS, "Altar Guidance", revival.altarGuidanceEnabled(), viewer));
        inventory.setItem(15, toggleItem(Material.KNOWLEDGE_BOOK, "Test Mode", revival.testModeEnabled(), viewer));
        inventory.setItem(16, toggleItem(Material.AMETHYST_SHARD, "Relic Drops", revival.relicDropsEnabled(), viewer));
        inventory.setItem(22, ItemFactory.create(Material.NETHER_STAR, "<gradient:#bae6fd:#ddd6fe>Preview Ritual</gradient>",
            List.of("<gray>Requires a nearby valid altar.</gray>", "<gray>Runs a full revive simulation.</gray>"), viewer));
        inventory.setItem(23, ItemFactory.create(Material.CRYING_OBSIDIAN, "<gradient:#ddd6fe:#f9a8d4>Inspect Altar</gradient>",
            List.of("<gray>Highlights missing or valid altar blocks.</gray>", "<gray>Uses your targeted block or nearby altar pieces.</gray>"), viewer));
        inventory.setItem(24, ItemFactory.create(Material.MILK_BUCKET, "<gradient:#a7f3d0:#93c5fd>Restore Nearby Scar</gradient>",
            List.of("<gray>Restores the nearest ritual-scarred terrain.</gray>"), viewer));
        inventory.setItem(25, ItemFactory.create(Material.MAP, "<gradient:#bae6fd:#c4b5fd>World Rules</gradient>",
            List.of(
                "<gray>Allowed:</gray> <white>" + listPreview(revival.allowedWorlds()) + "</white>",
                "<gray>Blocked:</gray> <white>" + listPreview(revival.blockedWorlds()) + "</white>",
                "<gray>Edit world lists directly in config.yml.</gray>"
            ),
            viewer
        ));
    }

    private void renderEditorPage(GuiSession session, Player viewer, EditorKind kind) {
        Inventory inventory = session.inventory();
        List<EditorTarget> targets = targets(kind);
        if (session.selectedTarget() == null && !targets.isEmpty()) {
            session.setSelectedTarget(targets.get(0));
        }

        inventory.setItem(SLOT_PREVIEW, previewPanel(session.selectedTarget(), viewer, kind));
        for (int i = 0; i < CONTENT_SLOTS.size(); i++) {
            int slot = CONTENT_SLOTS.get(i);
            if (i >= targets.size()) {
                inventory.setItem(slot, null);
                continue;
            }
            EditorTarget target = targets.get(i);
            inventory.setItem(slot, ItemFactory.create(target.icon(), target.title(), editorLore(target, viewer), viewer));
        }
    }

    private void renderPlayers(GuiSession session, Player viewer) {
        Inventory inventory = session.inventory();
        inventory.setItem(SLOT_PREVIEW, ItemFactory.create(
            Material.PLAYER_HEAD,
            "<gradient:#ddd6fe:#f9a8d4>Player Manager</gradient>",
            List.of(
                "<gray>Left click:</gray> <#bbf7d0>+1 life</#bbf7d0>",
                "<gray>Right click:</gray> <#fecaca>-1 life</#fecaca>",
                "<gray>Shift + Left:</gray> <#bfdbfe>restore full</#bfdbfe>",
                "<gray>Shift + Right:</gray> <#ddd6fe>toggle godmode</#ddd6fe>"
            ),
            viewer
        ));
        renderPagedHeads(viewer, session, managedPlayers(), session.playerPage(), true);
    }

    private void renderTesting(GuiSession session, Player viewer) {
        Inventory inventory = session.inventory();
        inventory.setItem(SLOT_PREVIEW, ItemFactory.create(
            Material.COMPASS,
            "<gradient:#bae6fd:#ddd6fe>Solo Testing Lab</gradient>",
            List.of(
                "<gray>Run visual and audio flows without a second player.</gray>",
                "<gray>Use nearby altars for ritual previews.</gray>"
            ),
            viewer
        ));
        inventory.setItem(10, actionItem(Material.NETHER_STAR, "Preview All", "Runs the staged preview suite.", viewer));
        inventory.setItem(11, actionItem(Material.BELL, "Preview Warning", "Shows low-life warning FX.", viewer));
        inventory.setItem(12, actionItem(Material.REDSTONE, "Preview Last Life", "Shows last-life presentation.", viewer));
        inventory.setItem(13, actionItem(Material.GOAT_HORN, "Preview Death", "Broadcast and global death sound.", viewer));
        inventory.setItem(14, actionItem(Material.WITHER_ROSE, "Preview Elimination", "Final death title and lock FX.", viewer));
        inventory.setItem(15, actionItem(Material.TORCHFLOWER, "Preview Revival", "Revive title and restored FX.", viewer));
        inventory.setItem(16, actionItem(Material.END_CRYSTAL, "Preview Ritual", "Requires a nearby valid altar.", viewer));
        inventory.setItem(19, actionItem(Material.WRITTEN_BOOK, "Give Memorial Book", "Adds the Book Of Echoes to your inventory.", viewer));
        inventory.setItem(20, actionItem(Material.CRYING_OBSIDIAN, "Inspect Altar", "Highlights missing altar blocks.", viewer));
        inventory.setItem(21, actionItem(Material.MILK_BUCKET, "Restore Scar", "Restores the nearest scarred altar.", viewer));
    }

    private void renderMemorial(GuiSession session, Player viewer) {
        Inventory inventory = session.inventory();
        inventory.setItem(SLOT_PREVIEW, ItemFactory.create(
            Material.WRITTEN_BOOK,
            "<gradient:#c4b5fd:#93c5fd>Book Of Echoes</gradient>",
            List.of(
                "<gray>Sorted by elimination count.</gray>",
                "<gray>Click a player to generate a focused memorial page.</gray>"
            ),
            viewer
        ));
        renderPagedHeads(viewer, session, memorialService.rankedByEliminations(), session.memorialPage(), false);
    }

    private void renderPagedHeads(Player viewer, GuiSession session, List<UUID> players, int page, boolean playerManager) {
        Inventory inventory = session.inventory();
        inventory.setItem(SLOT_PREV, ItemFactory.create(Material.ARROW, "<aqua>Previous</aqua>",
            List.of("<gray>Move to the previous page.</gray>"), viewer));
        inventory.setItem(SLOT_NEXT, ItemFactory.create(Material.ARROW, "<aqua>Next</aqua>",
            List.of("<gray>Move to the next page.</gray>"), viewer));

        for (int i = 0; i < CONTENT_SLOTS.size(); i++) {
            int slot = CONTENT_SLOTS.get(i);
            int actualIndex = page * CONTENT_SLOTS.size() + i;
            if (actualIndex >= players.size()) {
                inventory.setItem(slot, null);
                continue;
            }

            UUID uuid = players.get(actualIndex);
            OfflinePlayer target = Bukkit.getOfflinePlayer(uuid);
            String name = playerName(uuid);
            inventory.setItem(slot, ItemFactory.createPlayerHead(
                target,
                headName(uuid, name),
                playerManager ? playerLore(uuid) : memorialLore(uuid),
                viewer,
                Map.of(
                    "status", deathLimitService.localizedStatus(viewer, uuid),
                    "deaths", String.valueOf(deathLimitService.getDeaths(uuid)),
                    "remaining", String.valueOf(deathLimitService.getRemainingLives(uuid)),
                    "godmode", deathLimitService.isGodMode(uuid) ? "<aqua>Enabled</aqua>" : "<gray>Disabled</gray>",
                    "eliminations", String.valueOf(playerDataStore.getEliminations(uuid)),
                    "revivals", String.valueOf(playerDataStore.getRevivals(uuid))
                )
            ));
        }
    }

    private List<String> playerLore(UUID uuid) {
        return List.of(
            "<gray>Status:</gray> <white>{status}</white>",
            "<gray>Deaths:</gray> <#fbcfe8>{deaths}</#fbcfe8>",
            "<gray>Lives:</gray> <#bfdbfe>{remaining}</#bfdbfe>",
            "<gray>Godmode:</gray> {godmode}",
            "<gray>Eliminations:</gray> <#fda4af>{eliminations}</#fda4af>",
            "<gray>Revivals:</gray> <#bae6fd>{revivals}</#bae6fd>",
            "",
            "<gray>Left click:</gray> <#bbf7d0>+1 life</#bbf7d0>",
            "<gray>Right click:</gray> <#fecaca>-1 life</#fecaca>",
            "<gray>Shift + Left:</gray> <#bfdbfe>restore full</#bfdbfe>",
            "<gray>Shift + Right:</gray> <#ddd6fe>toggle godmode</#ddd6fe>"
        );
    }

    private List<String> memorialLore(UUID uuid) {
        return List.of(
            "<gray>Status:</gray> <white>{status}</white>",
            "<gray>Eliminations:</gray> <#fda4af>{eliminations}</#fda4af>",
            "<gray>Revivals:</gray> <#bae6fd>{revivals}</#bae6fd>",
            "<gray>Deaths:</gray> <#fbcfe8>{deaths}</#fbcfe8>",
            "",
            "<gray>Click to write a focused memorial page.</gray>"
        );
    }

    private void renderNavigation(Inventory inventory, Page active, Player viewer) {
        inventory.setItem(NAV_GAMEPLAY, navItem(Material.COMPASS, "Gameplay", active == Page.GAMEPLAY, viewer));
        inventory.setItem(NAV_REVIVAL, navItem(Material.END_CRYSTAL, "Revival", active == Page.REVIVAL, viewer));
        inventory.setItem(NAV_MESSAGES, navItem(Material.WRITABLE_BOOK, "Messages", active == Page.MESSAGES, viewer));
        inventory.setItem(NAV_AUDIO, navItem(Material.JUKEBOX, "Audio", active == Page.AUDIO, viewer));
        inventory.setItem(NAV_PLAYERS, navItem(Material.PLAYER_HEAD, "Players", active == Page.PLAYERS, viewer));
        inventory.setItem(NAV_TESTING, navItem(Material.RECOVERY_COMPASS, "Testing", active == Page.TESTING, viewer));
        inventory.setItem(NAV_MEMORIAL, navItem(Material.WRITTEN_BOOK, "Memorial", active == Page.MEMORIAL, viewer));
        inventory.setItem(NAV_RELOAD, ItemFactory.create(Material.KNOWLEDGE_BOOK, "<gradient:#bfdbfe:#f9a8d4>Reload</gradient>",
            List.of("<gray>Reload config values from disk.</gray>"), viewer));
        inventory.setItem(NAV_CLOSE, ItemFactory.create(Material.BARRIER, "<red>Close</red>",
            List.of("<gray>Exit the control panel.</gray>"), viewer));
    }

    private ItemStack previewPanel(EditorTarget target, Player viewer, EditorKind kind) {
        if (target == null) {
            return ItemFactory.create(Material.PAPER, "<gradient:#bae6fd:#ddd6fe>Preview</gradient>",
                List.of("<gray>Select an entry to see a live preview here.</gray>"), viewer);
        }

        if (kind == EditorKind.SOUND) {
            return ItemFactory.create(target.icon(), target.title(),
                List.of(
                    "<gray>Current sound:</gray> <white>" + currentValue(viewer, target) + "</white>",
                    "<gray>Left click entry: <#bbf7d0>next</#bbf7d0>",
                    "<gray>Shift + left entry: <#fecaca>previous</#fecaca>",
                    "<gray>Right click entry: <#bfdbfe>preview sound</#bfdbfe>"
                ),
                viewer
            );
        }

        List<String> lore = new ArrayList<>();
        lore.add("<gray>Path:</gray> <#bfdbfe>" + target.path() + "</#bfdbfe>");
        lore.add("<gray>Raw:</gray> <white>" + abbreviated(currentValue(viewer, target)) + "</white>");
        lore.add("");
        lore.add("<gray>Rendered preview:</gray>");
        lore.add(currentValue(viewer, target));
        return ItemFactory.create(target.icon(), target.title(), lore, viewer, previewPlaceholders(viewer));
    }

    private ItemStack navItem(Material material, String label, boolean active, Player viewer) {
        return ItemFactory.create(
            material,
            active ? "<gradient:#f9a8d4:#93c5fd>" + label + "</gradient>" : "<gray>" + label + "</gray>",
            List.of(active ? "<#bbf7d0>Current section</#bbf7d0>" : "<gray>Open " + label.toLowerCase(Locale.ROOT) + " controls.</gray>"),
            viewer
        );
    }

    private ItemStack actionItem(Material material, String label, String description, Player viewer) {
        return ItemFactory.create(material, "<gradient:#bae6fd:#ddd6fe>" + label + "</gradient>",
            List.of("<gray>" + description + "</gray>"), viewer);
    }

    private void fillBackground(Inventory inventory, int frame, boolean animated, Player viewer, String label) {
        Material material = animated ? frameMaterial(frame) : Material.PINK_STAINED_GLASS_PANE;
        for (int slot = 0; slot < SIZE; slot++) {
            inventory.setItem(slot, ItemFactory.create(
                material,
                "<gradient:#f9a8d4:#93c5fd>" + label + "</gradient>",
                List.of("<gray>Pastel LivesLock control surface</gray>"),
                viewer
            ));
        }
    }

    private ItemStack numberItem(Material material, String name, List<String> lore, Player viewer, Map<String, String> placeholders) {
        return ItemFactory.create(material, name, lore, viewer, placeholders);
    }

    private ItemStack toggleItem(Material material, String label, boolean enabled, Player viewer) {
        return ItemFactory.create(
            material,
            "<gradient:#fdf2f8:#dbeafe>" + label + "</gradient>",
            List.of(
                "<gray>Status:</gray> " + statusText(enabled),
                "<gray>Click to toggle this module.</gray>"
            ),
            viewer
        );
    }

    private List<String> buildPreviewLore(Settings settings) {
        List<String> lore = new ArrayList<>(settings.summarizeForGui(
            playerDataStore.trackedPlayerCount(),
            playerDataStore.lockedPlayerCount(settings.gameplay().maxDeaths())
        ));
        lore.add("<gray>Godmode:</gray> <#bfdbfe>" + playerDataStore.godModeCount() + "</#bfdbfe>");
        lore.add("<gray>Memorials:</gray> <#ddd6fe>" + memorialService.rankedByEliminations().size() + "</#ddd6fe>");
        lore.add("<gray>Display:</gray> <#bbf7d0>tab + overhead</#bbf7d0>");
        return lore;
    }

    private List<String> editorLore(EditorTarget target, Player viewer) {
        List<String> lore = new ArrayList<>();
        lore.add("<gray>Path:</gray> <#bfdbfe>" + target.path() + "</#bfdbfe>");
        lore.add("<gray>Current:</gray>");
        lore.add("<white>" + abbreviated(currentValue(viewer, target)) + "</white>");
        lore.add("");
        if (target.kind() == EditorKind.SOUND) {
            lore.add("<gray>Left click: <#bbf7d0>next sound</#bbf7d0>");
            lore.add("<gray>Shift + Left: <#fecaca>previous sound</#fecaca>");
            lore.add("<gray>Right click: <#bfdbfe>preview current sound</#bfdbfe>");
        } else {
            lore.add("<gray>Left click: <#bbf7d0>edit in chat</#bbf7d0>");
            lore.add("<gray>Right click: <#bfdbfe>preview current output</#bfdbfe>");
        }
        return lore;
    }

    private void previewEditorTarget(Player player, EditorTarget target) {
        String current = currentValue(player, target);
        Text.send(player, configService.settings().messages(),
            "<gradient:#bae6fd:#ddd6fe>{label}</gradient><gray> preview loaded.</gray>",
            Map.of("label", target.label()));
        player.sendMessage(Component.text("Raw value: " + current));

        if (target.kind() == EditorKind.SOUND) {
            deathLimitService.previewConfiguredSound(player, current);
            return;
        }

        if (target.path().startsWith("titles.")) {
            previewTitleTarget(player, target);
            return;
        }

        player.sendMessage(Text.parse(current, player, previewPlaceholders(player)));
    }

    private void previewTitleTarget(Player player, EditorTarget target) {
        String titlePath = switch (target) {
            case WARNING_TITLE, WARNING_SUBTITLE -> "titles.warning.title";
            case LAST_LIFE_TITLE, LAST_LIFE_SUBTITLE -> "titles.last-life.title";
            case LOCKED_TITLE, LOCKED_SUBTITLE -> "titles.locked.title";
            case RESTORED_TITLE, RESTORED_SUBTITLE -> "titles.restored.title";
            case GLOBAL_ELIM_TITLE, GLOBAL_ELIM_SUB -> "titles.global-eliminated.title";
            case GLOBAL_REVIVE_TITLE, GLOBAL_REVIVE_SUB -> "titles.global-revived.title";
            default -> target.path();
        };
        String subtitlePath = switch (target) {
            case WARNING_TITLE, WARNING_SUBTITLE -> "titles.warning.subtitle";
            case LAST_LIFE_TITLE, LAST_LIFE_SUBTITLE -> "titles.last-life.subtitle";
            case LOCKED_TITLE, LOCKED_SUBTITLE -> "titles.locked.subtitle";
            case RESTORED_TITLE, RESTORED_SUBTITLE -> "titles.restored.subtitle";
            case GLOBAL_ELIM_TITLE, GLOBAL_ELIM_SUB -> "titles.global-eliminated.subtitle";
            case GLOBAL_REVIVE_TITLE, GLOBAL_REVIVE_SUB -> "titles.global-revived.subtitle";
            default -> "";
        };

        player.showTitle(Title.title(
            Text.parse(languageService.raw(languageService.resolveLanguage(player), titlePath, currentValue(player, target)), player, previewPlaceholders(player)),
            Text.parse(languageService.raw(languageService.resolveLanguage(player), subtitlePath, ""), player, previewPlaceholders(player))
        ));
    }

    private Map<String, String> previewPlaceholders(Player player) {
        int maxDeaths = configService.settings().gameplay().maxDeaths();
        int remaining = Math.max(1, Math.min(maxDeaths, Math.max(1, configService.settings().gameplay().warningThreshold())));
        int deaths = Math.max(0, maxDeaths - remaining);
        return Map.of(
            "player", player.getName(),
            "deaths", String.valueOf(deaths),
            "max_deaths", String.valueOf(maxDeaths),
            "remaining", String.valueOf(remaining),
            "status", remaining == 1
                ? languageService.translate(player, "status.last_life", "Last Life")
                : languageService.translate(player, "status.active", "Active"),
            "message", "The hush still answers."
        );
    }

    private String headName(UUID uuid, String name) {
        if (deathLimitService.isGodMode(uuid)) {
            return "<aqua>" + name + "</aqua>";
        }
        if (deathLimitService.getRemainingLives(uuid) == 1) {
            return "<red><bold>✦ " + name + "</bold></red>";
        }
        int remaining = deathLimitService.getRemainingLives(uuid);
        if (remaining <= 1) {
            return "<red>" + name + "</red>";
        }
        if (remaining == 2) {
            return "<yellow>" + name + "</yellow>";
        }
        return "<green>" + name + "</green>";
    }

    private List<UUID> managedPlayers() {
        Set<UUID> players = new LinkedHashSet<>(playerDataStore.trackedPlayers());
        for (Player online : Bukkit.getOnlinePlayers()) {
            playerDataStore.remember(online);
            players.add(online.getUniqueId());
        }

        List<UUID> sorted = new ArrayList<>(players);
        sorted.sort(Comparator.comparing(this::playerName, String.CASE_INSENSITIVE_ORDER));
        return sorted;
    }

    private int maxPage(List<UUID> entries) {
        if (entries.isEmpty()) {
            return 0;
        }
        return (entries.size() - 1) / CONTENT_SLOTS.size();
    }

    private String playerName(UUID uuid) {
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            return online.getName();
        }
        return playerDataStore.getKnownName(uuid);
    }

    private String statusText(boolean enabled) {
        return enabled ? "<#bbf7d0>Enabled</#bbf7d0>" : "<#fecaca>Disabled</#fecaca>";
    }

    private String cycleSound(EditorTarget target, int step) {
        String current = plugin.getConfig().getString(target.path(), "").toUpperCase(Locale.ROOT);
        int index = SOUND_OPTIONS.indexOf(current);
        int safeIndex = index < 0 ? 0 : index;
        int next = (safeIndex + step + SOUND_OPTIONS.size()) % SOUND_OPTIONS.size();
        return SOUND_OPTIONS.get(next);
    }

    private String currentValue(Player viewer, EditorTarget target) {
        if (target.kind() == EditorKind.SOUND) {
            return plugin.getConfig().getString(target.path(), "");
        }
        return languageService.raw(languageService.resolveLanguage(viewer), target.path(), "");
    }

    private String abbreviated(String value) {
        if (value == null || value.isBlank()) {
            return "<empty>";
        }
        return value.length() > 46 ? value.substring(0, 43) + "..." : value;
    }

    private int adjust(int currentValue, ClickType clickType, int baseStep, int minimum) {
        int step = clickType.isShiftClick() ? baseStep * 5 : baseStep;
        int next = clickType.isLeftClick() ? currentValue + step : currentValue - step;
        return Math.max(minimum, next);
    }

    private void saveAndRefresh(Player player) {
        configService.saveAndReload();
        restartTask();
        deathLimitService.applyOnlineStates();
        Text.send(player, configService.settings().messages(), configService.settings().messages().guiSaved());
        GuiSession session = sessions.get(player.getUniqueId());
        if (session != null) {
            render(session, player);
        }
        playClick(player, 1.03F);
    }

    private void runPreviewCommand(Player player, String mode) {
        plugin.getCommand("lifelock").execute(player, "lifelock", new String[] {"preview", mode});
    }

    private int scarCount() {
        return reviveService.storedScarCount();
    }

    private String worldSummary(Settings.Revival revival) {
        if (!revival.allowedWorlds().isEmpty()) {
            return "allow " + listPreview(revival.allowedWorlds());
        }
        if (!revival.blockedWorlds().isEmpty()) {
            return "block " + listPreview(revival.blockedWorlds());
        }
        return "all worlds";
    }

    private String listPreview(List<String> worlds) {
        if (worlds.isEmpty()) {
            return "none";
        }
        return worlds.size() > 3 ? String.join(", ", worlds.subList(0, 3)) + "..." : String.join(", ", worlds);
    }

    private List<EditorTarget> targets(EditorKind kind) {
        List<EditorTarget> filtered = new ArrayList<>();
        for (EditorTarget target : EditorTarget.values()) {
            if (target.kind() == kind) {
                filtered.add(target);
            }
        }
        return filtered;
    }

    private Material frameMaterial(int frame) {
        return switch (frame % 5) {
            case 0 -> Material.PINK_STAINED_GLASS_PANE;
            case 1 -> Material.LIGHT_BLUE_STAINED_GLASS_PANE;
            case 2 -> Material.MAGENTA_STAINED_GLASS_PANE;
            case 3 -> Material.WHITE_STAINED_GLASS_PANE;
            default -> Material.LIGHT_GRAY_STAINED_GLASS_PANE;
        };
    }

    private void playClick(Player player, float pitch) {
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.9F, pitch);
    }

    private void shutdownTask() {
        if (animationTask != null) {
            animationTask.cancel();
            animationTask = null;
        }
    }

    private enum Page {
        GAMEPLAY("Gameplay"),
        REVIVAL("Revival"),
        MESSAGES("Messages"),
        AUDIO("Audio"),
        PLAYERS("Players"),
        TESTING("Testing"),
        MEMORIAL("Memorial");

        private final String label;

        Page(String label) {
            this.label = label;
        }

        private String label() {
            return label;
        }
    }

    private enum EditorKind {
        TEXT,
        SOUND
    }

    private enum EditorTarget {
        WARNING_TITLE(EditorKind.TEXT, Material.PINK_TULIP, "Warning Title", "titles.warning.title",
            "<gradient:#fecdd3:#f9a8d4>Warning Title</gradient>"),
        WARNING_SUBTITLE(EditorKind.TEXT, Material.PEONY, "Warning Subtitle", "titles.warning.subtitle",
            "<gradient:#fecdd3:#fdba74>Warning Subtitle</gradient>"),
        LAST_LIFE_TITLE(EditorKind.TEXT, Material.RED_TULIP, "Last-Life Title", "titles.last-life.title",
            "<gradient:#fb7185:#ef4444>Last-Life Title</gradient>"),
        LAST_LIFE_SUBTITLE(EditorKind.TEXT, Material.POPPY, "Last-Life Subtitle", "titles.last-life.subtitle",
            "<gradient:#fda4af:#ddd6fe>Last-Life Subtitle</gradient>"),
        LOCKED_TITLE(EditorKind.TEXT, Material.WITHER_ROSE, "Eliminated Title", "titles.locked.title",
            "<gradient:#fda4af:#f9a8d4>Eliminated Title</gradient>"),
        LOCKED_SUBTITLE(EditorKind.TEXT, Material.GRAY_DYE, "Eliminated Subtitle", "titles.locked.subtitle",
            "<gradient:#fda4af:#d4d4d8>Eliminated Subtitle</gradient>"),
        RESTORED_TITLE(EditorKind.TEXT, Material.TORCHFLOWER, "Revived Title", "titles.restored.title",
            "<gradient:#a7f3d0:#bae6fd>Revived Title</gradient>"),
        RESTORED_SUBTITLE(EditorKind.TEXT, Material.GLOW_BERRIES, "Revived Subtitle", "titles.restored.subtitle",
            "<gradient:#a7f3d0:#c4b5fd>Revived Subtitle</gradient>"),
        GLOBAL_ELIM_TITLE(EditorKind.TEXT, Material.RED_BANNER, "Global Elim Title", "titles.global-eliminated.title",
            "<gradient:#fda4af:#fecdd3>Global Elim Title</gradient>"),
        GLOBAL_ELIM_SUB(EditorKind.TEXT, Material.PAPER, "Global Elim Subtitle", "titles.global-eliminated.subtitle",
            "<gradient:#fecaca:#e5e7eb>Global Elim Subtitle</gradient>"),
        GLOBAL_REVIVE_TITLE(EditorKind.TEXT, Material.LIGHT_BLUE_BANNER, "Global Revive Title", "titles.global-revived.title",
            "<gradient:#bae6fd:#c4b5fd>Global Revive Title</gradient>"),
        GLOBAL_REVIVE_SUB(EditorKind.TEXT, Material.FEATHER, "Global Revive Subtitle", "titles.global-revived.subtitle",
            "<gradient:#bae6fd:#e9d5ff>Global Revive Subtitle</gradient>"),
        LIFE_LOST(EditorKind.TEXT, Material.SPIDER_EYE, "Life Lost Message", "messages.life-lost",
            "<gradient:#fda4af:#fdba74>Life Lost Message</gradient>"),
        FINAL_DEATH(EditorKind.TEXT, Material.SKELETON_SKULL, "Final Death Message", "messages.final-death",
            "<gradient:#fda4af:#f9a8d4>Final Death Message</gradient>"),
        DEATH_BROADCAST(EditorKind.TEXT, Material.GOAT_HORN, "Death Broadcast", "messages.death-broadcast",
            "<gradient:#c4b5fd:#93c5fd>Death Broadcast</gradient>"),
        LOCKED_REMINDER(EditorKind.TEXT, Material.IRON_BARS, "Locked Reminder", "messages.locked-reminder",
            "<gradient:#d4d4d8:#fecaca>Locked Reminder</gradient>"),
        STATUS_SELF(EditorKind.TEXT, Material.COMPASS, "Status Self", "messages.status-self",
            "<gradient:#f9a8d4:#93c5fd>Status Self</gradient>"),
        STATUS_OTHER(EditorKind.TEXT, Material.MAP, "Status Other", "messages.status-other",
            "<gradient:#f9a8d4:#c4b5fd>Status Other</gradient>"),
        SPECTATOR_CHAT(EditorKind.TEXT, Material.GHAST_TEAR, "Spectator Chat", "messages.spectator-chat-format",
            "<gradient:#c4b5fd:#93c5fd>Spectator Chat</gradient>"),
        WARNING_SOUND(EditorKind.SOUND, Material.NOTE_BLOCK, "Warning Sound", "effects.sounds.warning-sound",
            "<gradient:#fde68a:#f9a8d4>Warning Sound</gradient>"),
        LAST_LIFE_SOUND(EditorKind.SOUND, Material.REDSTONE, "Last-Life Sound", "effects.sounds.last-life-sound",
            "<gradient:#fda4af:#ef4444>Last-Life Sound</gradient>"),
        LOCKED_SOUND(EditorKind.SOUND, Material.JUKEBOX, "Eliminated Sound", "effects.sounds.locked-sound",
            "<gradient:#fda4af:#ddd6fe>Eliminated Sound</gradient>"),
        RESTORED_SOUND(EditorKind.SOUND, Material.AMETHYST_SHARD, "Revived Sound", "effects.sounds.restored-sound",
            "<gradient:#a7f3d0:#bae6fd>Revived Sound</gradient>"),
        GLOBAL_DEATH_SOUND(EditorKind.SOUND, Material.GOAT_HORN, "Global Death Sound", "effects.sounds.global-death-sound",
            "<gradient:#c4b5fd:#f9a8d4>Global Death Sound</gradient>");

        private final EditorKind kind;
        private final Material icon;
        private final String label;
        private final String path;
        private final String title;

        EditorTarget(EditorKind kind, Material icon, String label, String path, String title) {
            this.kind = kind;
            this.icon = icon;
            this.label = label;
            this.path = path;
            this.title = title;
        }

        private EditorKind kind() {
            return kind;
        }

        private Material icon() {
            return icon;
        }

        private String label() {
            return label;
        }

        private String path() {
            return path;
        }

        private String title() {
            return title;
        }
    }

    private record PendingTextEdit(EditorTarget target) {
    }

    private static final class GuiSession {
        private final UUID viewerId;
        private final Inventory inventory;
        private Page page;
        private int playerPage;
        private int memorialPage;
        private int frame;
        private EditorTarget selectedTarget;

        private GuiSession(UUID viewerId, Inventory inventory) {
            this.viewerId = viewerId;
            this.inventory = inventory;
            this.page = Page.GAMEPLAY;
        }

        private UUID viewerId() {
            return viewerId;
        }

        private Inventory inventory() {
            return inventory;
        }

        private Page page() {
            return page;
        }

        private void setPage(Page page) {
            this.page = page;
        }

        private int playerPage() {
            return playerPage;
        }

        private void previousPlayerPage() {
            this.playerPage = Math.max(0, playerPage - 1);
        }

        private void nextPlayerPage(int maxPage) {
            this.playerPage = Math.min(maxPage, playerPage + 1);
        }

        private int memorialPage() {
            return memorialPage;
        }

        private void previousMemorialPage() {
            this.memorialPage = Math.max(0, memorialPage - 1);
        }

        private void nextMemorialPage(int maxPage) {
            this.memorialPage = Math.min(maxPage, memorialPage + 1);
        }

        private int frame() {
            return frame;
        }

        private void advanceFrame() {
            frame++;
        }

        private EditorTarget selectedTarget() {
            return selectedTarget;
        }

        private void setSelectedTarget(EditorTarget selectedTarget) {
            this.selectedTarget = selectedTarget;
        }
    }

    private static final class GuiHolder implements InventoryHolder {
        private final UUID viewerId;
        private Inventory inventory;

        private GuiHolder(UUID viewerId) {
            this.viewerId = viewerId;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
