package io.github.liveslock.listener;

import io.github.liveslock.config.ConfigService;
import io.github.liveslock.gui.ReviveSelectionGui;
import io.github.liveslock.service.DeathLimitService;
import io.github.liveslock.service.LanguageService;
import io.github.liveslock.service.ReviveService;
import io.github.liveslock.util.Text;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;

public final class ReviveListener implements Listener {

    private final ConfigService configService;
    private final LanguageService languageService;
    private final DeathLimitService deathLimitService;
    private final ReviveService reviveService;
    private final ReviveSelectionGui reviveSelectionGui;

    public ReviveListener(ConfigService configService, LanguageService languageService, DeathLimitService deathLimitService, ReviveService reviveService,
                          ReviveSelectionGui reviveSelectionGui) {
        this.configService = configService;
        this.languageService = languageService;
        this.deathLimitService = deathLimitService;
        this.reviveService = reviveService;
        this.reviveSelectionGui = reviveSelectionGui;
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) {
            return;
        }
        if (!reviveService.isReviveStar(event.getItem())) {
            return;
        }

        if (!deathLimitService.isPluginEnabled()) {
            event.setCancelled(true);
            Text.sendPlain(event.getPlayer(), languageService.translate(event.getPlayer(), "messages.plugin-disabled",
                "<gradient:#fde68a:#f9a8d4>LivesLock has been disabled.</gradient>"));
            return;
        }
        if (!reviveService.canUseWorld(event.getPlayer().getWorld())) {
            event.setCancelled(true);
            Text.sendPlain(event.getPlayer(), languageService.translate(event.getPlayer(), "ritual.world-disabled",
                "<red>Rituals are disabled in this world.</red>"));
            return;
        }

        Location altarCenter = reviveService.resolveAltarCenter(event.getClickedBlock());
        if (altarCenter == null) {
            if (event.getPlayer().hasPermission(configService.settings().gameplay().adminPermission())) {
                event.setCancelled(true);
                reviveSelectionGui.open(event.getPlayer(), event.getClickedBlock().getLocation(), event.getHand());
                if (reviveService.isAltarMaterial(event.getClickedBlock().getType())) {
                    reviveService.showAltarGuidance(event.getPlayer(), event.getClickedBlock());
                }
                return;
            }
            if (reviveService.isAltarMaterial(event.getClickedBlock().getType())) {
                event.setCancelled(true);
                Text.sendPlain(event.getPlayer(), languageService.translate(event.getPlayer(), "ritual.incomplete-altar",
                    "<red>The mourning altar is incomplete.</red>"));
                reviveService.showAltarGuidance(event.getPlayer(), event.getClickedBlock());
            }
            return;
        }

        event.setCancelled(true);
        reviveSelectionGui.open(event.getPlayer(), altarCenter, event.getHand());
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!reviveSelectionGui.isManagedInventory(event.getView().getTopInventory())) {
            return;
        }

        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        reviveSelectionGui.handleClick(player, event.getRawSlot(), event.getClick());
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!reviveSelectionGui.isManagedInventory(event.getView().getTopInventory())) {
            return;
        }

        reviveSelectionGui.close(event.getPlayer().getUniqueId());
    }

}
