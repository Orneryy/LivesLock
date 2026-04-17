package io.github.liveslock.config;

import java.io.IOException;
import io.github.liveslock.LifeLockPlugin;
import org.bukkit.configuration.file.FileConfiguration;

public final class ConfigService {

    private final LifeLockPlugin plugin;
    private Settings settings;

    public ConfigService(LifeLockPlugin plugin) {
        this.plugin = plugin;
    }

    public void reload() {
        plugin.reloadConfig();
        FileConfiguration config = plugin.getConfig();
        if (migrateVisualDefaults(config)) {
            plugin.saveConfig();
        }
        this.settings = Settings.from(config);
    }

    public void save() {
        FileConfiguration config = plugin.getConfig();
        settings.writeTo(config);
        try {
            config.save(plugin.getDataFolder().toPath().resolve("config.yml").toFile());
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save config.yml: " + exception.getMessage());
        }
    }

    public void saveAndReload() {
        save();
        reload();
    }

    public void updateValue(String path, Object value) {
        FileConfiguration config = plugin.getConfig();
        config.set(path, value);
        plugin.saveConfig();
        reload();
    }

    public Settings settings() {
        return settings;
    }

    private boolean migrateVisualDefaults(FileConfiguration config) {
        boolean changed = false;

        changed |= replaceIfMatchesAny(config, "effects.titles.warning-title",
            "<gradient:#f9a8d4:#fdba74>Fragile Thread</gradient>",
            "<gradient:#fbbf24:#f97316>Low Lives</gradient>");
        changed |= replaceIfMatchesAny(config, "effects.titles.warning-subtitle",
            "<gray><white>{remaining}</white> lives still remain. Hold fast.</gray>",
            "<gray><white>{remaining}</white> soft lights remain. Hold fast.</gray>",
            "<gray><yellow>{remaining}</yellow> remaining. Play carefully.</gray>",
            "<gray><white>{remaining}</white> lives remain. Stay sharp.</gray>");
        changed |= replaceIfMatchesAny(config, "effects.titles.last-life-title",
            "<gradient:#fb7185:#ef4444>Last Life</gradient>",
            "<gradient:#fb7185:#ef4444>Final Light</gradient>");
        changed |= replaceIfMatchesAny(config, "effects.titles.last-life-subtitle",
            "<gray>One life remains. Guard it well.</gray>",
            "<gray>One light remains. Guard it well.</gray>");
        changed |= replaceIfMatchesAny(config, "effects.titles.locked-title",
            "<gradient:#fda4af:#f9a8d4>Soul Unmoored</gradient>",
            "<gradient:#fb7185:#ef4444>Out Of Lives</gradient>",
            "<gradient:#fb7185:#ef4444>No Lives Left</gradient>");
        changed |= replaceIfMatchesAny(config, "effects.titles.locked-subtitle",
            "<gray>Your final life slipped into the hush.</gray>",
            "<gray>Your final light slipped into the hush.</gray>",
            "<gray>You are now locked in spectator mode.</gray>",
            "<gray>You are locked to spectator mode.</gray>");
        changed |= replaceIfMatchesAny(config, "effects.titles.restored-title",
            "<gradient:#a7f3d0:#bae6fd>Life Returned</gradient>",
            "<gradient:#a7f3d0:#bae6fd>Light Returned</gradient>",
            "<gradient:#86efac:#22c55e>Lives Restored</gradient>",
            "<gradient:#86efac:#22c55e>Back In The Game</gradient>");
        changed |= replaceIfMatchesAny(config, "effects.titles.restored-subtitle",
            "<gray>The altar has called your soul back to the living.</gray>",
            "<gray>A borrowed dawn answers your name.</gray>",
            "<gray>You can rejoin the match.</gray>",
            "<gray>Your life counter has been restored.</gray>");
        changed |= replaceIfMatchesAny(config, "effects.titles.global-eliminated-title",
            "<gradient:#fda4af:#fecdd3>{player} Was Eliminated</gradient>");
        changed |= replaceIfMatchesAny(config, "effects.titles.global-eliminated-subtitle",
            "<gray>Their final life has gone still.</gray>",
            "<gray>Their last light has gone still.</gray>");
        changed |= replaceIfMatchesAny(config, "effects.titles.global-revived-title",
            "<gradient:#a7f3d0:#c4b5fd>{player} Was Revived</gradient>");
        changed |= replaceIfMatchesAny(config, "effects.titles.global-revived-subtitle",
            "<gray>The altar restored a life once lost.</gray>",
            "<gray>The altar called a soul back home.</gray>");

        changed |= replaceIfMatchesAny(config, "gui.title",
            "<gradient:#f9a8d4:#93c5fd>LivesLock Console</gradient>",
            "<gradient:#7dd3fc:#2563eb>LivesLock Console</gradient>",
            "<gradient:#7dd3fc:#2563eb>LivesLock Control</gradient>",
            "<gradient:#f9a8d4:#93c5fd>LifeLock Console</gradient>",
            "<gradient:#7dd3fc:#2563eb>LifeLock Console</gradient>",
            "<gradient:#7dd3fc:#2563eb>LifeLock Control</gradient>");
        changed |= replaceIfMatchesAny(config, "gui.accent-color",
            "#f9a8d4",
            "#48c6ef");

        changed |= replaceIfMatchesAny(config, "messages.prefix",
            "<gray>[</gray><gradient:#f9a8d4:#93c5fd>LivesLock</gradient><gray>]</gray> ",
            "<gray>[</gray><gradient:#7dd3fc:#2563eb>LivesLock</gradient><gray>]</gray> ",
            "<gray>[</gray><gradient:#f9a8d4:#93c5fd>LifeLock</gradient><gray>]</gray> ",
            "<gray>[</gray><gradient:#7dd3fc:#2563eb>LifeLock</gradient><gray>]</gray> ");
        changed |= replaceIfMatchesAny(config, "messages.usage",
            "<gray>Use:</gray> <aqua>/lifelock gui</aqua><gray>,</gray> <aqua>status</aqua><gray>,</gray> <aqua>language</aqua><gray>,</gray> <aqua>reload</aqua><gray>,</gray> <aqua>reset</aqua><gray>,</gray> <aqua>set</aqua><gray>,</gray> <aqua>add</aqua><gray>,</gray> <aqua>godmode</aqua><gray>,</gray> <aqua>toggle</aqua><gray>,</gray> <aqua>giverevive</aqua><gray>,</gray> <aqua>altarcore</aqua><gray>,</gray> <aqua>buildaltar</aqua><gray>,</gray> <aqua>testrevive</aqua><gray>,</gray> <aqua>guide</aqua><gray>,</gray> <aqua>preview</aqua><gray>,</gray> <aqua>restorealtar</aqua><gray>,</gray> <aqua>memorial</aqua>",
            "<gray>Use:</gray> <aqua>/lifelock gui</aqua><gray>,</gray> <aqua>status</aqua><gray>,</gray> <aqua>reload</aqua><gray>,</gray> <aqua>reset</aqua><gray>,</gray> <aqua>set</aqua><gray>,</gray> <aqua>add</aqua><gray>,</gray> <aqua>godmode</aqua><gray>,</gray> <aqua>toggle</aqua><gray>,</gray> <aqua>giverevive</aqua><gray>,</gray> <aqua>testrevive</aqua><gray>,</gray> <aqua>guide</aqua>",
            "<gray>Use:</gray> <aqua>/lifelock gui</aqua><gray>,</gray> <aqua>status</aqua><gray>,</gray> <aqua>reload</aqua><gray>,</gray> <aqua>reset</aqua><gray>,</gray> <aqua>set</aqua><gray>,</gray> <aqua>add</aqua><gray>,</gray> <aqua>godmode</aqua><gray>,</gray> <aqua>toggle</aqua><gray>,</gray> <aqua>giverevive</aqua><gray>,</gray> <aqua>testrevive</aqua><gray>,</gray> <aqua>guide</aqua><gray>,</gray> <aqua>preview</aqua>",
            "<gray>Use:</gray> <aqua>/lifelock gui</aqua><gray>,</gray> <aqua>status</aqua><gray>,</gray> <aqua>reload</aqua><gray>,</gray> <aqua>reset</aqua><gray>,</gray> <aqua>set</aqua><gray>,</gray> <aqua>add</aqua><gray>,</gray> <aqua>godmode</aqua><gray>,</gray> <aqua>toggle</aqua><gray>,</gray> <aqua>giverevive</aqua><gray>,</gray> <aqua>testrevive</aqua><gray>,</gray> <aqua>guide</aqua><gray>,</gray> <aqua>preview</aqua><gray>,</gray> <aqua>restorealtar</aqua><gray>,</gray> <aqua>memorial</aqua>");
        changed |= replaceIfMatchesAny(config, "messages.life-lost",
            "<gray><gradient:#fda4af:#fdba74>Your life frays at the edges.</gradient> <white>{remaining}</white> lives remain.</gray>",
            "<gray><gradient:#fda4af:#fdba74>Your light flickers.</gradient> <white>{remaining}</white> lives remain.</gray>",
            "<gray><gradient:#fb7185:#f97316>You died.</gradient> <white>{remaining}</white> lives remain.</gray>",
            "<gray>Deaths:</gray> <yellow>{deaths}</yellow><gray>/</gray><yellow>{max_deaths}</yellow> <gray>| Lives left:</gray> <aqua>{remaining}</aqua>");
        changed |= replaceIfMatchesAny(config, "messages.final-death",
            "<gray><white>{player}</white> has been wrapped in hush. Spectator mode took hold.</gray>",
            "<gray><red>{player}</red> has no lives left. Spectator mode is now active.</gray>",
            "<red>{player}</red><gray> is out of lives and locked to spectator mode.</gray>");
        changed |= replaceIfMatchesAny(config, "messages.death-broadcast",
            "<gray><white>{player}</white> fell. <gradient:#c4b5fd:#93c5fd>{remaining}</gradient> lives remain.</gray>",
            "<gray><red>{player}</red> died. <aqua>{remaining}</aqua> lives remain.</gray>",
            "<gray><red>{player}</red> died. <aqua>{remaining}</aqua> lives remaining.</gray>");
        changed |= replaceIfMatchesAny(config, "messages.locked-reminder",
            "<gray>Your lives are spent. Spectator mode holds you here.</gray>",
            "<gray>Your light is spent. Spectator mode holds you here.</gray>",
            "<gray><red>No lives left.</red> You cannot leave spectator mode.</gray>",
            "<red>You are out of lives and cannot leave spectator mode.</red>");
        changed |= replaceIfMatchesAny(config, "messages.status-self",
            "<gray><gradient:#f9a8d4:#93c5fd>Life Report</gradient> <gray>| Status:</gray> <white>{status}</white> <gray>| Deaths:</gray> <#fbcfe8>{deaths}</#fbcfe8><gray>/</gray><#fbcfe8>{max_deaths}</#fbcfe8> <gray>| Lives:</gray> <#bfdbfe>{remaining}</#bfdbfe>",
            "<gray><gradient:#7dd3fc:#2563eb>Life Report</gradient> <gray>| Status:</gray> <white>{status}</white> <gray>| Deaths:</gray> <yellow>{deaths}</yellow><gray>/</gray><yellow>{max_deaths}</yellow> <gray>| Lives:</gray> <aqua>{remaining}</aqua>",
            "<gray>Your record:</gray> <yellow>{deaths}</yellow><gray>/</gray><yellow>{max_deaths}</yellow> <gray>deaths |</gray> <aqua>{remaining}</aqua><gray> lives left</gray>");
        changed |= replaceIfMatchesAny(config, "messages.status-other",
            "<gray><white>{player}</white> <gray>| Status:</gray> <white>{status}</white> <gray>| Deaths:</gray> <#fbcfe8>{deaths}</#fbcfe8><gray>/</gray><#fbcfe8>{max_deaths}</#fbcfe8> <gray>| Lives:</gray> <#bfdbfe>{remaining}</#bfdbfe>",
            "<gray><white>{player}</white> <gray>| Status:</gray> <white>{status}</white> <gray>| Deaths:</gray> <yellow>{deaths}</yellow><gray>/</gray><yellow>{max_deaths}</yellow> <gray>| Lives:</gray> <aqua>{remaining}</aqua>",
            "<gray>{player}:</gray> <yellow>{deaths}</yellow><gray>/</gray><yellow>{max_deaths}</yellow> <gray>deaths |</gray> <aqua>{remaining}</aqua><gray> lives left</gray>");
        changed |= replaceIfMatchesAny(config, "messages.spectator-chat-format",
            "<gray>[</gray><gradient:#c4b5fd:#93c5fd>Spirit</gradient><gray>]</gray> <white>{player}</white><gray>:</gray> <gray><italic>{message}</italic></gray>");
        changed |= replaceIfMatchesAny(config, "messages.reloaded",
            "<gradient:#a7f3d0:#93c5fd>LivesLock configuration reloaded.</gradient>",
            "<green>LivesLock configuration reloaded.</green>",
            "<gradient:#a7f3d0:#93c5fd>LifeLock configuration reloaded.</gradient>",
            "<green>LifeLock configuration reloaded.</green>");
        changed |= replaceIfMatchesAny(config, "messages.player-reset",
            "<gradient:#a7f3d0:#93c5fd>{player} has been reset to a clean slate.</gradient>",
            "<green>{player} has been reset to a clean slate.</green>",
            "<green>{player} has been reset to 0 deaths.</green>");
        changed |= replaceIfMatchesAny(config, "messages.player-set",
            "<gradient:#a7f3d0:#93c5fd>{player} now carries <#fbcfe8>{deaths}</#fbcfe8> recorded deaths.</gradient>",
            "<green>{player} now has <yellow>{deaths}</yellow> deaths recorded.</green>",
            "<green>{player} now has <yellow>{deaths}</yellow> deaths.</green>");
        changed |= replaceIfMatchesAny(config, "messages.player-lives",
            "<gradient:#a7f3d0:#93c5fd>{player} now has <#bfdbfe>{remaining}</#bfdbfe> remaining lives.</gradient>",
            "<green>{player} now has <aqua>{remaining}</aqua> remaining lives.</green>");
        changed |= replaceIfMatchesAny(config, "messages.godmode-enabled",
            "<gradient:#bae6fd:#c4b5fd>{player} now walks beneath godmode.</gradient>",
            "<aqua>{player} now has god mode enabled.</aqua>");
        changed |= replaceIfMatchesAny(config, "messages.godmode-disabled",
            "<gray>{player} has returned to mortal rules.</gray>",
            "<gray>{player} no longer has god mode.</gray>");
        changed |= replaceIfMatchesAny(config, "messages.plugin-enabled",
            "<gradient:#a7f3d0:#bae6fd>LivesLock has been enabled.</gradient>",
            "<green>LivesLock has been enabled.</green>",
            "<gradient:#a7f3d0:#bae6fd>LifeLock has been enabled.</gradient>",
            "<green>LifeLock has been enabled.</green>");
        changed |= replaceIfMatchesAny(config, "messages.plugin-disabled",
            "<gradient:#fde68a:#f9a8d4>LivesLock has been disabled.</gradient>",
            "<yellow>LivesLock has been disabled.</yellow>",
            "<gradient:#fde68a:#f9a8d4>LifeLock has been disabled.</gradient>",
            "<yellow>LifeLock has been disabled.</yellow>");
        changed |= replaceIfMatchesAny(config, "messages.gui-saved",
            "<gradient:#a7f3d0:#93c5fd>Setting updated and saved.</gradient>",
            "<green>Setting updated and saved.</green>");
        changed |= replaceIfMatchesAny(config, "messages.gui-reloaded",
            "<gradient:#a7f3d0:#93c5fd>GUI reloaded values from disk.</gradient>",
            "<green>GUI reloaded values from disk.</green>");

        changed |= ensureDefault(config, "revival.duration-ticks", 160);
        changed |= ensureDefault(config, "revival.desolation-radius", 10);
        changed |= ensureDefault(config, "revival.desolation-strength", 7);
        changed |= ensureDefault(config, "revival.desolation-max-blocks", 9000);
        changed |= ensureDefault(config, "revival.altar-guidance-enabled", true);
        changed |= ensureDefault(config, "revival.test-mode-enabled", true);
        changed |= ensureDefault(config, "revival.relic-drops-enabled", true);
        changed |= ensureDefaultList(config, "revival.allowed-worlds");
        changed |= ensureDefaultList(config, "revival.blocked-worlds");
        changed |= ensureDefault(config, "language.default-language", "en_us");
        changed |= ensureDefault(config, "language.available-languages", java.util.List.of("en_us", "pt_br"));

        return changed;
    }

    private boolean replaceIfMatchesAny(FileConfiguration config, String path, String replacement, String... candidates) {
        String current = config.getString(path);
        if (current == null) {
            config.set(path, replacement);
            return true;
        }

        for (String candidate : candidates) {
            if (candidate.equals(current)) {
                config.set(path, replacement);
                return true;
            }
        }
        return false;
    }

    private boolean ensureDefault(FileConfiguration config, String path, Object value) {
        if (config.contains(path)) {
            return false;
        }
        config.set(path, value);
        return true;
    }

    private boolean ensureDefaultList(FileConfiguration config, String path) {
        if (config.contains(path)) {
            return false;
        }
        config.set(path, java.util.List.of());
        return true;
    }
}
