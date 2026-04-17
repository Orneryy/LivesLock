package io.github.liveslock.placeholder;

import java.util.Locale;
import java.util.UUID;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import io.github.liveslock.LifeLockPlugin;
import io.github.liveslock.config.ConfigService;
import io.github.liveslock.service.DeathLimitService;
import io.github.liveslock.service.LanguageService;
import org.bukkit.OfflinePlayer;

public final class LifeLockPlaceholderExpansion extends PlaceholderExpansion {

    private final LifeLockPlugin plugin;
    private final ConfigService configService;
    private final LanguageService languageService;
    private final DeathLimitService deathLimitService;

    public LifeLockPlaceholderExpansion(LifeLockPlugin plugin, ConfigService configService, LanguageService languageService,
                                        DeathLimitService deathLimitService) {
        this.plugin = plugin;
        this.configService = configService;
        this.languageService = languageService;
        this.deathLimitService = deathLimitService;
    }

    @Override
    public String getIdentifier() {
        return "lifelock";
    }

    @Override
    public String getAuthor() {
        return "LivesLock Contributors";
    }

    @Override
    public String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        String key = params == null ? "" : params.toLowerCase(Locale.ROOT);
        switch (key) {
            case "enabled" -> {
                return String.valueOf(deathLimitService.isPluginEnabled());
            }
            case "max_deaths" -> {
                return String.valueOf(configService.settings().gameplay().maxDeaths());
            }
            default -> {
                if (player == null) {
                    return "";
                }
            }
        }

        UUID uuid = player.getUniqueId();
        return switch (key) {
            case "deaths" -> String.valueOf(deathLimitService.getDeaths(uuid));
            case "remaining_lives", "lives" -> String.valueOf(deathLimitService.getRemainingLives(uuid));
            case "status" -> deathLimitService.localizedStatus(player, uuid);
            case "status_key" -> deathLimitService.status(uuid);
            case "status_localized" -> deathLimitService.localizedStatus(player, uuid);
            case "godmode" -> String.valueOf(deathLimitService.isGodMode(uuid));
            case "locked" -> String.valueOf(deathLimitService.isLocked(uuid));
            case "language" -> languageService.resolveLanguage(player);
            default -> "";
        };
    }
}
