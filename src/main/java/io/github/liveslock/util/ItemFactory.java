package io.github.liveslock.util;

import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

public final class ItemFactory {

    private ItemFactory() {
    }

    public static ItemStack create(Material material, String name, List<String> lore) {
        return create(material, name, lore, null, Map.of());
    }

    public static ItemStack create(Material material, String name, List<String> lore, Map<String, String> placeholders) {
        return create(material, name, lore, null, placeholders);
    }

    public static ItemStack create(Material material, String name, List<String> lore, OfflinePlayer viewer) {
        return create(material, name, lore, viewer, Map.of());
    }

    public static ItemStack create(Material material, String name, List<String> lore, OfflinePlayer viewer, Map<String, String> placeholders) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Text.parse(name, viewer, placeholders));
        meta.lore(Text.parseLines(lore, viewer, placeholders));
        item.setItemMeta(meta);
        return item;
    }

    public static ItemStack createPlayerHead(OfflinePlayer owner, String name, List<String> lore, OfflinePlayer viewer,
                                             Map<String, String> placeholders) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) item.getItemMeta();
        meta.setOwningPlayer(owner);
        meta.displayName(Text.parse(name, viewer, placeholders));
        meta.lore(Text.parseLines(lore, viewer, placeholders));
        item.setItemMeta(meta);
        return item;
    }
}
