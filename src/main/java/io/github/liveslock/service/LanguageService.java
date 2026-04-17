package io.github.liveslock.service;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import io.github.liveslock.LifeLockPlugin;
import io.github.liveslock.config.ConfigService;
import io.github.liveslock.data.PlayerDataStore;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

public final class LanguageService {

    private final LifeLockPlugin plugin;
    private final ConfigService configService;
    private final PlayerDataStore playerDataStore;
    private final Map<String, YamlConfiguration> languages = new LinkedHashMap<>();
    private final Map<String, File> languageFiles = new LinkedHashMap<>();

    public LanguageService(LifeLockPlugin plugin, ConfigService configService, PlayerDataStore playerDataStore) {
        this.plugin = plugin;
        this.configService = configService;
        this.playerDataStore = playerDataStore;
    }

    public void reload() {
        languages.clear();
        languageFiles.clear();

        File langFolder = new File(plugin.getDataFolder(), "lang");
        if (!langFolder.exists() && !langFolder.mkdirs()) {
            plugin.getLogger().warning("Could not create language folder.");
        }

        for (String language : availableLanguages()) {
            ensureResource(language);
            File file = new File(langFolder, language + ".yml");
            YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
            languages.put(language, config);
            languageFiles.put(language, file);
        }
    }

    public String defaultLanguage() {
        return normalize(configService.settings().language().defaultLanguage());
    }

    public List<String> availableLanguages() {
        List<String> configured = new ArrayList<>(configService.settings().language().availableLanguages());
        if (configured.isEmpty()) {
            configured.add("en_us");
            configured.add("pt_br");
        }
        List<String> normalized = new ArrayList<>();
        for (String language : configured) {
            String value = normalize(language);
            if (!normalized.contains(value)) {
                normalized.add(value);
            }
        }
        return normalized;
    }

    public String resolveLanguage(CommandSender sender) {
        return sender instanceof Player player ? resolveLanguage(player) : defaultLanguage();
    }

    public String resolveLanguage(Player player) {
        return resolveLanguage((OfflinePlayer) player);
    }

    public String resolveLanguage(OfflinePlayer viewer) {
        if (viewer == null) {
            return defaultLanguage();
        }
        String preferred = normalize(playerDataStore.getLanguage(viewer.getUniqueId()));
        return availableLanguages().contains(preferred) ? preferred : defaultLanguage();
    }

    public String languageLabel(String language) {
        String normalized = normalize(language);
        return switch (normalized) {
            case "pt_br" -> "Português (BR)";
            default -> "English (US)";
        };
    }

    public String translate(CommandSender sender, String key, String fallback) {
        return translate(sender instanceof Player player ? player : null, key, fallback);
    }

    public String translate(Player player, String key, String fallback) {
        return translate((OfflinePlayer) player, key, fallback);
    }

    public String translate(OfflinePlayer viewer, String key, String fallback) {
        return raw(resolveLanguage(viewer), key, fallback);
    }

    public List<String> translateList(OfflinePlayer viewer, String key, List<String> fallback) {
        YamlConfiguration config = languageConfig(resolveLanguage(viewer));
        if (config == null || !config.isList(key)) {
            return fallback;
        }
        List<String> lines = config.getStringList(key);
        return lines.isEmpty() ? fallback : lines;
    }

    public String raw(String language, String key, String fallback) {
        String normalized = normalize(language);
        YamlConfiguration config = languageConfig(normalized);
        if (config != null) {
            String value = config.getString(key);
            if (value != null) {
                return value;
            }
        }

        YamlConfiguration defaults = languageConfig(defaultLanguage());
        if (defaults != null) {
            String value = defaults.getString(key);
            if (value != null) {
                return value;
            }
        }
        return fallback;
    }

    public void updateTranslation(String language, String key, Object value) {
        String normalized = normalize(language);
        YamlConfiguration config = languageConfig(normalized);
        File file = languageFiles.get(normalized);
        if (config == null || file == null) {
            return;
        }

        config.set(key, value);
        try {
            config.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save language file " + file.getName() + ": " + exception.getMessage());
        }
        reload();
    }

    public String setPlayerLanguage(UUID playerId, String language) {
        String normalized = normalize(language);
        if (!availableLanguages().contains(normalized)) {
            return resolveStoredLanguage(playerId);
        }
        playerDataStore.setLanguage(playerId, normalized);
        return normalized;
    }

    public String cyclePlayerLanguage(UUID playerId, int step) {
        List<String> available = availableLanguages();
        String current = resolveStoredLanguage(playerId);
        int currentIndex = available.indexOf(current);
        if (currentIndex < 0) {
            currentIndex = 0;
        }
        int nextIndex = (currentIndex + step + available.size()) % available.size();
        String next = available.get(nextIndex);
        playerDataStore.setLanguage(playerId, next);
        return next;
    }

    private String resolveStoredLanguage(UUID playerId) {
        String preferred = normalize(playerDataStore.getLanguage(playerId));
        return availableLanguages().contains(preferred) ? preferred : defaultLanguage();
    }

    private YamlConfiguration languageConfig(String language) {
        return languages.get(normalize(language));
    }

    private void ensureResource(String language) {
        File file = new File(new File(plugin.getDataFolder(), "lang"), normalize(language) + ".yml");
        if (file.exists()) {
            return;
        }
        try {
            plugin.saveResource("lang/" + normalize(language) + ".yml", false);
        } catch (IllegalArgumentException exception) {
            plugin.getLogger().warning("Missing bundled language resource for " + language + ".");
        }
    }

    private String normalize(String language) {
        if (language == null || language.isBlank()) {
            return "en_us";
        }
        return language.trim().toLowerCase(Locale.ROOT).replace('-', '_');
    }
}
