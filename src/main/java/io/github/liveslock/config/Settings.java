package io.github.liveslock.config;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.configuration.file.FileConfiguration;

public final class Settings {

    private final Gameplay gameplay;
    private final Language language;
    private final Revival revival;
    private final Storage storage;
    private final Effects effects;
    private final Gui gui;
    private final Messages messages;

    private Settings(Gameplay gameplay, Language language, Revival revival, Storage storage, Effects effects, Gui gui, Messages messages) {
        this.gameplay = gameplay;
        this.language = language;
        this.revival = revival;
        this.storage = storage;
        this.effects = effects;
        this.gui = gui;
        this.messages = messages;
    }

    public static Settings from(FileConfiguration config) {
        Gameplay gameplay = new Gameplay(
            config.getBoolean("gameplay.enabled", true),
            config.getInt("gameplay.max-deaths", 3),
            config.getInt("gameplay.warning-threshold", 1),
            config.getInt("gameplay.spectator-delay-ticks", 2),
            config.getBoolean("gameplay.announce-final-death", true),
            config.getBoolean("gameplay.lock-players-in-spectator", true),
            config.getString("gameplay.restored-game-mode", "SURVIVAL"),
            config.getString("gameplay.bypass-permission", "lifelock.bypass"),
            config.getString("gameplay.admin-permission", "lifelock.admin")
        );

        Language language = new Language(
            normalizeLanguage(config.getString("language.default-language", "en_us")),
            sanitizeLanguages(config.getStringList("language.available-languages"))
        );

        Revival revival = new Revival(
            Math.max(60, config.getInt("revival.duration-ticks",
                config.getInt("gameplay.revive-ritual-duration-ticks", 160))),
            Math.max(6, config.getInt("revival.desolation-radius", 10)),
            Math.max(1, Math.min(8, config.getInt("revival.desolation-strength", 7))),
            Math.max(256, config.getInt("revival.desolation-max-blocks", 9000)),
            config.getBoolean("revival.altar-guidance-enabled", true),
            config.getBoolean("revival.test-mode-enabled", true),
            config.getBoolean("revival.relic-drops-enabled", true),
            List.copyOf(config.getStringList("revival.allowed-worlds")),
            List.copyOf(config.getStringList("revival.blocked-worlds"))
        );

        Storage storage = new Storage(
            config.getString("storage.file-name", "player-data.yml"),
            config.getBoolean("storage.auto-save", true)
        );

        Titles titles = new Titles(
            config.getBoolean("effects.titles.enabled", true),
            config.getString("effects.titles.warning-title", "<gradient:#f9a8d4:#fdba74>Fragile Thread</gradient>"),
            config.getString("effects.titles.warning-subtitle", "<gray><white>{remaining}</white> lives still remain. Hold fast.</gray>"),
            config.getString("effects.titles.last-life-title", "<gradient:#fb7185:#ef4444>Last Life</gradient>"),
            config.getString("effects.titles.last-life-subtitle", "<gray>One life remains. Guard it well.</gray>"),
            config.getString("effects.titles.locked-title", "<gradient:#fda4af:#f9a8d4>Soul Unmoored</gradient>"),
            config.getString("effects.titles.locked-subtitle", "<gray>Your final life slipped into the hush.</gray>"),
            config.getString("effects.titles.restored-title", "<gradient:#a7f3d0:#bae6fd>Life Returned</gradient>"),
            config.getString("effects.titles.restored-subtitle", "<gray>The altar has called your soul back to the living.</gray>"),
            config.getString("effects.titles.global-eliminated-title", "<gradient:#fda4af:#fecdd3>{player} Was Eliminated</gradient>"),
            config.getString("effects.titles.global-eliminated-subtitle", "<gray>Their final life has gone still.</gray>"),
            config.getString("effects.titles.global-revived-title", "<gradient:#a7f3d0:#c4b5fd>{player} Was Revived</gradient>"),
            config.getString("effects.titles.global-revived-subtitle", "<gray>The altar restored a life once lost.</gray>")
        );

        Sounds sounds = new Sounds(
            config.getBoolean("effects.sounds.enabled", true),
            config.getString("effects.sounds.warning-sound", "BLOCK_NOTE_BLOCK_PLING"),
            config.getString("effects.sounds.last-life-sound", "BLOCK_RESPAWN_ANCHOR_DEPLETE"),
            config.getString("effects.sounds.locked-sound", "UI_TOAST_CHALLENGE_COMPLETE"),
            config.getString("effects.sounds.restored-sound", "ENTITY_PLAYER_LEVELUP"),
            config.getBoolean("effects.sounds.global-death-enabled", true),
            config.getString("effects.sounds.global-death-sound", "ENTITY_WITHER_SPAWN"),
            (float) config.getDouble("effects.sounds.volume", 1.0D),
            (float) config.getDouble("effects.sounds.pitch", 1.0D),
            (float) config.getDouble("effects.sounds.global-death-volume", 0.9D),
            (float) config.getDouble("effects.sounds.global-death-pitch", 1.0D)
        );

        Particles particles = new Particles(
            config.getBoolean("effects.particles.enabled", true),
            config.getString("effects.particles.warning-particle", "TOTEM_OF_UNDYING"),
            config.getString("effects.particles.locked-particle", "SOUL_FIRE_FLAME"),
            config.getString("effects.particles.restored-particle", "HAPPY_VILLAGER"),
            config.getInt("effects.particles.count", 30)
        );

        Effects effects = new Effects(titles, sounds, particles);

        Gui gui = new Gui(
            config.getBoolean("gui.enabled", true),
            config.getBoolean("gui.animated", true),
            Math.max(2, config.getInt("gui.refresh-ticks", 6)),
            config.getString("gui.title", "<gradient:#f9a8d4:#93c5fd>LivesLock Console</gradient>"),
            config.getString("gui.accent-color", "#f9a8d4")
        );

        Messages messages = new Messages(
            config.getString("messages.prefix", "<gray>[</gray><gradient:#f9a8d4:#93c5fd>LivesLock</gradient><gray>]</gray> "),
            config.getString("messages.player-only", "<red>Only players can use this command.</red>"),
            config.getString("messages.no-permission", "<red>You do not have permission for that.</red>"),
            config.getString("messages.usage", "<gray>Use:</gray> <aqua>/lifelock gui</aqua><gray>,</gray> <aqua>status</aqua><gray>,</gray> <aqua>language</aqua><gray>,</gray> <aqua>reload</aqua><gray>,</gray> <aqua>reset</aqua><gray>,</gray> <aqua>set</aqua><gray>,</gray> <aqua>add</aqua><gray>,</gray> <aqua>godmode</aqua><gray>,</gray> <aqua>toggle</aqua><gray>,</gray> <aqua>giverevive</aqua><gray>,</gray> <aqua>altarcore</aqua><gray>,</gray> <aqua>buildaltar</aqua><gray>,</gray> <aqua>testrevive</aqua><gray>,</gray> <aqua>guide</aqua><gray>,</gray> <aqua>preview</aqua><gray>,</gray> <aqua>restorealtar</aqua><gray>,</gray> <aqua>memorial</aqua>"),
            config.getString("messages.life-lost", "<gray><gradient:#fda4af:#fdba74>Your life frays at the edges.</gradient> <white>{remaining}</white> lives remain.</gray>"),
            config.getString("messages.final-death", "<gray><white>{player}</white> has been wrapped in hush. Spectator mode took hold.</gray>"),
            config.getString("messages.death-broadcast", "<gray><white>{player}</white> fell. <gradient:#c4b5fd:#93c5fd>{remaining}</gradient> lives remain.</gray>"),
            config.getString("messages.locked-reminder", "<gray>Your lives are spent. Spectator mode holds you here.</gray>"),
            config.getString("messages.status-self", "<gray><gradient:#f9a8d4:#93c5fd>Life Report</gradient> <gray>| Status:</gray> <white>{status}</white> <gray>| Deaths:</gray> <#fbcfe8>{deaths}</#fbcfe8><gray>/</gray><#fbcfe8>{max_deaths}</#fbcfe8> <gray>| Lives:</gray> <#bfdbfe>{remaining}</#bfdbfe>"),
            config.getString("messages.status-other", "<gray><white>{player}</white> <gray>| Status:</gray> <white>{status}</white> <gray>| Deaths:</gray> <#fbcfe8>{deaths}</#fbcfe8><gray>/</gray><#fbcfe8>{max_deaths}</#fbcfe8> <gray>| Lives:</gray> <#bfdbfe>{remaining}</#bfdbfe>"),
            config.getString("messages.spectator-chat-format", "<gray>[</gray><gradient:#c4b5fd:#93c5fd>Spirit</gradient><gray>]</gray> <white>{player}</white><gray>:</gray> <gray><italic>{message}</italic></gray>"),
            config.getString("messages.reloaded", "<gradient:#a7f3d0:#93c5fd>LivesLock configuration reloaded.</gradient>"),
            config.getString("messages.player-reset", "<gradient:#a7f3d0:#93c5fd>{player} has been reset to a clean slate.</gradient>"),
            config.getString("messages.player-set", "<gradient:#a7f3d0:#93c5fd>{player} now carries <#fbcfe8>{deaths}</#fbcfe8> recorded deaths.</gradient>"),
            config.getString("messages.player-lives", "<gradient:#a7f3d0:#93c5fd>{player} now has <#bfdbfe>{remaining}</#bfdbfe> remaining lives.</gradient>"),
            config.getString("messages.godmode-enabled", "<gradient:#bae6fd:#c4b5fd>{player} now walks beneath godmode.</gradient>"),
            config.getString("messages.godmode-disabled", "<gray>{player} has returned to mortal rules.</gray>"),
            config.getString("messages.plugin-enabled", "<gradient:#a7f3d0:#bae6fd>LivesLock has been enabled.</gradient>"),
            config.getString("messages.plugin-disabled", "<gradient:#fde68a:#f9a8d4>LivesLock has been disabled.</gradient>"),
            config.getString("messages.gui-saved", "<gradient:#a7f3d0:#93c5fd>Setting updated and saved.</gradient>"),
            config.getString("messages.gui-reloaded", "<gradient:#a7f3d0:#93c5fd>GUI reloaded values from disk.</gradient>")
        );

        return new Settings(gameplay, language, revival, storage, effects, gui, messages);
    }

    public void writeTo(FileConfiguration config) {
        config.set("gameplay.enabled", gameplay.enabled);
        config.set("gameplay.max-deaths", gameplay.maxDeaths);
        config.set("gameplay.warning-threshold", gameplay.warningThreshold);
        config.set("gameplay.spectator-delay-ticks", gameplay.spectatorDelayTicks);
        config.set("gameplay.announce-final-death", gameplay.announceFinalDeath);
        config.set("gameplay.lock-players-in-spectator", gameplay.lockPlayersInSpectator);
        config.set("gameplay.restored-game-mode", gameplay.restoredGameMode);
        config.set("gameplay.bypass-permission", gameplay.bypassPermission);
        config.set("gameplay.admin-permission", gameplay.adminPermission);

        config.set("language.default-language", language.defaultLanguage);
        config.set("language.available-languages", language.availableLanguages);

        config.set("revival.duration-ticks", revival.durationTicks);
        config.set("revival.desolation-radius", revival.desolationRadius);
        config.set("revival.desolation-strength", revival.desolationStrength);
        config.set("revival.desolation-max-blocks", revival.desolationMaxBlocks);
        config.set("revival.altar-guidance-enabled", revival.altarGuidanceEnabled);
        config.set("revival.test-mode-enabled", revival.testModeEnabled);
        config.set("revival.relic-drops-enabled", revival.relicDropsEnabled);
        config.set("revival.allowed-worlds", revival.allowedWorlds);
        config.set("revival.blocked-worlds", revival.blockedWorlds);

        config.set("storage.file-name", storage.fileName);
        config.set("storage.auto-save", storage.autoSave);

        config.set("effects.titles.enabled", effects.titles.enabled);
        config.set("effects.titles.warning-title", effects.titles.warningTitle);
        config.set("effects.titles.warning-subtitle", effects.titles.warningSubtitle);
        config.set("effects.titles.last-life-title", effects.titles.lastLifeTitle);
        config.set("effects.titles.last-life-subtitle", effects.titles.lastLifeSubtitle);
        config.set("effects.titles.locked-title", effects.titles.lockedTitle);
        config.set("effects.titles.locked-subtitle", effects.titles.lockedSubtitle);
        config.set("effects.titles.restored-title", effects.titles.restoredTitle);
        config.set("effects.titles.restored-subtitle", effects.titles.restoredSubtitle);
        config.set("effects.titles.global-eliminated-title", effects.titles.globalEliminatedTitle);
        config.set("effects.titles.global-eliminated-subtitle", effects.titles.globalEliminatedSubtitle);
        config.set("effects.titles.global-revived-title", effects.titles.globalRevivedTitle);
        config.set("effects.titles.global-revived-subtitle", effects.titles.globalRevivedSubtitle);

        config.set("effects.sounds.enabled", effects.sounds.enabled);
        config.set("effects.sounds.warning-sound", effects.sounds.warningSound);
        config.set("effects.sounds.last-life-sound", effects.sounds.lastLifeSound);
        config.set("effects.sounds.locked-sound", effects.sounds.lockedSound);
        config.set("effects.sounds.restored-sound", effects.sounds.restoredSound);
        config.set("effects.sounds.global-death-enabled", effects.sounds.globalDeathEnabled);
        config.set("effects.sounds.global-death-sound", effects.sounds.globalDeathSound);
        config.set("effects.sounds.volume", effects.sounds.volume);
        config.set("effects.sounds.pitch", effects.sounds.pitch);
        config.set("effects.sounds.global-death-volume", effects.sounds.globalDeathVolume);
        config.set("effects.sounds.global-death-pitch", effects.sounds.globalDeathPitch);

        config.set("effects.particles.enabled", effects.particles.enabled);
        config.set("effects.particles.warning-particle", effects.particles.warningParticle);
        config.set("effects.particles.locked-particle", effects.particles.lockedParticle);
        config.set("effects.particles.restored-particle", effects.particles.restoredParticle);
        config.set("effects.particles.count", effects.particles.count);

        config.set("gui.enabled", gui.enabled);
        config.set("gui.animated", gui.animated);
        config.set("gui.refresh-ticks", gui.refreshTicks);
        config.set("gui.title", gui.title);
        config.set("gui.accent-color", gui.accentColor);

        config.set("messages.prefix", messages.prefix);
        config.set("messages.player-only", messages.playerOnly);
        config.set("messages.no-permission", messages.noPermission);
        config.set("messages.usage", messages.usage);
        config.set("messages.life-lost", messages.lifeLost);
        config.set("messages.final-death", messages.finalDeath);
        config.set("messages.death-broadcast", messages.deathBroadcast);
        config.set("messages.locked-reminder", messages.lockedReminder);
        config.set("messages.status-self", messages.statusSelf);
        config.set("messages.status-other", messages.statusOther);
        config.set("messages.spectator-chat-format", messages.spectatorChatFormat);
        config.set("messages.reloaded", messages.reloaded);
        config.set("messages.player-reset", messages.playerReset);
        config.set("messages.player-set", messages.playerSet);
        config.set("messages.player-lives", messages.playerLives);
        config.set("messages.godmode-enabled", messages.godmodeEnabled);
        config.set("messages.godmode-disabled", messages.godmodeDisabled);
        config.set("messages.plugin-enabled", messages.pluginEnabled);
        config.set("messages.plugin-disabled", messages.pluginDisabled);
        config.set("messages.gui-saved", messages.guiSaved);
        config.set("messages.gui-reloaded", messages.guiReloaded);
    }

    public Gameplay gameplay() {
        return gameplay;
    }

    public Language language() {
        return language;
    }

    public Revival revival() {
        return revival;
    }

    public Storage storage() {
        return storage;
    }

    public Effects effects() {
        return effects;
    }

    public Gui gui() {
        return gui;
    }

    public Messages messages() {
        return messages;
    }

    public static final class Gameplay {
        private boolean enabled;
        private int maxDeaths;
        private int warningThreshold;
        private int spectatorDelayTicks;
        private boolean announceFinalDeath;
        private boolean lockPlayersInSpectator;
        private String restoredGameMode;
        private final String bypassPermission;
        private final String adminPermission;

        private Gameplay(boolean enabled, int maxDeaths, int warningThreshold, int spectatorDelayTicks, boolean announceFinalDeath,
                         boolean lockPlayersInSpectator, String restoredGameMode, String bypassPermission,
                         String adminPermission) {
            this.enabled = enabled;
            this.maxDeaths = maxDeaths;
            this.warningThreshold = warningThreshold;
            this.spectatorDelayTicks = spectatorDelayTicks;
            this.announceFinalDeath = announceFinalDeath;
            this.lockPlayersInSpectator = lockPlayersInSpectator;
            this.restoredGameMode = restoredGameMode;
            this.bypassPermission = bypassPermission;
            this.adminPermission = adminPermission;
        }

        public int maxDeaths() {
            return maxDeaths;
        }

        public boolean enabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public void setMaxDeaths(int maxDeaths) {
            this.maxDeaths = Math.max(1, maxDeaths);
        }

        public int warningThreshold() {
            return warningThreshold;
        }

        public void setWarningThreshold(int warningThreshold) {
            this.warningThreshold = Math.max(0, warningThreshold);
        }

        public int spectatorDelayTicks() {
            return spectatorDelayTicks;
        }

        public void setSpectatorDelayTicks(int spectatorDelayTicks) {
            this.spectatorDelayTicks = Math.max(0, spectatorDelayTicks);
        }

        public boolean announceFinalDeath() {
            return announceFinalDeath;
        }

        public void setAnnounceFinalDeath(boolean announceFinalDeath) {
            this.announceFinalDeath = announceFinalDeath;
        }

        public boolean lockPlayersInSpectator() {
            return lockPlayersInSpectator;
        }

        public void setLockPlayersInSpectator(boolean lockPlayersInSpectator) {
            this.lockPlayersInSpectator = lockPlayersInSpectator;
        }

        public String restoredGameMode() {
            return restoredGameMode;
        }

        public void setRestoredGameMode(String restoredGameMode) {
            this.restoredGameMode = restoredGameMode;
        }

        public String bypassPermission() {
            return bypassPermission;
        }

        public String adminPermission() {
            return adminPermission;
        }
    }

    public static final class Language {
        private String defaultLanguage;
        private List<String> availableLanguages;

        private Language(String defaultLanguage, List<String> availableLanguages) {
            this.defaultLanguage = normalizeLanguage(defaultLanguage);
            this.availableLanguages = sanitizeLanguages(availableLanguages);
            if (!this.availableLanguages.contains(this.defaultLanguage)) {
                this.availableLanguages = new ArrayList<>(this.availableLanguages);
                this.availableLanguages.add(0, this.defaultLanguage);
            }
        }

        public String defaultLanguage() {
            return defaultLanguage;
        }

        public void setDefaultLanguage(String defaultLanguage) {
            this.defaultLanguage = normalizeLanguage(defaultLanguage);
            if (!availableLanguages.contains(this.defaultLanguage)) {
                availableLanguages = new ArrayList<>(availableLanguages);
                availableLanguages.add(0, this.defaultLanguage);
            }
        }

        public List<String> availableLanguages() {
            return List.copyOf(availableLanguages);
        }

        public void setAvailableLanguages(List<String> availableLanguages) {
            this.availableLanguages = sanitizeLanguages(availableLanguages);
            if (!this.availableLanguages.contains(defaultLanguage)) {
                this.availableLanguages = new ArrayList<>(this.availableLanguages);
                this.availableLanguages.add(0, defaultLanguage);
            }
        }
    }

    public static final class Revival {
        private int durationTicks;
        private int desolationRadius;
        private int desolationStrength;
        private int desolationMaxBlocks;
        private boolean altarGuidanceEnabled;
        private boolean testModeEnabled;
        private boolean relicDropsEnabled;
        private List<String> allowedWorlds;
        private List<String> blockedWorlds;

        private Revival(int durationTicks, int desolationRadius, int desolationStrength, int desolationMaxBlocks,
                        boolean altarGuidanceEnabled, boolean testModeEnabled, boolean relicDropsEnabled,
                        List<String> allowedWorlds, List<String> blockedWorlds) {
            this.durationTicks = durationTicks;
            this.desolationRadius = desolationRadius;
            this.desolationStrength = desolationStrength;
            this.desolationMaxBlocks = desolationMaxBlocks;
            this.altarGuidanceEnabled = altarGuidanceEnabled;
            this.testModeEnabled = testModeEnabled;
            this.relicDropsEnabled = relicDropsEnabled;
            this.allowedWorlds = new ArrayList<>(allowedWorlds);
            this.blockedWorlds = new ArrayList<>(blockedWorlds);
        }

        public int durationTicks() {
            return durationTicks;
        }

        public void setDurationTicks(int durationTicks) {
            this.durationTicks = Math.max(60, durationTicks);
        }

        public int desolationRadius() {
            return desolationRadius;
        }

        public void setDesolationRadius(int desolationRadius) {
            this.desolationRadius = Math.max(6, desolationRadius);
        }

        public int desolationStrength() {
            return desolationStrength;
        }

        public void setDesolationStrength(int desolationStrength) {
            this.desolationStrength = Math.max(1, Math.min(8, desolationStrength));
        }

        public int desolationMaxBlocks() {
            return desolationMaxBlocks;
        }

        public void setDesolationMaxBlocks(int desolationMaxBlocks) {
            this.desolationMaxBlocks = Math.max(256, desolationMaxBlocks);
        }

        public boolean altarGuidanceEnabled() {
            return altarGuidanceEnabled;
        }

        public void setAltarGuidanceEnabled(boolean altarGuidanceEnabled) {
            this.altarGuidanceEnabled = altarGuidanceEnabled;
        }

        public boolean testModeEnabled() {
            return testModeEnabled;
        }

        public void setTestModeEnabled(boolean testModeEnabled) {
            this.testModeEnabled = testModeEnabled;
        }

        public boolean relicDropsEnabled() {
            return relicDropsEnabled;
        }

        public void setRelicDropsEnabled(boolean relicDropsEnabled) {
            this.relicDropsEnabled = relicDropsEnabled;
        }

        public List<String> allowedWorlds() {
            return List.copyOf(allowedWorlds);
        }

        public void setAllowedWorlds(List<String> allowedWorlds) {
            this.allowedWorlds = new ArrayList<>(allowedWorlds);
        }

        public List<String> blockedWorlds() {
            return List.copyOf(blockedWorlds);
        }

        public void setBlockedWorlds(List<String> blockedWorlds) {
            this.blockedWorlds = new ArrayList<>(blockedWorlds);
        }
    }

    public static final class Storage {
        private final String fileName;
        private boolean autoSave;

        private Storage(String fileName, boolean autoSave) {
            this.fileName = fileName;
            this.autoSave = autoSave;
        }

        public String fileName() {
            return fileName;
        }

        public boolean autoSave() {
            return autoSave;
        }

        public void setAutoSave(boolean autoSave) {
            this.autoSave = autoSave;
        }
    }

    public static final class Effects {
        private final Titles titles;
        private final Sounds sounds;
        private final Particles particles;

        private Effects(Titles titles, Sounds sounds, Particles particles) {
            this.titles = titles;
            this.sounds = sounds;
            this.particles = particles;
        }

        public Titles titles() {
            return titles;
        }

        public Sounds sounds() {
            return sounds;
        }

        public Particles particles() {
            return particles;
        }
    }

    public static final class Titles {
        private boolean enabled;
        private final String warningTitle;
        private final String warningSubtitle;
        private final String lastLifeTitle;
        private final String lastLifeSubtitle;
        private final String lockedTitle;
        private final String lockedSubtitle;
        private final String restoredTitle;
        private final String restoredSubtitle;
        private final String globalEliminatedTitle;
        private final String globalEliminatedSubtitle;
        private final String globalRevivedTitle;
        private final String globalRevivedSubtitle;

        private Titles(boolean enabled, String warningTitle, String warningSubtitle, String lastLifeTitle, String lastLifeSubtitle,
                       String lockedTitle, String lockedSubtitle,
                       String restoredTitle, String restoredSubtitle, String globalEliminatedTitle,
                       String globalEliminatedSubtitle, String globalRevivedTitle, String globalRevivedSubtitle) {
            this.enabled = enabled;
            this.warningTitle = warningTitle;
            this.warningSubtitle = warningSubtitle;
            this.lastLifeTitle = lastLifeTitle;
            this.lastLifeSubtitle = lastLifeSubtitle;
            this.lockedTitle = lockedTitle;
            this.lockedSubtitle = lockedSubtitle;
            this.restoredTitle = restoredTitle;
            this.restoredSubtitle = restoredSubtitle;
            this.globalEliminatedTitle = globalEliminatedTitle;
            this.globalEliminatedSubtitle = globalEliminatedSubtitle;
            this.globalRevivedTitle = globalRevivedTitle;
            this.globalRevivedSubtitle = globalRevivedSubtitle;
        }

        public boolean enabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String warningTitle() {
            return warningTitle;
        }

        public String warningSubtitle() {
            return warningSubtitle;
        }

        public String lastLifeTitle() {
            return lastLifeTitle;
        }

        public String lastLifeSubtitle() {
            return lastLifeSubtitle;
        }

        public String lockedTitle() {
            return lockedTitle;
        }

        public String lockedSubtitle() {
            return lockedSubtitle;
        }

        public String restoredTitle() {
            return restoredTitle;
        }

        public String restoredSubtitle() {
            return restoredSubtitle;
        }

        public String globalEliminatedTitle() {
            return globalEliminatedTitle;
        }

        public String globalEliminatedSubtitle() {
            return globalEliminatedSubtitle;
        }

        public String globalRevivedTitle() {
            return globalRevivedTitle;
        }

        public String globalRevivedSubtitle() {
            return globalRevivedSubtitle;
        }
    }

    public static final class Sounds {
        private boolean enabled;
        private final String warningSound;
        private final String lastLifeSound;
        private final String lockedSound;
        private final String restoredSound;
        private boolean globalDeathEnabled;
        private final String globalDeathSound;
        private final float volume;
        private final float pitch;
        private final float globalDeathVolume;
        private final float globalDeathPitch;

        private Sounds(boolean enabled, String warningSound, String lastLifeSound, String lockedSound, String restoredSound,
                       boolean globalDeathEnabled, String globalDeathSound, float volume, float pitch,
                       float globalDeathVolume, float globalDeathPitch) {
            this.enabled = enabled;
            this.warningSound = warningSound;
            this.lastLifeSound = lastLifeSound;
            this.lockedSound = lockedSound;
            this.restoredSound = restoredSound;
            this.globalDeathEnabled = globalDeathEnabled;
            this.globalDeathSound = globalDeathSound;
            this.volume = volume;
            this.pitch = pitch;
            this.globalDeathVolume = globalDeathVolume;
            this.globalDeathPitch = globalDeathPitch;
        }

        public boolean enabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String warningSound() {
            return warningSound;
        }

        public String lastLifeSound() {
            return lastLifeSound;
        }

        public String lockedSound() {
            return lockedSound;
        }

        public String restoredSound() {
            return restoredSound;
        }

        public boolean globalDeathEnabled() {
            return globalDeathEnabled;
        }

        public void setGlobalDeathEnabled(boolean globalDeathEnabled) {
            this.globalDeathEnabled = globalDeathEnabled;
        }

        public String globalDeathSound() {
            return globalDeathSound;
        }

        public float volume() {
            return volume;
        }

        public float pitch() {
            return pitch;
        }

        public float globalDeathVolume() {
            return globalDeathVolume;
        }

        public float globalDeathPitch() {
            return globalDeathPitch;
        }
    }

    public static final class Particles {
        private boolean enabled;
        private final String warningParticle;
        private final String lockedParticle;
        private final String restoredParticle;
        private final int count;

        private Particles(boolean enabled, String warningParticle, String lockedParticle, String restoredParticle, int count) {
            this.enabled = enabled;
            this.warningParticle = warningParticle;
            this.lockedParticle = lockedParticle;
            this.restoredParticle = restoredParticle;
            this.count = count;
        }

        public boolean enabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String warningParticle() {
            return warningParticle;
        }

        public String lockedParticle() {
            return lockedParticle;
        }

        public String restoredParticle() {
            return restoredParticle;
        }

        public int count() {
            return count;
        }
    }

    public static final class Gui {
        private boolean enabled;
        private boolean animated;
        private int refreshTicks;
        private String title;
        private final String accentColor;

        private Gui(boolean enabled, boolean animated, int refreshTicks, String title, String accentColor) {
            this.enabled = enabled;
            this.animated = animated;
            this.refreshTicks = refreshTicks;
            this.title = title;
            this.accentColor = accentColor;
        }

        public boolean enabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public boolean animated() {
            return animated;
        }

        public void setAnimated(boolean animated) {
            this.animated = animated;
        }

        public int refreshTicks() {
            return refreshTicks;
        }

        public void setRefreshTicks(int refreshTicks) {
            this.refreshTicks = Math.max(2, refreshTicks);
        }

        public String title() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }

        public String accentColor() {
            return accentColor;
        }
    }

    public static final class Messages {
        private final String prefix;
        private final String playerOnly;
        private final String noPermission;
        private final String usage;
        private final String lifeLost;
        private final String finalDeath;
        private final String deathBroadcast;
        private final String lockedReminder;
        private final String statusSelf;
        private final String statusOther;
        private final String spectatorChatFormat;
        private final String reloaded;
        private final String playerReset;
        private final String playerSet;
        private final String playerLives;
        private final String godmodeEnabled;
        private final String godmodeDisabled;
        private final String pluginEnabled;
        private final String pluginDisabled;
        private final String guiSaved;
        private final String guiReloaded;

        private Messages(String prefix, String playerOnly, String noPermission, String usage, String lifeLost,
                         String finalDeath, String deathBroadcast, String lockedReminder, String statusSelf, String statusOther,
                         String spectatorChatFormat,
                         String reloaded, String playerReset, String playerSet, String playerLives,
                         String godmodeEnabled, String godmodeDisabled, String pluginEnabled, String pluginDisabled,
                         String guiSaved, String guiReloaded) {
            this.prefix = prefix;
            this.playerOnly = playerOnly;
            this.noPermission = noPermission;
            this.usage = usage;
            this.lifeLost = lifeLost;
            this.finalDeath = finalDeath;
            this.deathBroadcast = deathBroadcast;
            this.lockedReminder = lockedReminder;
            this.statusSelf = statusSelf;
            this.statusOther = statusOther;
            this.spectatorChatFormat = spectatorChatFormat;
            this.reloaded = reloaded;
            this.playerReset = playerReset;
            this.playerSet = playerSet;
            this.playerLives = playerLives;
            this.godmodeEnabled = godmodeEnabled;
            this.godmodeDisabled = godmodeDisabled;
            this.pluginEnabled = pluginEnabled;
            this.pluginDisabled = pluginDisabled;
            this.guiSaved = guiSaved;
            this.guiReloaded = guiReloaded;
        }

        public String prefix() {
            return prefix;
        }

        public String playerOnly() {
            return playerOnly;
        }

        public String noPermission() {
            return noPermission;
        }

        public String usage() {
            return usage;
        }

        public String lifeLost() {
            return lifeLost;
        }

        public String finalDeath() {
            return finalDeath;
        }

        public String deathBroadcast() {
            return deathBroadcast;
        }

        public String lockedReminder() {
            return lockedReminder;
        }

        public String statusSelf() {
            return statusSelf;
        }

        public String statusOther() {
            return statusOther;
        }

        public String spectatorChatFormat() {
            return spectatorChatFormat;
        }

        public String reloaded() {
            return reloaded;
        }

        public String playerReset() {
            return playerReset;
        }

        public String playerSet() {
            return playerSet;
        }

        public String playerLives() {
            return playerLives;
        }

        public String godmodeEnabled() {
            return godmodeEnabled;
        }

        public String godmodeDisabled() {
            return godmodeDisabled;
        }

        public String pluginEnabled() {
            return pluginEnabled;
        }

        public String pluginDisabled() {
            return pluginDisabled;
        }

        public String guiSaved() {
            return guiSaved;
        }

        public String guiReloaded() {
            return guiReloaded;
        }
    }

    public List<String> summarizeForGui(int playerCount, int lockedCount) {
        List<String> lines = new ArrayList<>();
        lines.add("<gray>Players tracked:</gray> <aqua>" + playerCount + "</aqua>");
        lines.add("<gray>Players locked:</gray> <red>" + lockedCount + "</red>");
        lines.add("<gray>Life limit:</gray> <yellow>" + gameplay.maxDeaths + "</yellow>");
        lines.add("<gray>Low-life warning:</gray> <gold>" + gameplay.warningThreshold + "</gold>");
        lines.add("<gray>Ritual length:</gray> <#ddd6fe>" + revival.durationTicks + "t</#ddd6fe>");
        lines.add("<gray>Desolation:</gray> <#fda4af>R" + revival.desolationRadius + " S" + revival.desolationStrength + "</#fda4af>");
        lines.add("<gray>Spectator delay:</gray> <yellow>" + gameplay.spectatorDelayTicks + "t</yellow>");
        lines.add("<gray>Default language:</gray> <#bfdbfe>" + language.defaultLanguage + "</#bfdbfe>");
        return lines;
    }

    private static String normalizeLanguage(String language) {
        if (language == null || language.isBlank()) {
            return "en_us";
        }
        return language.trim().toLowerCase().replace('-', '_');
    }

    private static List<String> sanitizeLanguages(List<String> languages) {
        List<String> sanitized = new ArrayList<>();
        for (String language : languages) {
            String normalized = normalizeLanguage(language);
            if (!sanitized.contains(normalized)) {
                sanitized.add(normalized);
            }
        }
        if (sanitized.isEmpty()) {
            sanitized.add("en_us");
            sanitized.add("pt_br");
        }
        return sanitized;
    }
}
