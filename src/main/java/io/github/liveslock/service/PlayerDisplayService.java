package io.github.liveslock.service;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import io.github.liveslock.config.ConfigService;
import io.github.liveslock.data.PlayerDataStore;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

public final class PlayerDisplayService {

    private static final String TEAM_PREFIX = "llv_";

    private final ConfigService configService;
    private final PlayerDataStore playerDataStore;

    public PlayerDisplayService(ConfigService configService, PlayerDataStore playerDataStore) {
        this.configService = configService;
        this.playerDataStore = playerDataStore;
    }

    public void updatePlayer(Player target) {
        if (!target.isOnline()) {
            return;
        }

        target.playerListName(buildPlayerListName(target));

        for (Scoreboard scoreboard : activeScoreboards()) {
            applyHeadTag(scoreboard, target);
        }
    }

    public void updateAllPlayers() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            updatePlayer(player);
        }
    }

    public void shutdown() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.playerListName(Component.text(player.getName(), NamedTextColor.WHITE));
        }

        for (Scoreboard scoreboard : activeScoreboards()) {
            for (Team team : new HashSet<>(scoreboard.getTeams())) {
                if (team.getName().startsWith(TEAM_PREFIX)) {
                    team.unregister();
                }
            }
        }
    }

    private void applyHeadTag(Scoreboard scoreboard, Player target) {
        if (!configService.settings().gameplay().enabled()) {
            clearHeadTag(scoreboard, target);
            return;
        }

        String entry = target.getName();
        String teamName = teamName(target.getUniqueId());
        Team existing = scoreboard.getEntryTeam(entry);
        if (existing != null && !existing.getName().equals(teamName)) {
            existing.removeEntry(entry);
            if (existing.getName().startsWith(TEAM_PREFIX) && existing.getEntries().isEmpty()) {
                existing.unregister();
            }
        }

        Team team = scoreboard.getTeam(teamName);
        if (team == null) {
            team = scoreboard.registerNewTeam(teamName);
        }

        if (!team.hasEntry(entry)) {
            team.addEntry(entry);
        }

        NamedTextColor color = displayColor(target.getUniqueId());
        team.color(color);
        if (isFinalLight(target.getUniqueId())) {
            team.prefix(Component.text("✦ ", color, TextDecoration.BOLD));
            team.suffix(Component.space().append(Component.text("1", color, TextDecoration.BOLD)));
            return;
        }

        team.prefix(Component.empty());
        team.suffix(playerDataStore.isGodMode(target.getUniqueId())
            ? Component.empty()
            : Component.space().append(Component.text(remainingLives(target.getUniqueId()), color)));
    }

    private void clearHeadTag(Scoreboard scoreboard, Player target) {
        Team team = scoreboard.getEntryTeam(target.getName());
        if (team == null || !team.getName().startsWith(TEAM_PREFIX)) {
            return;
        }

        team.removeEntry(target.getName());
        if (team.getEntries().isEmpty()) {
            team.unregister();
        }
    }

    private Component buildPlayerListName(Player player) {
        UUID uuid = player.getUniqueId();
        NamedTextColor color = displayColor(uuid);
        Component name = isFinalLight(uuid)
            ? Component.text(player.getName(), color, TextDecoration.BOLD)
            : Component.text(player.getName(), color);

        if (!configService.settings().gameplay().enabled() || playerDataStore.isGodMode(uuid)) {
            return name;
        }

        if (isFinalLight(uuid)) {
            return name.append(Component.space()).append(Component.text("✦1", color, TextDecoration.BOLD));
        }
        return name.append(Component.space()).append(Component.text(remainingLives(uuid), color));
    }

    private int remainingLives(UUID playerId) {
        return Math.max(0, configService.settings().gameplay().maxDeaths() - playerDataStore.getDeaths(playerId));
    }

    private NamedTextColor displayColor(UUID playerId) {
        if (!configService.settings().gameplay().enabled()) {
            return NamedTextColor.WHITE;
        }
        if (playerDataStore.isGodMode(playerId)) {
            return NamedTextColor.AQUA;
        }

        int remaining = remainingLives(playerId);
        if (remaining <= 1) {
            return NamedTextColor.RED;
        }
        if (remaining == 2) {
            return NamedTextColor.YELLOW;
        }
        return NamedTextColor.GREEN;
    }

    private boolean isFinalLight(UUID playerId) {
        return configService.settings().gameplay().enabled()
            && !playerDataStore.isGodMode(playerId)
            && remainingLives(playerId) == 1;
    }

    private Set<Scoreboard> activeScoreboards() {
        Set<Scoreboard> scoreboards = new HashSet<>();
        if (Bukkit.getScoreboardManager() != null) {
            scoreboards.add(Bukkit.getScoreboardManager().getMainScoreboard());
        }
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer.getScoreboard() != null) {
                scoreboards.add(viewer.getScoreboard());
            }
        }
        return scoreboards;
    }

    private String teamName(UUID uuid) {
        String compact = uuid.toString().replace("-", "");
        return TEAM_PREFIX + compact.substring(0, 12);
    }
}
