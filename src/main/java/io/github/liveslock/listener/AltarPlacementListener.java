package io.github.liveslock.listener;

import io.papermc.paper.event.player.AsyncChatEvent;
import io.github.liveslock.service.AltarPlacementService;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;

public final class AltarPlacementListener implements Listener {

    private final AltarPlacementService altarPlacementService;

    public AltarPlacementListener(AltarPlacementService altarPlacementService) {
        this.altarPlacementService = altarPlacementService;
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) {
            return;
        }
        if (!altarPlacementService.isAltarCore(event.getItem())) {
            return;
        }

        event.setCancelled(true);
        altarPlacementService.requestPlacement(
            event.getPlayer(),
            event.getClickedBlock(),
            event.getBlockFace(),
            false,
            true
        );
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        if (!altarPlacementService.hasPendingPlacement(player.getUniqueId())) {
            return;
        }

        event.setCancelled(true);
        String message = PlainTextComponentSerializer.plainText().serialize(event.message());
        altarPlacementService.handleChatResponse(player, message);
    }
}
