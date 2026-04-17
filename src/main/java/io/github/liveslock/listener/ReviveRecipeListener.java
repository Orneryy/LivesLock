package io.github.liveslock.listener;

import io.github.liveslock.LifeLockPlugin;
import io.github.liveslock.service.ReviveService;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;

public final class ReviveRecipeListener implements Listener {

    private final LifeLockPlugin plugin;
    private final ReviveService reviveService;

    public ReviveRecipeListener(LifeLockPlugin plugin, ReviveService reviveService) {
        this.plugin = plugin;
        this.reviveService = reviveService;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        reviveService.unlockRecipeIfEligible(event.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (event.getItem().getItemStack().getType() != Material.NETHER_STAR) {
            return;
        }

        scheduleUnlock(player);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if ((event.getCurrentItem() != null && event.getCurrentItem().getType() == Material.NETHER_STAR)
            || (event.getCursor() != null && event.getCursor().getType() == Material.NETHER_STAR)) {
            scheduleUnlock(player);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getOldCursor() != null && event.getOldCursor().getType() == Material.NETHER_STAR) {
            scheduleUnlock(player);
        }
    }

    private void scheduleUnlock(Player player) {
        Bukkit.getScheduler().runTask(plugin, () -> reviveService.unlockRecipeIfEligible(player));
    }
}
