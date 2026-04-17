package io.github.liveslock.listener;

import io.github.liveslock.service.DeathLimitService;
import io.github.liveslock.service.ReviveService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.entity.Player;

public final class PlayerLifeCycleListener implements Listener {

    private final DeathLimitService deathLimitService;
    private final ReviveService reviveService;

    public PlayerLifeCycleListener(DeathLimitService deathLimitService, ReviveService reviveService) {
        this.deathLimitService = deathLimitService;
        this.reviveService = reviveService;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (!deathLimitService.isPluginEnabled()) {
            return;
        }

        DeathLimitService.DeathResult result = deathLimitService.registerDeath(event.getPlayer());
        deathLimitService.playGlobalDeathSound();
        event.deathMessage(deathLimitService.buildDeathBroadcast(result));
        if (result.locked() && reviveService.relicDropsEnabled()) {
            event.getDrops().add(reviveService.createSoulFragment(result.uuid(), result.playerName()));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }

        if (!deathLimitService.isPluginEnabled() || !deathLimitService.isGodMode(player)) {
            return;
        }

        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRespawn(PlayerRespawnEvent event) {
        deathLimitService.applyRespawnState(event.getPlayer());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        deathLimitService.handleJoin(event.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void onGameModeChange(PlayerGameModeChangeEvent event) {
        if (!deathLimitService.shouldPreventGamemodeChange(event.getPlayer(), event.getNewGameMode())) {
            return;
        }

        event.setCancelled(true);
        deathLimitService.sendLockedReminder(event.getPlayer());
    }
}
