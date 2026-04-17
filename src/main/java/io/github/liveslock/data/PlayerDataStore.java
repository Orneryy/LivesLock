package io.github.liveslock.data;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import io.github.liveslock.LifeLockPlugin;
import io.github.liveslock.config.ConfigService;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

public final class PlayerDataStore {

    private final LifeLockPlugin plugin;
    private final ConfigService configService;
    private final Map<UUID, Integer> deathCounts = new HashMap<>();
    private final Map<UUID, Integer> eliminationCounts = new HashMap<>();
    private final Map<UUID, Integer> revivalCounts = new HashMap<>();
    private final Set<UUID> godModePlayers = new HashSet<>();
    private final Map<UUID, String> knownNames = new HashMap<>();
    private final Map<UUID, String> languages = new HashMap<>();

    private File dataFile;
    private YamlConfiguration dataConfiguration;

    public PlayerDataStore(LifeLockPlugin plugin, ConfigService configService) {
        this.plugin = plugin;
        this.configService = configService;
    }

    public void load() {
        if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
            plugin.getLogger().warning("Could not create plugin data folder.");
        }

        this.dataFile = new File(plugin.getDataFolder(), configService.settings().storage().fileName());
        if (!dataFile.exists()) {
            try {
                if (!dataFile.createNewFile()) {
                    plugin.getLogger().warning("Could not create " + dataFile.getName());
                }
            } catch (IOException exception) {
                plugin.getLogger().warning("Could not create data file: " + exception.getMessage());
            }
        }

        this.dataConfiguration = YamlConfiguration.loadConfiguration(dataFile);
        this.deathCounts.clear();
        this.eliminationCounts.clear();
        this.revivalCounts.clear();
        this.godModePlayers.clear();
        this.knownNames.clear();
        this.languages.clear();

        ConfigurationSection playersSection = dataConfiguration.getConfigurationSection("players");
        if (playersSection == null) {
            return;
        }

        for (String uuidText : playersSection.getKeys(false)) {
            UUID uuid = UUID.fromString(uuidText);
            int deaths = dataConfiguration.getInt("players." + uuidText + ".deaths", 0);
            int eliminations = dataConfiguration.getInt("players." + uuidText + ".eliminations", 0);
            int revivals = dataConfiguration.getInt("players." + uuidText + ".revivals", 0);
            boolean godMode = dataConfiguration.getBoolean("players." + uuidText + ".godmode", false);
            String knownName = dataConfiguration.getString("players." + uuidText + ".name", "");
            String language = dataConfiguration.getString("players." + uuidText + ".language", "");

            if (deaths > 0) {
                deathCounts.put(uuid, deaths);
            }
            if (eliminations > 0) {
                eliminationCounts.put(uuid, eliminations);
            }
            if (revivals > 0) {
                revivalCounts.put(uuid, revivals);
            }
            if (godMode) {
                godModePlayers.add(uuid);
            }
            if (!knownName.isBlank()) {
                knownNames.put(uuid, knownName);
            }
            if (!language.isBlank()) {
                languages.put(uuid, language);
            }
        }
    }

    public void save() {
        dataConfiguration.set("players", null);
        for (UUID uuid : allTrackedPlayers()) {
            String base = "players." + uuid;
            dataConfiguration.set(base + ".deaths", getDeaths(uuid));
            dataConfiguration.set(base + ".eliminations", getEliminations(uuid));
            dataConfiguration.set(base + ".revivals", getRevivals(uuid));
            dataConfiguration.set(base + ".godmode", isGodMode(uuid));
            dataConfiguration.set(base + ".name", knownNames.getOrDefault(uuid, ""));
            dataConfiguration.set(base + ".language", languages.getOrDefault(uuid, ""));
        }

        try {
            dataConfiguration.save(dataFile);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save player data: " + exception.getMessage());
        }
    }

    public void remember(Player player) {
        remember(player.getUniqueId(), player.getName());
    }

    public void remember(OfflinePlayer player) {
        if (player.getName() != null && !player.getName().isBlank()) {
            remember(player.getUniqueId(), player.getName());
        }
    }

    public void remember(UUID uuid, String name) {
        if (name == null || name.isBlank()) {
            return;
        }
        knownNames.put(uuid, name);
        saveIfEnabled();
    }

    public int getDeaths(UUID uuid) {
        return deathCounts.getOrDefault(uuid, 0);
    }

    public int incrementDeaths(UUID uuid) {
        int updated = getDeaths(uuid) + 1;
        deathCounts.put(uuid, updated);
        saveIfEnabled();
        return updated;
    }

    public void setDeaths(UUID uuid, int deaths) {
        int sanitized = Math.max(0, deaths);
        if (sanitized == 0) {
            deathCounts.remove(uuid);
        } else {
            deathCounts.put(uuid, sanitized);
        }
        prune(uuid);
        saveIfEnabled();
    }

    public void reset(UUID uuid) {
        deathCounts.remove(uuid);
        godModePlayers.remove(uuid);
        prune(uuid);
        saveIfEnabled();
    }

    public boolean isGodMode(UUID uuid) {
        return godModePlayers.contains(uuid);
    }

    public void setGodMode(UUID uuid, boolean enabled) {
        if (enabled) {
            godModePlayers.add(uuid);
        } else {
            godModePlayers.remove(uuid);
        }
        prune(uuid);
        saveIfEnabled();
    }

    public boolean toggleGodMode(UUID uuid) {
        boolean enabled = !isGodMode(uuid);
        setGodMode(uuid, enabled);
        return enabled;
    }

    public int getEliminations(UUID uuid) {
        return eliminationCounts.getOrDefault(uuid, 0);
    }

    public int incrementEliminations(UUID uuid) {
        int updated = getEliminations(uuid) + 1;
        eliminationCounts.put(uuid, updated);
        saveIfEnabled();
        return updated;
    }

    public int getRevivals(UUID uuid) {
        return revivalCounts.getOrDefault(uuid, 0);
    }

    public int incrementRevivals(UUID uuid) {
        int updated = getRevivals(uuid) + 1;
        revivalCounts.put(uuid, updated);
        saveIfEnabled();
        return updated;
    }

    public String getKnownName(UUID uuid) {
        return knownNames.getOrDefault(uuid, uuid.toString());
    }

    public String getLanguage(UUID uuid) {
        return languages.getOrDefault(uuid, "");
    }

    public void setLanguage(UUID uuid, String language) {
        if (language == null || language.isBlank()) {
            languages.remove(uuid);
        } else {
            languages.put(uuid, language);
        }
        prune(uuid);
        saveIfEnabled();
    }

    public Optional<UUID> findUuidByName(String name) {
        return knownNames.entrySet().stream()
            .filter(entry -> entry.getValue() != null && entry.getValue().equalsIgnoreCase(name))
            .map(Map.Entry::getKey)
            .findFirst();
    }

    public int trackedPlayerCount() {
        return allTrackedPlayers().size();
    }

    public int lockedPlayerCount(int maxDeaths) {
        int count = 0;
        for (UUID uuid : allTrackedPlayers()) {
            if (getDeaths(uuid) >= maxDeaths && !isGodMode(uuid)) {
                count++;
            }
        }
        return count;
    }

    public int godModeCount() {
        return godModePlayers.size();
    }

    public Set<UUID> trackedPlayers() {
        return Set.copyOf(allTrackedPlayers());
    }

    public Set<UUID> eliminatedPlayers(int maxDeaths) {
        Set<UUID> eliminated = new HashSet<>();
        for (UUID uuid : allTrackedPlayers()) {
            if (getDeaths(uuid) >= maxDeaths && !isGodMode(uuid)) {
                eliminated.add(uuid);
            }
        }
        return eliminated;
    }

    private Set<UUID> allTrackedPlayers() {
        Set<UUID> all = new HashSet<>(deathCounts.keySet());
        all.addAll(eliminationCounts.keySet());
        all.addAll(revivalCounts.keySet());
        all.addAll(godModePlayers);
        all.addAll(knownNames.keySet());
        all.addAll(languages.keySet());
        return all;
    }

    private void prune(UUID uuid) {
        if (getDeaths(uuid) == 0 && !isGodMode(uuid) && !knownNames.containsKey(uuid)) {
            deathCounts.remove(uuid);
            godModePlayers.remove(uuid);
        }
    }

    private void saveIfEnabled() {
        if (configService.settings().storage().autoSave()) {
            save();
        }
    }
}
