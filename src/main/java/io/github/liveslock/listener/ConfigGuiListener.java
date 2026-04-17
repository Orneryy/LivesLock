package io.github.liveslock.listener;

import io.papermc.paper.event.player.AsyncChatEvent;
import io.github.liveslock.gui.AnimatedConfigGui;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;

public final class ConfigGuiListener implements Listener {

    private final AnimatedConfigGui animatedConfigGui;

    public ConfigGuiListener(AnimatedConfigGui animatedConfigGui) {
        this.animatedConfigGui = animatedConfigGui;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!animatedConfigGui.isManagedInventory(event.getView().getTopInventory())) {
            return;
        }

        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        animatedConfigGui.handleClick(player, event.getRawSlot(), event.getClick());
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!animatedConfigGui.isManagedInventory(event.getView().getTopInventory())) {
            return;
        }

        animatedConfigGui.close(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        if (!animatedConfigGui.hasPendingTextEdit(player.getUniqueId())) {
            return;
        }

        event.setCancelled(true);
        animatedConfigGui.handleChatInput(player, PlainTextComponentSerializer.plainText().serialize(event.message()));
    }
}
