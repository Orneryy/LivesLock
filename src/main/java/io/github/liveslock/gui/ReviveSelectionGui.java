package io.github.liveslock.gui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import io.github.liveslock.config.ConfigService;
import io.github.liveslock.data.PlayerDataStore;
import io.github.liveslock.service.DeathLimitService;
import io.github.liveslock.service.LanguageService;
import io.github.liveslock.service.ReviveService;
import io.github.liveslock.util.ItemFactory;
import io.github.liveslock.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class ReviveSelectionGui {

    private static final int SIZE = 54;
    private static final List<Integer> PLAYER_SLOTS = List.of(
        10, 11, 12, 13, 14, 15, 16,
        19, 20, 21, 22, 23, 24, 25,
        28, 29, 30, 31, 32, 33, 34,
        37, 38, 39, 40, 41, 42, 43
    );

    private final ConfigService configService;
    private final LanguageService languageService;
    private final PlayerDataStore playerDataStore;
    private final DeathLimitService deathLimitService;
    private final ReviveService reviveService;
    private final Map<UUID, GuiSession> sessions = new ConcurrentHashMap<>();

    public ReviveSelectionGui(ConfigService configService, LanguageService languageService, PlayerDataStore playerDataStore,
                              DeathLimitService deathLimitService, ReviveService reviveService) {
        this.configService = configService;
        this.languageService = languageService;
        this.playerDataStore = playerDataStore;
        this.deathLimitService = deathLimitService;
        this.reviveService = reviveService;
    }

    public void open(Player viewer, Location altarCenter, EquipmentSlot hand) {
        List<UUID> candidates = candidates();
        boolean adminView = viewer.hasPermission(configService.settings().gameplay().adminPermission());
        if (candidates.isEmpty() && !adminView) {
            Text.sendPlain(viewer, languageService.translate(viewer, "ritual.no-targets",
                "<yellow>No eliminated players are waiting for revival.</yellow>"));
            return;
        }

        GuiHolder holder = new GuiHolder(viewer.getUniqueId());
        Inventory inventory = Bukkit.createInventory(holder, SIZE,
            Text.parse(t(viewer, "gui.revive.title", "<gradient:#c4b5fd:#93c5fd>Revive Chamber</gradient>"), viewer));
        holder.inventory = inventory;

        GuiSession session = new GuiSession(viewer.getUniqueId(), inventory, altarCenter, hand, adminView);
        sessions.put(viewer.getUniqueId(), session);
        render(session, viewer);
        viewer.openInventory(inventory);
    }

    public boolean isManagedInventory(Inventory inventory) {
        return inventory.getHolder() instanceof GuiHolder;
    }

    public void close(UUID playerId) {
        sessions.remove(playerId);
    }

    public void handleClick(Player player, int slot, ClickType clickType) {
        GuiSession session = sessions.get(player.getUniqueId());
        if (session == null || slot < 0 || slot >= SIZE) {
            return;
        }

        List<UUID> candidates = candidates();
        switch (slot) {
            case 45 -> session.previousPage();
            case 47 -> {
                if (session.adminView() && reviveService.startTestRitual(player, session.altarCenter(), player.getUniqueId())) {
                    player.closeInventory();
                    return;
                }
            }
            case 51 -> {
                if (session.adminView()) {
                    reviveService.showNearbyAltarGuidance(player);
                    render(session, player);
                    return;
                }
            }
            case 49 -> {
                player.closeInventory();
                return;
            }
            case 53 -> session.nextPage(maxPage(candidates));
            default -> {
                int index = PLAYER_SLOTS.indexOf(slot);
                if (index < 0) {
                    return;
                }

                int actualIndex = session.page() * PLAYER_SLOTS.size() + index;
                if (actualIndex >= candidates.size()) {
                    return;
                }

                UUID targetId = candidates.get(actualIndex);
                if (reviveService.startReviveRitual(player, session.altarCenter(), targetId, session.hand())) {
                    player.closeInventory();
                    return;
                }
            }
        }

        render(session, player);
        if (clickType.isLeftClick() || clickType.isRightClick()) {
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.8F, 1.05F);
        }
    }

    private void render(GuiSession session, Player viewer) {
        Inventory inventory = session.inventory();
        fillBorders(inventory, viewer);

        inventory.setItem(4, ItemFactory.create(
            Material.NETHER_STAR,
            t(viewer, "gui.revive.star-name", "<gradient:#c4b5fd:#f9a8d4>Revive Star</gradient>"),
            tl(viewer, "gui.revive.star-lore", List.of(
                "<gray>Select one eliminated soul to begin</gray>",
                "<gray>the ritual at the mourning altar.</gray>",
                "",
                "<gray>The altar now spans a raised 7x7 ring.</gray>",
                "<gray>Use the guide book for the full pattern.</gray>"
            )),
            viewer
        ));

        inventory.setItem(45, ItemFactory.create(
            Material.ARROW,
            t(viewer, "gui.common.previous", "<aqua>Previous</aqua>"),
            tl(viewer, "gui.common.previous-lore", List.of("<gray>Move to the previous page.</gray>")),
            viewer
        ));
        inventory.setItem(49, ItemFactory.create(
            Material.BARRIER,
            t(viewer, "gui.common.cancel", "<red>Cancel</red>"),
            tl(viewer, "gui.revive.cancel-lore", List.of("<gray>Close the revive chamber.</gray>")),
            viewer
        ));
        inventory.setItem(53, ItemFactory.create(
            Material.ARROW,
            t(viewer, "gui.common.next", "<aqua>Next</aqua>"),
            tl(viewer, "gui.common.next-lore", List.of("<gray>Move to the next page.</gray>")),
            viewer
        ));
        if (session.adminView()) {
            inventory.setItem(47, ItemFactory.create(
                Material.KNOWLEDGE_BOOK,
                t(viewer, "gui.revive.test-name", "<gradient:#bae6fd:#ddd6fe>Test Ritual</gradient>"),
                tl(viewer, "gui.revive.test-lore", List.of(
                    "<gray>Run a self-targeted ritual test.</gray>",
                    "<gray>Does not consume the Revive Star.</gray>"
                )),
                viewer
            ));
            inventory.setItem(51, ItemFactory.create(
                Material.CRYING_OBSIDIAN,
                t(viewer, "gui.revive.inspect-name", "<gradient:#ddd6fe:#f9a8d4>Inspect Altar</gradient>"),
                tl(viewer, "gui.revive.inspect-lore", List.of("<gray>Highlight the full altar layout.</gray>")),
                viewer
            ));
        } else {
            inventory.setItem(47, null);
            inventory.setItem(51, null);
        }

        List<UUID> candidates = candidates();
        if (candidates.isEmpty() && session.adminView()) {
            inventory.setItem(22, ItemFactory.create(
                Material.SOUL_LANTERN,
                t(viewer, "gui.revive.empty-name", "<gradient:#fda4af:#ddd6fe>No Eliminated Players</gradient>"),
                tl(viewer, "gui.revive.empty-lore", List.of(
                    "<gray>No souls are waiting for revival.</gray>",
                    "<gray>You can still run a test ritual from the admin controls.</gray>"
                )),
                viewer
            ));
        }
        for (int i = 0; i < PLAYER_SLOTS.size(); i++) {
            int slot = PLAYER_SLOTS.get(i);
            int candidateIndex = session.page() * PLAYER_SLOTS.size() + i;
            if (candidateIndex >= candidates.size()) {
                inventory.setItem(slot, null);
                continue;
            }

            UUID targetId = candidates.get(candidateIndex);
            OfflinePlayer target = Bukkit.getOfflinePlayer(targetId);
            String targetName = playerName(targetId);
            inventory.setItem(slot, ItemFactory.createPlayerHead(
                target,
                "<gradient:#fda4af:#f9a8d4>" + targetName + "</gradient>",
                tl(viewer, "gui.revive.target-lore", List.of(
                    "<gray>Status:</gray> <red>{status}</red>",
                    "<gray>Deaths:</gray> <yellow>{deaths}</yellow>",
                    "<gray>Lives left:</gray> <red>{remaining}</red>",
                    "",
                    "<gray>Click to begin the ritual.</gray>"
                )),
                viewer,
                Map.of(
                    "status", deathLimitService.localizedStatus(viewer, targetId),
                    "deaths", String.valueOf(deathLimitService.getDeaths(targetId)),
                    "remaining", String.valueOf(deathLimitService.getRemainingLives(targetId))
                )
            ));
        }
    }

    private void fillBorders(Inventory inventory, Player viewer) {
        for (int slot = 0; slot < SIZE; slot++) {
            if (PLAYER_SLOTS.contains(slot) || slot == 4 || slot == 45 || slot == 49 || slot == 53) {
                continue;
            }

            inventory.setItem(slot, ItemFactory.create(
                Material.LIGHT_BLUE_STAINED_GLASS_PANE,
                t(viewer, "gui.revive.frame-name", "<gradient:#f9a8d4:#93c5fd>Revive Chamber</gradient>"),
                tl(viewer, "gui.revive.frame-lore", List.of("<gray>Ancient pastel ritual interface</gray>")),
                viewer
            ));
        }
    }

    private String t(Player viewer, String key, String fallback) {
        return languageService.translate(viewer, key, fallback);
    }

    private List<String> tl(Player viewer, String key, List<String> fallback) {
        return languageService.translateList(viewer, key, fallback);
    }

    private List<UUID> candidates() {
        List<UUID> targets = new ArrayList<>(deathLimitService.eliminatedPlayers());
        targets.sort(Comparator.comparing(this::playerName, String.CASE_INSENSITIVE_ORDER));
        return targets;
    }

    private int maxPage(List<UUID> candidates) {
        if (candidates.isEmpty()) {
            return 0;
        }
        return (candidates.size() - 1) / PLAYER_SLOTS.size();
    }

    private String playerName(UUID uuid) {
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            playerDataStore.remember(online);
            return online.getName();
        }
        return playerDataStore.getKnownName(uuid);
    }

    private static final class GuiSession {
        private final UUID viewerId;
        private final Inventory inventory;
        private final Location altarCenter;
        private final EquipmentSlot hand;
        private final boolean adminView;
        private int page;

        private GuiSession(UUID viewerId, Inventory inventory, Location altarCenter, EquipmentSlot hand, boolean adminView) {
            this.viewerId = viewerId;
            this.inventory = inventory;
            this.altarCenter = altarCenter;
            this.hand = hand;
            this.adminView = adminView;
            this.page = 0;
        }

        private Inventory inventory() {
            return inventory;
        }

        private Location altarCenter() {
            return altarCenter;
        }

        private EquipmentSlot hand() {
            return hand;
        }

        private boolean adminView() {
            return adminView;
        }

        private int page() {
            return page;
        }

        private void previousPage() {
            this.page = Math.max(0, page - 1);
        }

        private void nextPage(int maxPage) {
            this.page = Math.min(maxPage, page + 1);
        }
    }

    private static final class GuiHolder implements InventoryHolder {
        private final UUID viewerId;
        private Inventory inventory;

        private GuiHolder(UUID viewerId) {
            this.viewerId = viewerId;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
