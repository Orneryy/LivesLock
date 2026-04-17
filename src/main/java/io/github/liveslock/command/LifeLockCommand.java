package io.github.liveslock.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import io.github.liveslock.LifeLockPlugin;
import io.github.liveslock.config.ConfigService;
import io.github.liveslock.config.Settings;
import io.github.liveslock.data.PlayerDataStore;
import io.github.liveslock.gui.AnimatedConfigGui;
import io.github.liveslock.service.AltarPlacementService;
import io.github.liveslock.service.DeathLimitService;
import io.github.liveslock.service.GuideBookService;
import io.github.liveslock.service.LanguageService;
import io.github.liveslock.service.MemorialService;
import io.github.liveslock.service.ReviveService;
import io.github.liveslock.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class LifeLockCommand implements CommandExecutor, TabCompleter {

    private final LifeLockPlugin plugin;
    private final ConfigService configService;
    private final LanguageService languageService;
    private final DeathLimitService deathLimitService;
    private final PlayerDataStore playerDataStore;
    private final AnimatedConfigGui animatedConfigGui;
    private final ReviveService reviveService;
    private final AltarPlacementService altarPlacementService;
    private final GuideBookService guideBookService;
    private final MemorialService memorialService;

    public LifeLockCommand(LifeLockPlugin plugin, ConfigService configService, LanguageService languageService, DeathLimitService deathLimitService,
                           PlayerDataStore playerDataStore, AnimatedConfigGui animatedConfigGui,
                           ReviveService reviveService, AltarPlacementService altarPlacementService,
                           GuideBookService guideBookService, MemorialService memorialService) {
        this.plugin = plugin;
        this.configService = configService;
        this.languageService = languageService;
        this.deathLimitService = deathLimitService;
        this.playerDataStore = playerDataStore;
        this.animatedConfigGui = animatedConfigGui;
        this.reviveService = reviveService;
        this.altarPlacementService = altarPlacementService;
        this.guideBookService = guideBookService;
        this.memorialService = memorialService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Settings settings = configService.settings();
        if (args.length == 0) {
            if (sender instanceof Player player && hasAdmin(player) && settings.gui().enabled()) {
                animatedConfigGui.open(player);
                return true;
            }
            showStatus(sender, sender instanceof Player player ? resolved(player) : null);
            return true;
        }

        String subCommand = args[0].toLowerCase();
        switch (subCommand) {
            case "gui" -> {
                if (!(sender instanceof Player player)) {
                    Text.send(sender, settings.messages(), settings.messages().playerOnly());
                    return true;
                }
                if (!hasAdmin(sender)) {
                    Text.send(sender, settings.messages(), settings.messages().noPermission());
                    return true;
                }
                animatedConfigGui.open(player);
                return true;
            }
            case "status" -> {
                if (args.length >= 2) {
                    ResolvedTarget target = resolveTarget(args[1]).orElse(null);
                    if (target == null) {
                        Text.send(sender, settings.messages(), "<red>That player could not be found.</red>");
                        return true;
                    }
                    showStatus(sender, target);
                    return true;
                }
                showStatus(sender, sender instanceof Player player ? resolved(player) : null);
                return true;
            }
            case "language", "lang" -> {
                if (!(sender instanceof Player player) && args.length < 3) {
                    Text.send(sender, settings.messages(), "<red>Usage: /lifelock language <player> <en_us|pt_br></red>");
                    return true;
                }

                if (args.length == 2 && sender instanceof Player player) {
                    String updated = languageService.setPlayerLanguage(player.getUniqueId(), args[1]);
                    Text.sendPlain(player, languageService.translate(player, "messages.language-set-self",
                        "<gray>Your language is now <white>{language}</white>.</gray>"),
                        Map.of("language", languageService.languageLabel(updated)));
                    return true;
                }

                if (args.length < 3) {
                    Text.send(sender, settings.messages(), "<red>Usage: /lifelock language <player> <en_us|pt_br></red>");
                    return true;
                }
                if (!hasAdmin(sender)) {
                    Text.send(sender, settings.messages(), settings.messages().noPermission());
                    return true;
                }

                ResolvedTarget target = resolveTarget(args[1]).orElse(null);
                if (target == null) {
                    Text.send(sender, settings.messages(), "<red>That player could not be found.</red>");
                    return true;
                }

                String updated = languageService.setPlayerLanguage(target.uuid(), args[2]);
                Text.send(sender, settings.messages(),
                    "<gradient:#a7f3d0:#93c5fd>{player} now uses <white>{language}</white>.</gradient>",
                    Map.of("player", target.name(), "language", languageService.languageLabel(updated)));
                Player onlineTarget = Bukkit.getPlayer(target.uuid());
                if (onlineTarget != null) {
                    Text.sendPlain(onlineTarget, languageService.translate(onlineTarget, "messages.language-set-self",
                        "<gray>Your language is now <white>{language}</white>.</gray>"),
                        Map.of("language", languageService.languageLabel(updated)));
                }
                return true;
            }
            case "reload" -> {
                if (!hasAdmin(sender)) {
                    Text.send(sender, settings.messages(), settings.messages().noPermission());
                    return true;
                }
                configService.reload();
                playerDataStore.load();
                animatedConfigGui.restartTask();
                deathLimitService.applyOnlineStates();
                Text.send(sender, configService.settings().messages(), configService.settings().messages().reloaded());
                return true;
            }
            case "reset" -> {
                if (!hasAdmin(sender)) {
                    Text.send(sender, settings.messages(), settings.messages().noPermission());
                    return true;
                }
                if (args.length < 2) {
                    Text.send(sender, settings.messages(), "<red>Usage: /lifelock reset <player></red>");
                    return true;
                }
                ResolvedTarget target = resolveTarget(args[1]).orElse(null);
                if (target == null) {
                    Text.send(sender, settings.messages(), "<red>That player could not be found.</red>");
                    return true;
                }
                deathLimitService.resetPlayer(target.uuid());
                Text.send(sender, configService.settings().messages(), configService.settings().messages().playerReset(),
                    Map.of("player", target.name()));
                return true;
            }
            case "set", "add" -> {
                if (!hasAdmin(sender)) {
                    Text.send(sender, settings.messages(), settings.messages().noPermission());
                    return true;
                }
                if (args.length < 3) {
                    Text.send(sender, settings.messages(), "<red>Usage: /lifelock " + subCommand + " <player> <amount></red>");
                    return true;
                }
                ResolvedTarget target = resolveTarget(args[1]).orElse(null);
                if (target == null) {
                    Text.send(sender, settings.messages(), "<red>That player could not be found.</red>");
                    return true;
                }

                int amount;
                try {
                    amount = Integer.parseInt(args[2]);
                } catch (NumberFormatException exception) {
                    Text.send(sender, settings.messages(), "<red>Amount must be a number.</red>");
                    return true;
                }

                if ("set".equals(subCommand)) {
                    deathLimitService.setDeaths(target.uuid(), amount);
                } else {
                    deathLimitService.setDeaths(target.uuid(), deathLimitService.getDeaths(target.uuid()) + amount);
                }
                Text.send(sender, configService.settings().messages(), configService.settings().messages().playerSet(),
                    Map.of("player", target.name(), "deaths", String.valueOf(deathLimitService.getDeaths(target.uuid()))));
                return true;
            }
            case "godmode" -> {
                if (!hasAdmin(sender)) {
                    Text.send(sender, settings.messages(), settings.messages().noPermission());
                    return true;
                }
                if (args.length < 2) {
                    Text.send(sender, settings.messages(), "<red>Usage: /lifelock godmode <player></red>");
                    return true;
                }
                ResolvedTarget target = resolveTarget(args[1]).orElse(null);
                if (target == null) {
                    Text.send(sender, settings.messages(), "<red>That player could not be found.</red>");
                    return true;
                }

                boolean enabled = deathLimitService.toggleGodMode(target.uuid());
                Text.send(sender, configService.settings().messages(),
                    enabled ? configService.settings().messages().godmodeEnabled() : configService.settings().messages().godmodeDisabled(),
                    Map.of("player", target.name()));
                return true;
            }
            case "toggle" -> {
                if (!hasAdmin(sender)) {
                    Text.send(sender, settings.messages(), settings.messages().noPermission());
                    return true;
                }
                settings.gameplay().setEnabled(!settings.gameplay().enabled());
                configService.saveAndReload();
                deathLimitService.applyOnlineStates();
                Text.send(sender, configService.settings().messages(),
                    configService.settings().gameplay().enabled()
                        ? configService.settings().messages().pluginEnabled()
                        : configService.settings().messages().pluginDisabled());
                return true;
            }
            case "giverevive" -> {
                if (!hasAdmin(sender)) {
                    Text.send(sender, settings.messages(), settings.messages().noPermission());
                    return true;
                }

                Player targetPlayer;
                int amount = 1;
                if (args.length == 1) {
                    if (!(sender instanceof Player player)) {
                        Text.send(sender, settings.messages(), settings.messages().playerOnly());
                        return true;
                    }
                    targetPlayer = player;
                } else {
                    targetPlayer = Bukkit.getPlayerExact(args[1]);
                    if (targetPlayer == null) {
                        Text.send(sender, settings.messages(), "<red>That player must be online to receive the item.</red>");
                        return true;
                    }
                    if (args.length >= 3) {
                        try {
                            amount = Integer.parseInt(args[2]);
                        } catch (NumberFormatException exception) {
                            Text.send(sender, settings.messages(), "<red>Amount must be a number.</red>");
                            return true;
                        }
                    }
                }

                targetPlayer.getInventory().addItem(reviveService.createReviveStar(amount));
                Text.send(sender, settings.messages(),
                    "<green>Granted <yellow>{amount}</yellow> Revive Star(s) to <white>{player}</white>.</green>",
                    Map.of("amount", String.valueOf(amount), "player", targetPlayer.getName()));
                if (!sender.equals(targetPlayer)) {
                    Text.send(targetPlayer, settings.messages(),
                        "<gray>You received <yellow>{amount}</yellow> <gradient:#fde68a:#f59e0b>Revive Star(s)</gradient>.</gray>",
                        Map.of("amount", String.valueOf(amount)));
                }
                return true;
            }
            case "altarcore" -> {
                if (!hasAdmin(sender)) {
                    Text.send(sender, settings.messages(), settings.messages().noPermission());
                    return true;
                }

                Player targetPlayer;
                int amount = 1;
                if (args.length == 1) {
                    if (!(sender instanceof Player player)) {
                        Text.send(sender, settings.messages(), settings.messages().playerOnly());
                        return true;
                    }
                    targetPlayer = player;
                } else {
                    targetPlayer = Bukkit.getPlayerExact(args[1]);
                    if (targetPlayer == null) {
                        Text.send(sender, settings.messages(), "<red>That player must be online to receive the item.</red>");
                        return true;
                    }
                    if (args.length >= 3) {
                        try {
                            amount = Integer.parseInt(args[2]);
                        } catch (NumberFormatException exception) {
                            Text.send(sender, settings.messages(), "<red>Amount must be a number.</red>");
                            return true;
                        }
                    }
                }

                targetPlayer.getInventory().addItem(altarPlacementService.createAltarCore(amount));
                Text.send(sender, settings.messages(),
                    "<green>Granted <yellow>{amount}</yellow> Mourning Core(s) to <white>{player}</white>.</green>",
                    Map.of("amount", String.valueOf(amount), "player", targetPlayer.getName()));
                return true;
            }
            case "buildaltar" -> {
                if (!hasAdmin(sender)) {
                    Text.send(sender, settings.messages(), settings.messages().noPermission());
                    return true;
                }
                if (!(sender instanceof Player player)) {
                    Text.send(sender, settings.messages(), settings.messages().playerOnly());
                    return true;
                }

                boolean force = args.length >= 2 && "force".equalsIgnoreCase(args[1]);
                altarPlacementService.buildFromSight(player, force);
                return true;
            }
            case "testrevive" -> {
                if (!hasAdmin(sender)) {
                    Text.send(sender, settings.messages(), settings.messages().noPermission());
                    return true;
                }
                if (!(sender instanceof Player player)) {
                    Text.send(sender, settings.messages(), settings.messages().playerOnly());
                    return true;
                }
                ResolvedTarget target = args.length >= 2
                    ? resolveTarget(args[1]).orElse(null)
                    : resolved(player);
                if (target == null) {
                    Text.send(sender, settings.messages(), "<red>That player could not be found.</red>");
                    return true;
                }

                Location altar = reviveService.findNearbyAltar(player);
                if (altar == null) {
                    Text.send(sender, settings.messages(), "<red>Stand near a valid revival altar to run the test.</red>");
                    return true;
                }

                reviveService.startTestRitual(player, altar, target.uuid());
                return true;
            }
            case "guide" -> {
                String guideType = args.length >= 2 && ("admin".equalsIgnoreCase(args[1]) || "player".equalsIgnoreCase(args[1]))
                    ? args[1].toLowerCase()
                    : (hasAdmin(sender) ? "admin" : "player");
                int targetIndex = args.length >= 2 && ("admin".equalsIgnoreCase(args[1]) || "player".equalsIgnoreCase(args[1])) ? 2 : 1;

                if ("admin".equals(guideType) && !hasAdmin(sender)) {
                    Text.send(sender, settings.messages(), settings.messages().noPermission());
                    return true;
                }

                Player targetPlayer;
                if (args.length > targetIndex) {
                    if (!hasAdmin(sender)) {
                        Text.send(sender, settings.messages(), settings.messages().noPermission());
                        return true;
                    }
                    targetPlayer = Bukkit.getPlayerExact(args[targetIndex]);
                    if (targetPlayer == null) {
                        Text.send(sender, settings.messages(), "<red>That player must be online to receive the guide.</red>");
                        return true;
                    }
                } else {
                    if (!(sender instanceof Player player)) {
                        Text.send(sender, settings.messages(), settings.messages().playerOnly());
                        return true;
                    }
                    targetPlayer = player;
                }

                if ("player".equals(guideType)) {
                    guideBookService.givePlayerGuide(targetPlayer);
                } else {
                    guideBookService.giveAdminGuide(targetPlayer);
                }
                Text.send(sender, settings.messages(),
                    "<green>{type} guide delivered to <white>{player}</white>.</green>",
                    Map.of(
                        "type", "player".equals(guideType) ? "Player" : "Admin",
                        "player", targetPlayer.getName()
                    ));
                return true;
            }
            case "memorial" -> {
                if (!hasAdmin(sender)) {
                    Text.send(sender, settings.messages(), settings.messages().noPermission());
                    return true;
                }
                if (!(sender instanceof Player player)) {
                    Text.send(sender, settings.messages(), settings.messages().playerOnly());
                    return true;
                }

                UUID focus = null;
                if (args.length >= 2) {
                    ResolvedTarget target = resolveTarget(args[1]).orElse(null);
                    if (target == null) {
                        Text.send(sender, settings.messages(), "<red>That player could not be found.</red>");
                        return true;
                    }
                    focus = target.uuid();
                }

                memorialService.giveTo(player, focus);
                Text.send(sender, settings.messages(), "<gradient:#a7f3d0:#93c5fd>The Book Of Echoes has been placed in your inventory.</gradient>");
                return true;
            }
            case "restorealtar" -> {
                if (!hasAdmin(sender)) {
                    Text.send(sender, settings.messages(), settings.messages().noPermission());
                    return true;
                }
                if (!(sender instanceof Player player)) {
                    Text.send(sender, settings.messages(), settings.messages().playerOnly());
                    return true;
                }

                if (args.length >= 2 && "all".equalsIgnoreCase(args[1])) {
                    int restored = reviveService.restoreAllScars();
                    Text.send(sender, settings.messages(), restored > 0
                        ? "<gradient:#a7f3d0:#93c5fd>Restored <white>{count}</white> scarred altar area(s).</gradient>"
                        : "<yellow>No stored ritual scars were available to restore.</yellow>",
                        Map.of("count", String.valueOf(restored)));
                    return true;
                }

                boolean restored = reviveService.restoreNearestScar(player);
                Text.send(sender, settings.messages(), restored
                    ? "<gradient:#a7f3d0:#93c5fd>The nearest scarred altar has been restored.</gradient>"
                    : "<yellow>No scarred altar was close enough to restore.</yellow>");
                return true;
            }
            case "preview" -> {
                if (!hasAdmin(sender)) {
                    Text.send(sender, settings.messages(), settings.messages().noPermission());
                    return true;
                }
                if (!(sender instanceof Player player)) {
                    Text.send(sender, settings.messages(), settings.messages().playerOnly());
                    return true;
                }

                String mode = args.length >= 2 ? args[1].toLowerCase() : "all";
                return previewMode(player, mode);
            }
            default -> {
                Text.send(sender, settings.messages(), settings.messages().usage());
                return true;
            }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filter(List.of("gui", "status", "language", "reload", "reset", "set", "add", "godmode", "toggle",
                "giverevive", "altarcore", "buildaltar", "testrevive", "guide", "preview", "restorealtar", "memorial"), args[0]);
        }
        if (args.length == 2 && List.of("status", "reset", "set", "add", "godmode", "giverevive", "altarcore", "testrevive", "memorial").contains(args[0].toLowerCase())) {
            return filter(targetNames(), args[1]);
        }
        if (args.length == 2 && "buildaltar".equalsIgnoreCase(args[0])) {
            return filter(List.of("force"), args[1]);
        }
        if (args.length == 2 && "guide".equalsIgnoreCase(args[0])) {
            return filter(List.of("admin", "player"), args[1]);
        }
        if (args.length == 3 && "guide".equalsIgnoreCase(args[0])) {
            return filter(targetNames(), args[2]);
        }
        if (args.length == 2 && List.of("language", "lang").contains(args[0].toLowerCase())) {
            if (sender instanceof Player && !hasAdmin(sender)) {
                return filter(languageService.availableLanguages(), args[1]);
            }
            return filter(targetNames(), args[1]);
        }
        if (args.length == 3 && List.of("language", "lang").contains(args[0].toLowerCase())) {
            return filter(languageService.availableLanguages(), args[2]);
        }
        if (args.length == 2 && "preview".equalsIgnoreCase(args[0])) {
            return filter(List.of("all", "warning", "lastlife", "death", "eliminated", "revived", "ritual"), args[1]);
        }
        if (args.length == 2 && "restorealtar".equalsIgnoreCase(args[0])) {
            return filter(List.of("all"), args[1]);
        }
        return List.of();
    }

    private void showStatus(CommandSender sender, ResolvedTarget target) {
        Settings settings = configService.settings();
        if (target == null) {
            Text.send(sender, settings.messages(), settings.messages().usage());
            return;
        }

        Map<String, String> placeholders = Map.of(
            "player", target.name(),
            "deaths", String.valueOf(deathLimitService.getDeaths(target.uuid())),
            "max_deaths", String.valueOf(settings.gameplay().maxDeaths()),
            "remaining", String.valueOf(deathLimitService.getRemainingLives(target.uuid())),
            "status", deathLimitService.localizedStatus(sender instanceof Player player ? player : null, target.uuid())
        );
        if (sender instanceof Player player) {
            String key = player.getUniqueId().equals(target.uuid()) ? "messages.status-self" : "messages.status-other";
            String fallback = player.getUniqueId().equals(target.uuid()) ? settings.messages().statusSelf() : settings.messages().statusOther();
            Text.sendPlain(player, languageService.translate(player, key, fallback), placeholders);
            return;
        }

        String template = settings.messages().statusOther();
        Text.send(sender, settings.messages(), template, placeholders);
    }

    private Optional<ResolvedTarget> resolveTarget(String input) {
        Player online = Bukkit.getPlayerExact(input);
        if (online != null) {
            playerDataStore.remember(online);
            return Optional.of(resolved(online));
        }

        Optional<UUID> known = playerDataStore.findUuidByName(input);
        if (known.isPresent()) {
            UUID uuid = known.get();
            Player knownOnline = Bukkit.getPlayer(uuid);
            if (knownOnline != null) {
                playerDataStore.remember(knownOnline);
                return Optional.of(new ResolvedTarget(uuid, knownOnline.getName()));
            }
            return Optional.of(new ResolvedTarget(uuid, playerDataStore.getKnownName(uuid)));
        }

        return Optional.empty();
    }

    private ResolvedTarget resolved(Player player) {
        return new ResolvedTarget(player.getUniqueId(), player.getName());
    }

    private boolean previewMode(Player player, String mode) {
        switch (mode) {
            case "all" -> {
                Text.send(player, configService.settings().messages(),
                    "<gray>Running the <gradient:#bae6fd:#ddd6fe>solo preview suite</gradient>...</gray>");
                previewWarning(player);
                schedulePreview(player, 34L, this::previewLastLife);
                schedulePreview(player, 72L, this::previewDeath);
                schedulePreview(player, 112L, this::previewEliminated);
                schedulePreview(player, 156L, this::previewRevived);
                schedulePreview(player, 192L, previewPlayer -> Text.sendPlain(previewPlayer,
                    "<gray>Stand at an altar and use <white>/lifelock preview ritual</white> for the full revive sequence.</gray>"));
                return true;
            }
            case "warning" -> {
                previewWarning(player);
                return true;
            }
            case "lastlife" -> {
                previewLastLife(player);
                return true;
            }
            case "death" -> {
                previewDeath(player);
                return true;
            }
            case "eliminated" -> {
                previewEliminated(player);
                return true;
            }
            case "revived" -> {
                previewRevived(player);
                return true;
            }
            case "ritual" -> {
                Location altar = reviveService.findNearbyAltar(player);
                if (altar == null) {
                    Text.sendPlain(player, languageService.translate(player, "ritual.no-altar-nearby",
                        "<red>Stand near a valid altar to preview the ritual.</red>"));
                    return true;
                }
                reviveService.startPreviewRitual(player, altar);
                return true;
            }
            default -> {
                Text.send(player, configService.settings().messages(),
                    "<red>Usage: /lifelock preview <all|warning|lastlife|death|eliminated|revived|ritual></red>");
                return true;
            }
        }
    }

    private void previewWarning(Player player) {
        int remaining = sampleRemainingLives();
        DeathLimitService.DeathResult result = sampleDeathResult(player, remaining);
        Text.sendPlain(player, languageService.translate(player, "messages.life-lost",
            "<gray>Your life frays at the edges. <white>{remaining}</white> lives remain.</gray>"),
            previewPlaceholders(player, result));
        deathLimitService.previewWarning(player, remaining);
    }

    private void previewDeath(Player player) {
        DeathLimitService.DeathResult result = sampleDeathResult(player, Math.max(1, configService.settings().gameplay().maxDeaths() - 1));
        deathLimitService.broadcastDeathMessage(result);
        deathLimitService.playGlobalDeathSound();
        Text.send(player, configService.settings().messages(),
            "<gray>Broadcast and global death sound previewed.</gray>");
    }

    private void previewLastLife(Player player) {
        DeathLimitService.DeathResult result = sampleDeathResult(player, 1);
        Text.sendPlain(player, languageService.translate(player, "messages.life-lost",
            "<gray>Your life frays at the edges. <white>{remaining}</white> lives remain.</gray>"),
            previewPlaceholders(player, result));
        deathLimitService.previewLastLife(player);
    }

    private void previewEliminated(Player player) {
        DeathLimitService.DeathResult result = sampleDeathResult(player, 0);
        deathLimitService.broadcastDeathMessage(result);
        deathLimitService.playGlobalDeathSound();
        Text.sendPlain(player, languageService.translate(player, "messages.final-death",
            "<gray><white>{player}</white> has fallen beyond return. Spectator mode now binds them.</gray>"),
            previewPlaceholders(player, result));
        deathLimitService.previewElimination(player, player.getName());
    }

    private void previewRevived(Player player) {
        deathLimitService.previewRevival(player, player.getName());
        Text.send(player, configService.settings().messages(),
            "<gray>Revived title, sound, and broadcast previewed.</gray>");
    }

    private void schedulePreview(Player player, long delay, java.util.function.Consumer<Player> action) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                action.accept(player);
            }
        }, delay);
    }

    private DeathLimitService.DeathResult sampleDeathResult(Player player, int remaining) {
        int maxDeaths = configService.settings().gameplay().maxDeaths();
        int clampedRemaining = Math.max(0, Math.min(maxDeaths, remaining));
        int deaths = Math.max(0, maxDeaths - clampedRemaining);
        return new DeathLimitService.DeathResult(player.getUniqueId(), player.getName(), deaths, clampedRemaining, clampedRemaining <= 0);
    }

    private int sampleRemainingLives() {
        int maxDeaths = configService.settings().gameplay().maxDeaths();
        return Math.max(1, Math.min(maxDeaths, Math.max(1, configService.settings().gameplay().warningThreshold())));
    }

    private Map<String, String> previewPlaceholders(Player player, DeathLimitService.DeathResult result) {
        String status = result.locked()
            ? languageService.translate(player, "status.eliminated", "Eliminated")
            : result.remaining() == 1
                ? languageService.translate(player, "status.last_life", "Last Life")
                : languageService.translate(player, "status.active", "Active");
        return Map.of(
            "player", player.getName(),
            "deaths", String.valueOf(result.deaths()),
            "max_deaths", String.valueOf(configService.settings().gameplay().maxDeaths()),
            "remaining", String.valueOf(result.remaining()),
            "status", status
        );
    }

    private boolean hasAdmin(CommandSender sender) {
        return sender.hasPermission(configService.settings().gameplay().adminPermission());
    }

    private List<String> targetNames() {
        List<String> names = new ArrayList<>(Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList()));
        for (UUID uuid : playerDataStore.trackedPlayers()) {
            String name = playerDataStore.getKnownName(uuid);
            if (!names.contains(name)) {
                names.add(name);
            }
        }
        return names;
    }

    private List<String> filter(List<String> values, String input) {
        String lowered = input.toLowerCase();
        return values.stream()
            .filter(value -> value.toLowerCase().startsWith(lowered))
            .sorted()
            .collect(Collectors.toCollection(ArrayList::new));
    }

    private record ResolvedTarget(UUID uuid, String name) {
    }
}
