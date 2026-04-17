package io.github.liveslock;

import io.github.liveslock.command.LifeLockCommand;
import io.github.liveslock.config.ConfigService;
import io.github.liveslock.data.PlayerDataStore;
import io.github.liveslock.gui.AnimatedConfigGui;
import io.github.liveslock.gui.ReviveSelectionGui;
import io.github.liveslock.listener.AltarPlacementListener;
import io.github.liveslock.listener.ConfigGuiListener;
import io.github.liveslock.listener.PlayerLifeCycleListener;
import io.github.liveslock.listener.ReviveListener;
import io.github.liveslock.listener.ReviveRecipeListener;
import io.github.liveslock.listener.SpectatorChatListener;
import io.github.liveslock.service.AltarPlacementService;
import io.github.liveslock.placeholder.LifeLockPlaceholderExpansion;
import io.github.liveslock.service.DeathLimitService;
import io.github.liveslock.service.GuideBookService;
import io.github.liveslock.service.LanguageService;
import io.github.liveslock.service.MemorialService;
import io.github.liveslock.service.PlayerDisplayService;
import io.github.liveslock.service.ReviveService;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class LifeLockPlugin extends JavaPlugin {

    private ConfigService configService;
    private PlayerDataStore playerDataStore;
    private LanguageService languageService;
    private PlayerDisplayService playerDisplayService;
    private DeathLimitService deathLimitService;
    private ReviveService reviveService;
    private AltarPlacementService altarPlacementService;
    private GuideBookService guideBookService;
    private MemorialService memorialService;
    private AnimatedConfigGui animatedConfigGui;
    private ReviveSelectionGui reviveSelectionGui;
    private LifeLockPlaceholderExpansion placeholderExpansion;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        this.configService = new ConfigService(this);
        this.configService.reload();

        this.playerDataStore = new PlayerDataStore(this, configService);
        this.playerDataStore.load();
        this.languageService = new LanguageService(this, configService, playerDataStore);
        this.languageService.reload();

        this.playerDisplayService = new PlayerDisplayService(configService, playerDataStore);
        this.deathLimitService = new DeathLimitService(this, configService, languageService, playerDataStore, playerDisplayService);
        this.reviveService = new ReviveService(this, configService, languageService, playerDataStore, deathLimitService);
        this.altarPlacementService = new AltarPlacementService(this, languageService, reviveService);
        this.guideBookService = new GuideBookService(languageService);
        this.memorialService = new MemorialService(languageService, playerDataStore, deathLimitService);
        this.animatedConfigGui = new AnimatedConfigGui(this, configService, languageService, deathLimitService, playerDataStore, reviveService, memorialService);
        this.reviveSelectionGui = new ReviveSelectionGui(configService, languageService, playerDataStore, deathLimitService, reviveService);
        this.animatedConfigGui.start();
        this.reviveService.registerRecipe();
        this.altarPlacementService.registerRecipe();

        Bukkit.getPluginManager().registerEvents(new PlayerLifeCycleListener(deathLimitService, reviveService), this);
        Bukkit.getPluginManager().registerEvents(new ConfigGuiListener(animatedConfigGui), this);
        Bukkit.getPluginManager().registerEvents(new ReviveListener(configService, languageService, deathLimitService, reviveService, reviveSelectionGui), this);
        Bukkit.getPluginManager().registerEvents(new ReviveRecipeListener(this, reviveService), this);
        Bukkit.getPluginManager().registerEvents(new SpectatorChatListener(configService, languageService, deathLimitService), this);
        Bukkit.getPluginManager().registerEvents(new AltarPlacementListener(altarPlacementService), this);

        PluginCommand command = getCommand("lifelock");
        if (command != null) {
            LifeLockCommand lifeLockCommand = new LifeLockCommand(
                this,
                configService,
                languageService,
                deathLimitService,
                playerDataStore,
                animatedConfigGui,
                reviveService,
                altarPlacementService,
                guideBookService,
                memorialService
            );
            command.setExecutor(lifeLockCommand);
            command.setTabCompleter(lifeLockCommand);
        } else {
            getLogger().warning("Command lifelock is missing from plugin.yml");
        }

        if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            this.placeholderExpansion = new LifeLockPlaceholderExpansion(this, configService, languageService, deathLimitService);
            this.placeholderExpansion.register();
        }

        deathLimitService.applyOnlineStates();
    }

    @Override
    public void onDisable() {
        if (placeholderExpansion != null) {
            placeholderExpansion.unregister();
        }
        if (animatedConfigGui != null) {
            animatedConfigGui.shutdown();
        }
        if (reviveService != null) {
            reviveService.shutdown();
        }
        if (playerDisplayService != null) {
            playerDisplayService.shutdown();
        }
        if (playerDataStore != null) {
            playerDataStore.save();
        }
    }
}
