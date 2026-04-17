package io.github.liveslock.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import io.github.liveslock.LifeLockPlugin;
import io.github.liveslock.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public final class AltarPlacementService {

    private final LifeLockPlugin plugin;
    private final LanguageService languageService;
    private final ReviveService reviveService;
    private final NamespacedKey altarCoreKey;
    private final NamespacedKey altarCoreRecipeKey;
    private final Map<UUID, PendingPlacement> pendingPlacements = new HashMap<>();

    public AltarPlacementService(LifeLockPlugin plugin, LanguageService languageService, ReviveService reviveService) {
        this.plugin = plugin;
        this.languageService = languageService;
        this.reviveService = reviveService;
        this.altarCoreKey = new NamespacedKey(plugin, "altar_core");
        this.altarCoreRecipeKey = new NamespacedKey(plugin, "altar_core_recipe");
    }

    public void registerRecipe() {
        Bukkit.removeRecipe(altarCoreRecipeKey);
        ShapedRecipe recipe = new ShapedRecipe(altarCoreRecipeKey, createAltarCore(1));
        recipe.shape("CGC", "GDG", "CGC");
        recipe.setIngredient('C', Material.CRYING_OBSIDIAN);
        recipe.setIngredient('G', Material.GOLD_INGOT);
        recipe.setIngredient('D', Material.DIAMOND);
        Bukkit.addRecipe(recipe);
    }

    public ItemStack createAltarCore(int amount) {
        ItemStack item = new ItemStack(Material.LODESTONE, Math.max(1, amount));
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Text.parse("<gradient:#c4b5fd:#f9a8d4>Mourning Core</gradient>"));
        meta.lore(Text.parseLines(List.of(
            "<gray>A bound heart of stone, gold, and grief.</gray>",
            "<gray>Set it on open ground and listen for the hush.</gray>",
            "",
            "<gray>It does not explain itself twice.</gray>"
        )));
        meta.getPersistentDataContainer().set(altarCoreKey, PersistentDataType.BYTE, (byte) 1);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        return item;
    }

    public boolean isAltarCore(ItemStack item) {
        if (item == null || item.getType() != Material.LODESTONE || !item.hasItemMeta()) {
            return false;
        }
        Byte marker = item.getItemMeta().getPersistentDataContainer().get(altarCoreKey, PersistentDataType.BYTE);
        return marker != null && marker == (byte) 1;
    }

    public boolean hasPendingPlacement(UUID playerId) {
        return pendingPlacements.containsKey(playerId);
    }

    public void cancelPendingPlacement(UUID playerId) {
        pendingPlacements.remove(playerId);
    }

    public boolean requestPlacement(Player player, Block clicked, BlockFace face, boolean force, boolean consumeCore) {
        if (clicked == null || face == null) {
            sendPlayer(player, "altar.no-anchor", "<red>Look at the ground where the altar should rise.</red>");
            return false;
        }
        if (!reviveService.canUseWorld(player.getWorld())) {
            sendPlayer(player, "altar.world-disabled", "<red>Altars cannot be raised in this world.</red>");
            return false;
        }

        Block center = clicked.getRelative(face);
        AltarLayout.PlacementCheck check = AltarLayout.validatePlacement(center, force);
        if (!check.valid()) {
            sendPlayer(player, "altar.invalid-space",
                "<red>The altar cannot be raised there:</red> <white>{details}</white>",
                Map.of("details", String.join(", ", check.issues())));
            return false;
        }

        pendingPlacements.put(player.getUniqueId(), new PendingPlacement(center.getLocation(), force, consumeCore));
        sendPlayer(player, "altar.confirm",
            "<gray>The <gradient:#c4b5fd:#f9a8d4>Mourning Core</gradient> is ready. Type <white>confirm</white> or <white>cancel</white> in chat.</gray>");
        previewPlacement(center.getLocation());
        return true;
    }

    public boolean buildFromSight(Player player, boolean force) {
        Block target = player.getTargetBlockExact(12);
        if (target == null) {
            sendPlayer(player, "altar.no-anchor", "<red>Look at the ground where the altar should rise.</red>");
            return false;
        }
        return placeAltar(player, target.getRelative(BlockFace.UP).getLocation(), force, false);
    }

    public void handleChatResponse(Player player, String message) {
        PendingPlacement pending = pendingPlacements.get(player.getUniqueId());
        if (pending == null) {
            return;
        }

        String normalized = message.trim().toLowerCase();
        if (List.of("cancel", "cancelar").contains(normalized)) {
            pendingPlacements.remove(player.getUniqueId());
            sendPlayer(player, "altar.cancelled", "<gray>The altar falls silent. Placement cancelled.</gray>");
            return;
        }
        if (!List.of("confirm", "confirmar").contains(normalized)) {
            sendPlayer(player, "altar.awaiting-confirmation",
                "<gray>Type <white>confirm</white> to raise the altar or <white>cancel</white> to stop.</gray>");
            return;
        }

        pendingPlacements.remove(player.getUniqueId());
        placeAltar(player, pending.center(), pending.force(), pending.consumeCore());
    }

    public boolean placeAltar(Player player, Location center, boolean force, boolean consumeCore) {
        Block centerBlock = center.getBlock();
        AltarLayout.PlacementCheck check = AltarLayout.validatePlacement(centerBlock, force);
        if (!check.valid()) {
            sendPlayer(player, "altar.invalid-space",
                "<red>The altar cannot be raised there:</red> <white>{details}</white>",
                Map.of("details", String.join(", ", check.issues())));
            return false;
        }
        if (consumeCore && !consumeOneCore(player)) {
            sendPlayer(player, "altar.need-core", "<red>You no longer carry a Mourning Core.</red>");
            return false;
        }

        AltarLayout.place(centerBlock);
        Location effectCenter = center.clone().add(0.5D, 1.0D, 0.5D);
        player.getWorld().spawnParticle(Particle.WAX_ON, effectCenter, 120, 3.0D, 1.2D, 3.0D, 0.02D);
        player.getWorld().spawnParticle(Particle.END_ROD, effectCenter, 60, 1.6D, 1.0D, 1.6D, 0.02D);
        player.getWorld().playSound(effectCenter, Sound.BLOCK_RESPAWN_ANCHOR_SET_SPAWN, 1.0F, 1.1F);
        player.getWorld().playSound(effectCenter, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8F, 0.9F);
        sendPlayer(player, force ? "altar.placed-force" : "altar.placed",
            force
                ? "<gray>The mourning altar was forced into place.</gray>"
                : "<gray>The mourning altar rises from the core.</gray>");
        return true;
    }

    private boolean consumeOneCore(Player player) {
        ItemStack main = player.getInventory().getItemInMainHand();
        if (isAltarCore(main)) {
            decrement(main, player);
            return true;
        }
        ItemStack off = player.getInventory().getItemInOffHand();
        if (isAltarCore(off)) {
            decrement(off, player);
            return true;
        }
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
            ItemStack item = player.getInventory().getItem(slot);
            if (!isAltarCore(item)) {
                continue;
            }
            decrement(item, player);
            return true;
        }
        return false;
    }

    private void decrement(ItemStack item, Player player) {
        if (item.getAmount() <= 1) {
            item.setAmount(0);
        } else {
            item.setAmount(item.getAmount() - 1);
        }
        player.updateInventory();
    }

    private void previewPlacement(Location center) {
        for (AltarLayout.BlockSpec spec : AltarLayout.blocks()) {
            Location point = center.clone().add(spec.x() + 0.5D, spec.y() + 0.35D, spec.z() + 0.5D);
            center.getWorld().spawnParticle(Particle.END_ROD, point, 2, 0.02D, 0.02D, 0.02D, 0.0D);
        }
    }

    private void sendPlayer(Player player, String key, String fallback) {
        Text.sendPlain(player, languageService.translate(player, key, fallback));
    }

    private void sendPlayer(Player player, String key, String fallback, Map<String, String> placeholders) {
        Text.sendPlain(player, languageService.translate(player, key, fallback), placeholders);
    }

    private record PendingPlacement(Location center, boolean force, boolean consumeCore) {
    }
}
