package io.github.liveslock.service;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import io.github.liveslock.LifeLockPlugin;
import io.github.liveslock.config.ConfigService;
import io.github.liveslock.config.Settings;
import io.github.liveslock.data.PlayerDataStore;
import io.github.liveslock.util.Text;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

public final class ReviveService {

    private static final double TAU = Math.PI * 2.0D;

    private final LifeLockPlugin plugin;
    private final ConfigService configService;
    private final LanguageService languageService;
    private final PlayerDataStore playerDataStore;
    private final DeathLimitService deathLimitService;
    private final NamespacedKey reviveStarKey;
    private final NamespacedKey reviveRecipeKey;
    private final NamespacedKey soulFragmentKey;
    private final Map<String, BukkitTask> activeRituals = new HashMap<>();
    private final Map<String, StoredScar> storedScars = new HashMap<>();

    public ReviveService(LifeLockPlugin plugin, ConfigService configService, LanguageService languageService,
                         PlayerDataStore playerDataStore,
                         DeathLimitService deathLimitService) {
        this.plugin = plugin;
        this.configService = configService;
        this.languageService = languageService;
        this.playerDataStore = playerDataStore;
        this.deathLimitService = deathLimitService;
        this.reviveStarKey = new NamespacedKey(plugin, "revive_star");
        this.reviveRecipeKey = new NamespacedKey(plugin, "revive_star_recipe");
        this.soulFragmentKey = new NamespacedKey(plugin, "soul_fragment");
    }

    public void registerRecipe() {
        Bukkit.removeRecipe(reviveRecipeKey);

        ShapedRecipe recipe = new ShapedRecipe(reviveRecipeKey, createReviveStar(1));
        recipe.shape("NGN", " S ", " A ");
        recipe.setIngredient('N', Material.NETHERITE_INGOT);
        recipe.setIngredient('G', Material.GHAST_TEAR);
        recipe.setIngredient('S', Material.NETHER_STAR);
        recipe.setIngredient('A', Material.ENCHANTED_GOLDEN_APPLE);
        Bukkit.addRecipe(recipe);
    }

    public ItemStack createReviveStar(int amount) {
        ItemStack item = new ItemStack(Material.NETHER_STAR, Math.max(1, amount));
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Text.parse("<gradient:#fde68a:#f9a8d4>Revive Star</gradient>"));
        meta.lore(Text.parseLines(List.of(
            "<gray>A silent star that remembers the dead by name.</gray>",
            "<gray>Its will stirs only where a life has been severed.</gray>",
            "",
            "<gray>Set it upon the mourning altar,</gray>",
            "<gray>and demand one soul back from the hush.</gray>"
        )));
        meta.getPersistentDataContainer().set(reviveStarKey, PersistentDataType.BYTE, (byte) 1);
        meta.addEnchant(Enchantment.UNBREAKING, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack createSoulFragment(UUID ownerId, String ownerName) {
        ItemStack item = new ItemStack(Material.AMETHYST_SHARD);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Text.parse("<gradient:#ddd6fe:#fda4af>Soul Fragment</gradient>"));
        meta.lore(Text.parseLines(List.of(
            "<gray>An echo split away when a life was lost.</gray>",
            "<gray>It still remembers <white>" + ownerName + "</white>.</gray>",
            "",
            "<gray>Keep it, frame it, or return it to the altar.</gray>"
        )));
        meta.getPersistentDataContainer().set(soulFragmentKey, PersistentDataType.STRING, ownerId.toString());
        meta.addEnchant(Enchantment.UNBREAKING, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        return item;
    }

    public boolean relicDropsEnabled() {
        return configService.settings().revival().relicDropsEnabled();
    }

    public void unlockRecipeIfEligible(Player player) {
        if (player.getInventory().contains(Material.NETHER_STAR)) {
            player.discoverRecipe(reviveRecipeKey);
        }
    }

    public boolean isReviveStar(ItemStack item) {
        if (item == null || item.getType() != Material.NETHER_STAR || !item.hasItemMeta()) {
            return false;
        }

        Byte marker = item.getItemMeta().getPersistentDataContainer().get(reviveStarKey, PersistentDataType.BYTE);
        return marker != null && marker == (byte) 1;
    }

    public Location resolveAltarCenter(Block clicked) {
        Block center = AltarLayout.bestCenter(clicked);
        if (center != null && AltarLayout.isValid(center)) {
            return center.getLocation();
        }
        return null;
    }

    public Location findNearbyAltar(Player player) {
        Block targeted = player.getTargetBlockExact(12);
        if (targeted != null) {
            Location centered = resolveAltarCenter(targeted);
            if (centered != null) {
                return centered;
            }
        }

        Block origin = player.getLocation().getBlock();
        for (int y = -3; y <= 3; y++) {
            for (int x = -8; x <= 8; x++) {
                for (int z = -8; z <= 8; z++) {
                    Location centered = resolveAltarCenter(origin.getRelative(x, y, z));
                    if (centered != null) {
                        return centered;
                    }
                }
            }
        }
        return null;
    }

    public boolean canUseWorld(World world) {
        if (world == null) {
            return false;
        }

        Settings.Revival revival = configService.settings().revival();
        String worldName = world.getName().toLowerCase();
        if (revival.blockedWorlds().stream().map(String::toLowerCase).anyMatch(worldName::equals)) {
            return false;
        }
        List<String> allowedWorlds = revival.allowedWorlds().stream()
            .map(String::toLowerCase)
            .filter(entry -> !entry.isBlank())
            .toList();
        return allowedWorlds.isEmpty() || allowedWorlds.contains(worldName);
    }

    public boolean showNearbyAltarGuidance(Player player) {
        if (!configService.settings().revival().altarGuidanceEnabled()) {
            sendPlayer(player, "ritual.guidance-disabled", "<yellow>Altar guidance is disabled.</yellow>");
            return false;
        }

        Block targeted = player.getTargetBlockExact(12);
        if (targeted != null) {
            return showAltarGuidance(player, targeted);
        }

        Block origin = player.getLocation().getBlock();
        for (int y = -3; y <= 3; y++) {
            for (int x = -8; x <= 8; x++) {
                for (int z = -8; z <= 8; z++) {
                    Block candidate = origin.getRelative(x, y, z);
                    if (!AltarLayout.isAltarMaterial(candidate.getType())) {
                        continue;
                    }
                    return showAltarGuidance(player, candidate);
                }
            }
        }

        sendPlayer(player, "ritual.no-altar-nearby", "<yellow>No altar pieces are nearby to inspect.</yellow>");
        return false;
    }

    public boolean showAltarGuidance(Player player, Block clicked) {
        Block center = AltarLayout.bestCenter(clicked);
        if (center == null) {
            sendPlayer(player, "ritual.no-layout", "<yellow>No altar layout could be inferred from that block.</yellow>");
            return false;
        }

        Map<Material, Integer> missing = new HashMap<>();
        for (AltarLayout.BlockSpec expected : AltarLayout.blocks()) {
            Block block = center.getRelative(expected.x(), expected.y(), expected.z());
            Location marker = block.getLocation().add(0.5D, 0.65D, 0.5D);
            if (block.getType() == expected.material()) {
                player.spawnParticle(Particle.HAPPY_VILLAGER, marker, 6, 0.18D, 0.08D, 0.18D, 0.01D);
            } else {
                player.spawnParticle(Particle.SOUL_FIRE_FLAME, marker, 8, 0.12D, 0.12D, 0.12D, 0.0D);
                missing.merge(expected.material(), 1, Integer::sum);
            }
        }
        player.spawnParticle(Particle.END_ROD, center.getLocation().add(0.5D, 2.2D, 0.5D), 20, 0.12D, 0.12D, 0.12D, 0.0D);

        if (missing.isEmpty()) {
            sendPlayer(player, "ritual.altar-complete",
                "<gradient:#a7f3d0:#93c5fd>The mourning altar stands complete.</gradient>");
            return true;
        }

        StringBuilder builder = new StringBuilder();
        missing.forEach((material, count) -> {
            if (builder.length() > 0) {
                builder.append(", ");
            }
            builder.append(count).append("x ").append(friendly(material));
        });
        sendPlayer(player, "ritual.missing-pieces",
            "<yellow>Missing altar pieces:</yellow> <white>{blocks}</white>", Map.of("blocks", builder.toString()));
        return true;
    }

    public boolean startReviveRitual(Player caster, Location altarCenter, UUID targetId, EquipmentSlot hand) {
        if (!deathLimitService.isPluginEnabled()) {
            sendPlayer(caster, "messages.plugin-disabled", "<gradient:#fde68a:#f9a8d4>LivesLock has been disabled.</gradient>");
            return false;
        }
        if (!canUseWorld(caster.getWorld())) {
            sendPlayer(caster, "ritual.world-disabled", "<red>Rituals are disabled in this world.</red>");
            return false;
        }
        if (!deathLimitService.eliminatedPlayers().contains(targetId)) {
            sendPlayer(caster, "ritual.target-not-eliminated", "<red>That player is not currently eliminated.</red>");
            return false;
        }
        if (altarCenter == null || !AltarLayout.isValid(altarCenter.getBlock())) {
            sendPlayer(caster, "ritual.incomplete-altar", "<red>The mourning altar is incomplete.</red>");
            return false;
        }
        if (activeRituals.containsKey(altarKey(altarCenter))) {
            sendPlayer(caster, "ritual.already-active", "<yellow>A ritual is already active on this altar.</yellow>");
            return false;
        }
        if (!consumeReviveStar(caster, hand)) {
            sendPlayer(caster, "ritual.need-star", "<red>You must hold a Revive Star to begin the ritual.</red>");
            return false;
        }
        return beginRitual(caster, altarCenter, targetId, false);
    }

    public boolean startTestRitual(Player caster, Location altarCenter, UUID targetId) {
        if (!deathLimitService.isPluginEnabled()) {
            sendPlayer(caster, "messages.plugin-disabled", "<gradient:#fde68a:#f9a8d4>LivesLock has been disabled.</gradient>");
            return false;
        }
        if (!configService.settings().revival().testModeEnabled()) {
            sendPlayer(caster, "ritual.test-disabled", "<yellow>Ritual test mode is disabled.</yellow>");
            return false;
        }
        if (!canUseWorld(caster.getWorld())) {
            sendPlayer(caster, "ritual.world-disabled", "<red>Rituals are disabled in this world.</red>");
            return false;
        }
        return beginRitual(caster, altarCenter, targetId, true);
    }

    public boolean startPreviewRitual(Player caster, Location altarCenter) {
        if (!configService.settings().revival().testModeEnabled()) {
            sendPlayer(caster, "ritual.test-disabled", "<yellow>Ritual test mode is disabled.</yellow>");
            return false;
        }
        if (!canUseWorld(caster.getWorld())) {
            sendPlayer(caster, "ritual.world-disabled", "<red>Rituals are disabled in this world.</red>");
            return false;
        }
        return beginRitual(caster, altarCenter, caster.getUniqueId(), true);
    }

    public void shutdown() {
        for (BukkitTask task : activeRituals.values()) {
            task.cancel();
        }
        activeRituals.clear();
    }

    private boolean beginRitual(Player caster, Location altarCenter, UUID targetId, boolean testMode) {
        if (altarCenter == null || !AltarLayout.isValid(altarCenter.getBlock())) {
            sendPlayer(caster, "ritual.incomplete-altar", "<red>The mourning altar is incomplete.</red>");
            return false;
        }

        String altarKey = altarKey(altarCenter);
        if (activeRituals.containsKey(altarKey)) {
            sendPlayer(caster, "ritual.already-active", "<yellow>A ritual is already active on this altar.</yellow>");
            return false;
        }

        OfflinePlayer target = Bukkit.getOfflinePlayer(targetId);
        playerDataStore.remember(target);
        String targetName = targetName(targetId);
        int ritualDurationTicks = ritualDurationTicks();
        BossBar progressBar = BossBar.bossBar(
            ritualProgressName(targetName, testMode, 0.0D),
            0.0F,
            BossBar.Color.PINK,
            BossBar.Overlay.PROGRESS
        );
        Set<UUID> barViewers = new HashSet<>();

        sendPlayer(caster,
            testMode ? "ritual.test-start" : "ritual.start",
            testMode
                ? "<gray>Running a ritual test for <white>{player}</white>...</gray>"
                : "<gray>The ritual begins for <white>{player}</white>. Hold the altar.</gray>",
            Map.of("player", targetName));

        final int[] tick = {0};
        Map<Location, BlockData> scarredBlocks = new HashMap<>();
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            World world = altarCenter.getWorld();
            if (world == null) {
                clearRitualBar(progressBar, barViewers);
                restoreBlocks(scarredBlocks);
                cancelRitual(altarKey);
                return;
            }
            if (!caster.isOnline() || !AltarLayout.isValid(altarCenter.getBlock())) {
                clearRitualBar(progressBar, barViewers);
                restoreBlocks(scarredBlocks);
                cancelRitual(altarKey);
                if (caster.isOnline()) {
                    sendPlayer(caster, "ritual.collapsed", "<red>The ritual collapsed before completion.</red>");
                }
                return;
            }

            tick[0] += 2;
            double progress = Math.min(1.0D, tick[0] / (double) ritualDurationTicks);
            updateRitualBar(progressBar, barViewers, altarCenter, caster, targetId, targetName, testMode, progress);
            animateStep(world, altarCenter, tick[0], ritualDurationTicks, scarredBlocks);

            if (tick[0] < ritualDurationTicks) {
                return;
            }

            clearRitualBar(progressBar, barViewers);
            cancelRitual(altarKey);
            finishRitual(caster, altarCenter, targetId, testMode, scarredBlocks);
        }, 0L, 2L);

        activeRituals.put(altarKey, task);
        return true;
    }

    private void finishRitual(Player caster, Location altarCenter, UUID targetId, boolean testMode, Map<Location, BlockData> scarredBlocks) {
        World world = altarCenter.getWorld();
        if (world == null) {
            return;
        }

        Location effectCenter = altarCenter.clone().add(0.5D, 1.1D, 0.5D);
        Location arrivalLocation = ritualArrivalLocation(altarCenter);
        world.strikeLightningEffect(effectCenter);
        world.spawnParticle(Particle.TOTEM_OF_UNDYING, effectCenter, 140, 0.8D, 1.2D, 0.8D, 0.2D);
        world.spawnParticle(Particle.GLOW, effectCenter, 120, 0.7D, 1.2D, 0.7D, 0.08D);
        world.spawnParticle(Particle.FIREWORK, effectCenter, 70, 0.5D, 0.7D, 0.5D, 0.04D);
        world.playSound(effectCenter, Sound.ITEM_TOTEM_USE, 1.2F, 1.0F);
        world.playSound(effectCenter, Sound.BLOCK_RESPAWN_ANCHOR_SET_SPAWN, 1.0F, 1.25F);

        String targetName = targetName(targetId);
        storeScar(altarCenter, scarredBlocks);
        if (!testMode) {
            deathLimitService.revivePlayer(targetId);
            deathLimitService.broadcastRevivedTitle(targetName);
            broadcastToAll("messages.revive-broadcast",
                "<gray><white>{player}</white> has returned with <green>1</green> life.</gray>",
                Map.of("player", targetName));
        } else {
            sendPlayer(caster, "ritual.test-complete",
                "<gray>Revive test completed for <white>{player}</white>. The scar will remain until restored.</gray>",
                Map.of("player", targetName));
        }

        Player onlineTarget = Bukkit.getPlayer(targetId);
        if (onlineTarget != null) {
            deathLimitService.syncPlayerState(onlineTarget);
            onlineTarget.teleport(arrivalLocation);
            if (onlineTarget.getAttribute(Attribute.MAX_HEALTH) != null) {
                onlineTarget.setHealth(onlineTarget.getAttribute(Attribute.MAX_HEALTH).getValue());
            }
            onlineTarget.setFoodLevel(20);
            onlineTarget.setFireTicks(0);
            onlineTarget.setFallDistance(0.0F);
            onlineTarget.playSound(arrivalLocation, Sound.ITEM_TOTEM_USE, 1.0F, 1.1F);
            if (!testMode) {
                sendPlayer(onlineTarget, "ritual.restored-player",
                    "<gray>You were restored by a <gradient:#fde68a:#f59e0b>Revive Star</gradient>.</gray>");
            }
        }
    }

    private void animateStep(World world, Location altarCenter, int tick, int ritualDurationTicks, Map<Location, BlockData> scarredBlocks) {
        double progress = Math.min(1.0D, tick / (double) ritualDurationTicks);
        Location center = altarCenter.clone().add(0.5D, 0.15D, 0.5D);

        for (int ring = 0; ring < 3; ring++) {
            double angle = progress * Math.PI * 8 + ring * (Math.PI * 2 / 3);
            double radius = 1.55D - (progress * 0.75D) + (ring * 0.04D);
            double x = Math.cos(angle) * radius;
            double z = Math.sin(angle) * radius;
            double y = 0.35D + progress + (ring * 0.15D);

            world.spawnParticle(Particle.END_ROD, center.clone().add(x, y, z), 2, 0.02D, 0.02D, 0.02D, 0.0D);
            world.spawnParticle(Particle.GLOW, center.clone().add(-x, y - 0.2D, -z), 3, 0.03D, 0.03D, 0.03D, 0.0D);
        }

        for (int beam = 0; beam < 8; beam++) {
            world.spawnParticle(Particle.GLOW, center.clone().add(0.0D, 0.3D + (beam * 0.28D), 0.0D), 2, 0.04D, 0.04D, 0.04D, 0.0D);
        }
        for (int marker = 0; marker < 4; marker++) {
            double markerAngle = (Math.PI / 2) * marker + (progress * Math.PI);
            Location markerLocation = center.clone().add(Math.cos(markerAngle) * 3.25D, 0.12D, Math.sin(markerAngle) * 3.25D);
            world.spawnParticle(Particle.WAX_ON, markerLocation, 5, 0.06D, 0.02D, 0.06D, 0.0D);
        }

        world.spawnParticle(Particle.ENCHANT, center.clone().add(0.0D, 0.7D + (progress * 0.8D), 0.0D),
            10, 0.22D, 0.5D, 0.22D, 0.01D);
        world.spawnParticle(Particle.WAX_ON, center.clone().add(0.0D, 0.35D, 0.0D),
            6, 0.45D, 0.1D, 0.45D, 0.0D);
        if (progress > 0.75D) {
            world.spawnParticle(Particle.REVERSE_PORTAL, center.clone().add(0.0D, 1.2D, 0.0D), 10, 0.25D, 0.35D, 0.25D, 0.0D);
        }
        animateDesolation(world, center, progress, tick);
        desolateTerrain(world, altarCenter, progress, tick, scarredBlocks);

        if (tick % 14 == 0) {
            world.playSound(center, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.9F, 0.8F + (float) progress * 0.6F);
            world.playSound(center, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 0.7F, 1.1F + (float) progress * 0.4F);
        }
    }

    private void animateDesolation(World world, Location center, double progress, int tick) {
        double outerRadius = Math.max(4.0D, configService.settings().revival().desolationRadius() * 0.9D);
        for (int index = 0; index < 10; index++) {
            double angle = (Math.PI * 2 / 10) * index + (progress * Math.PI * 3.2D);
            double radius = outerRadius - (progress * 2.0D);
            Location outer = center.clone().add(Math.cos(angle) * radius, 0.1D, Math.sin(angle) * radius);
            Location inner = center.clone().add(Math.cos(angle) * (radius * 0.45D), 0.45D + (progress * 0.35D), Math.sin(angle) * (radius * 0.45D));

            world.spawnParticle(Particle.WHITE_ASH, outer, 6, 0.18D, 0.05D, 0.18D, 0.01D);
            world.spawnParticle(Particle.ASH, inner, 5, 0.15D, 0.08D, 0.15D, 0.01D);
            world.spawnParticle(Particle.SCULK_SOUL, inner, 2, 0.12D, 0.12D, 0.12D, 0.0D);
            world.spawnParticle(Particle.SQUID_INK, center.clone().add(0.0D, 0.25D + progress, 0.0D), 1, 0.1D, 0.1D, 0.1D, 0.0D);
        }

        world.spawnParticle(Particle.SMOKE, center.clone().add(0.0D, 0.25D, 0.0D),
            20, Math.max(1.2D, outerRadius * 0.45D) - progress, 0.2D, Math.max(1.2D, outerRadius * 0.45D) - progress, 0.01D);

        if (tick % 12 == 0) {
            world.playSound(center, Sound.ENTITY_WARDEN_HEARTBEAT, 0.55F, 0.75F + (float) progress * 0.2F);
            world.playSound(center, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 0.7F, 0.55F + (float) progress * 0.15F);
        }
    }

    private void desolateTerrain(World world, Location altarCenter, double progress, int tick, Map<Location, BlockData> scarredBlocks) {
        if (tick % 2 != 0) {
            return;
        }

        Settings.Revival revival = configService.settings().revival();
        int centerX = altarCenter.getBlockX();
        int centerZ = altarCenter.getBlockZ();
        double ringRadius = Math.max(1.5D, revival.desolationRadius() * progress);
        int spokes = 18 + revival.desolationStrength() * 3;
        double spin = progress * TAU * 2.4D + tick * 0.015D;

        desolatePatch(world, altarCenter, centerX, centerZ, Math.max(1, (int) Math.round(progress * 2.4D)), progress, tick, scarredBlocks);

        for (int index = 0; index < spokes; index++) {
            double noise = organicNoise(centerX + (index * 7), centerZ - (index * 11), tick);
            double angle = spin + (index * TAU / spokes) + ((noise - 0.5D) * 0.42D);
            double radius = Math.max(1.0D, ringRadius * (0.74D + (noise * 0.3D)));
            int patchRadius = Math.max(1, (int) Math.round(1.0D + (progress * 1.8D) + (noise > 0.82D ? 1.0D : 0.0D)));
            int patchX = centerX + (int) Math.round(Math.cos(angle) * radius);
            int patchZ = centerZ + (int) Math.round(Math.sin(angle) * radius);

            desolatePatch(world, altarCenter, patchX, patchZ, patchRadius, progress, tick, scarredBlocks);

            if (progress > 0.32D && index % 2 == 0) {
                double branchRadius = radius * (0.48D + (noise * 0.18D));
                double branchAngle = angle + ((noise > 0.5D ? 1.0D : -1.0D) * (0.45D + progress * 0.22D));
                int branchX = centerX + (int) Math.round(Math.cos(branchAngle) * branchRadius);
                int branchZ = centerZ + (int) Math.round(Math.sin(branchAngle) * branchRadius);
                desolatePatch(world, altarCenter, branchX, branchZ, Math.max(1, patchRadius - 1), progress, tick, scarredBlocks);
            }
        }
    }

    private void desolatePatch(World world, Location altarCenter, int patchCenterX, int patchCenterZ, int patchRadius,
                               double progress, int tick, Map<Location, BlockData> scarredBlocks) {
        int maxRadius = configService.settings().revival().desolationRadius();
        int maxRadiusSquared = (maxRadius + 1) * (maxRadius + 1);
        int altarX = altarCenter.getBlockX();
        int altarZ = altarCenter.getBlockZ();

        for (int xOffset = -patchRadius; xOffset <= patchRadius; xOffset++) {
            for (int zOffset = -patchRadius; zOffset <= patchRadius; zOffset++) {
                int targetX = patchCenterX + xOffset;
                int targetZ = patchCenterZ + zOffset;
                int distanceFromAltar = (targetX - altarX) * (targetX - altarX) + (targetZ - altarZ) * (targetZ - altarZ);
                if (distanceFromAltar > maxRadiusSquared) {
                    continue;
                }

                double edgeNoise = organicNoise(targetX, targetZ, tick + patchRadius);
                double cutoff = patchRadius + (edgeNoise * 0.65D) - 0.35D;
                if ((xOffset * xOffset) + (zOffset * zOffset) > cutoff * cutoff) {
                    continue;
                }

                desolateColumn(world, altarCenter, targetX, targetZ, progress, tick, scarredBlocks);
            }
        }
    }

    private void desolateColumn(World world, Location altarCenter, int x, int z, double progress, int tick,
                                Map<Location, BlockData> scarredBlocks) {
        Block highest = world.getHighestBlockAt(x, z);
        int strength = configService.settings().revival().desolationStrength();
        int upwardReach = progress > 0.65D ? 8 + (strength * 2) : 5 + strength;
        int downwardReach = progress > 0.65D ? 9 + (strength * 2) : 6 + strength;

        for (int height = 0; height <= upwardReach; height++) {
            applyDesolation(highest.getRelative(0, height, 0), scarredBlocks, tick);
        }
        for (int depth = 1; depth <= downwardReach; depth++) {
            applyDesolation(highest.getRelative(0, -depth, 0), scarredBlocks, tick);
        }

        if (highest.getLocation().distanceSquared(altarCenter) <= 400.0D) {
            for (int xOffset = -1; xOffset <= 1; xOffset++) {
                for (int zOffset = -1; zOffset <= 1; zOffset++) {
                    if (xOffset == 0 && zOffset == 0) {
                        continue;
                    }
                    Block sideHighest = world.getHighestBlockAt(x + xOffset, z + zOffset);
                    applyDesolation(sideHighest, scarredBlocks, tick);
                    if (progress > 0.45D) {
                        applyDesolation(sideHighest.getRelative(0, -1, 0), scarredBlocks, tick);
                        applyDesolation(sideHighest.getRelative(0, 1, 0), scarredBlocks, tick);
                    }
                }
            }
        }
    }

    private double organicNoise(int x, int z, int salt) {
        double value = Math.sin((x * 12.9898D) + (z * 78.233D) + (salt * 37.719D)) * 43758.5453D;
        return value - Math.floor(value);
    }

    private void applyDesolation(Block block, Map<Location, BlockData> scarredBlocks, int tick) {
        Material type = block.getType();
        if (AltarLayout.isAltarMaterial(type)) {
            return;
        }
        if (!scarredBlocks.containsKey(block.getLocation())
            && scarredBlocks.size() >= configService.settings().revival().desolationMaxBlocks()) {
            return;
        }

        Material replacement = desolate(type);
        if (replacement == null || replacement == type) {
            return;
        }

        rememberBlock(block, scarredBlocks);
        block.setType(replacement, false);

        if ((type == Material.GRASS_BLOCK || type == Material.MOSS_BLOCK || type == Material.DIRT || type == Material.FARMLAND)
            && replacement == Material.COARSE_DIRT
            && tick % 16 == 0) {
            Block above = block.getRelative(0, 1, 0);
            if (above.getType().isAir()) {
                rememberBlock(above, scarredBlocks);
                above.setType(Material.DEAD_BUSH, false);
            }
        }
    }

    private Material desolate(Material material) {
        String name = material.name();
        if (material.isAir()) {
            return null;
        }
        if (name.startsWith("STRIPPED_")
            && (name.endsWith("_LOG") || name.endsWith("_WOOD") || name.endsWith("_STEM") || name.endsWith("_HYPHAE"))) {
            return Material.AIR;
        }
        Material stripped = strippedVariant(material);
        if (stripped != null) {
            return stripped;
        }
        if (material == Material.GRASS_BLOCK
            || material == Material.DIRT
            || material == Material.MOSS_BLOCK
            || material == Material.ROOTED_DIRT
            || material == Material.PODZOL
            || material == Material.FARMLAND
            || material == Material.DIRT_PATH
            || material == Material.MUD
            || material == Material.MUDDY_MANGROVE_ROOTS) {
            return Material.COARSE_DIRT;
        }
        if (material == Material.MOSSY_COBBLESTONE) {
            return Material.COBBLESTONE;
        }
        if (material == Material.MOSSY_STONE_BRICKS) {
            return Material.CRACKED_STONE_BRICKS;
        }
        if (material == Material.MOSSY_COBBLESTONE_WALL) {
            return Material.COBBLESTONE_WALL;
        }
        if (material == Material.MYCELIUM) {
            return Material.DIRT;
        }
        if (material == Material.SHORT_GRASS
            || material == Material.TALL_GRASS
            || material == Material.FERN
            || material == Material.LARGE_FERN
            || material == Material.VINE
            || material == Material.MOSS_CARPET
            || material == Material.HANGING_ROOTS
            || material == Material.GLOW_BERRIES
            || material == Material.SWEET_BERRY_BUSH
            || material == Material.SEAGRASS
            || material == Material.TALL_SEAGRASS
            || material == Material.KELP
            || material == Material.KELP_PLANT
            || material == Material.PINK_PETALS
            || material == Material.LILY_PAD
            || material == Material.BIG_DRIPLEAF
            || material == Material.BIG_DRIPLEAF_STEM
            || material == Material.SMALL_DRIPLEAF
            || material == Material.BROWN_MUSHROOM
            || material == Material.RED_MUSHROOM
            || material == Material.SEA_PICKLE
            || material == Material.DEAD_BUSH) {
            return Material.AIR;
        }
        if (material == Material.WHEAT
            || material == Material.CARROTS
            || material == Material.POTATOES
            || material == Material.BEETROOTS
            || material == Material.NETHER_WART
            || material == Material.COCOA
            || material == Material.SUGAR_CANE
            || material == Material.BAMBOO
            || material == Material.PITCHER_CROP
            || material == Material.TORCHFLOWER_CROP
            || material == Material.CACTUS) {
            return Material.AIR;
        }
        if (name.contains("LEAVES")
            || material == Material.AZALEA
            || material == Material.FLOWERING_AZALEA
            || material == Material.MANGROVE_ROOTS
            || material == Material.SPORE_BLOSSOM
            || name.endsWith("SAPLING")
            || name.endsWith("TULIP")
            || name.endsWith("ORCHID")
            || name.endsWith("DAISY")
            || name.endsWith("ROSE")
            || name.endsWith("LILAC")
            || name.endsWith("PEONY")
            || name.endsWith("FLOWER")
            || name.endsWith("BLOSSOM")
            || name.endsWith("BUSH")
            || name.endsWith("MUSHROOM")
            || name.endsWith("ROOTS")
            || name.endsWith("CORAL")
            || name.endsWith("CORAL_BLOCK")
            || name.endsWith("CORAL_FAN")) {
            return Material.AIR;
        }
        return null;
    }

    private Material strippedVariant(Material material) {
        String name = material.name();
        if (!name.endsWith("_LOG") && !name.endsWith("_WOOD") && !name.endsWith("_STEM") && !name.endsWith("_HYPHAE")) {
            return null;
        }
        return Material.matchMaterial("STRIPPED_" + name);
    }

    private void rememberBlock(Block block, Map<Location, BlockData> scarredBlocks) {
        scarredBlocks.putIfAbsent(block.getLocation(), block.getBlockData().clone());
    }

    private void restoreBlocks(Map<Location, BlockData> scarredBlocks) {
        for (Map.Entry<Location, BlockData> entry : scarredBlocks.entrySet()) {
            entry.getKey().getBlock().setBlockData(entry.getValue(), false);
        }
        scarredBlocks.clear();
    }

    private void storeScar(Location altarCenter, Map<Location, BlockData> scarredBlocks) {
        if (scarredBlocks.isEmpty()) {
            return;
        }

        storedScars.compute(altarKey(altarCenter), (key, existing) -> {
            Map<Location, BlockData> stored = existing == null ? new HashMap<>() : existing.blocks();
            scarredBlocks.forEach(stored::putIfAbsent);
            return new StoredScar(altarCenter.clone(), stored);
        });
    }

    private Location ritualArrivalLocation(Location altarCenter) {
        Location arrival = altarCenter.clone().add(0.5D, 4.2D, 0.5D);
        World world = arrival.getWorld();
        if (world == null) {
            return arrival;
        }

        while ((!arrival.getBlock().isPassable() || !arrival.clone().add(0.0D, 1.0D, 0.0D).getBlock().isPassable())
            && arrival.getY() < world.getMaxHeight() - 3) {
            arrival.add(0.0D, 1.0D, 0.0D);
        }
        return arrival;
    }

    private int ritualDurationTicks() {
        return configService.settings().revival().durationTicks();
    }

    private void updateRitualBar(BossBar progressBar, Set<UUID> viewers, Location altarCenter, Player caster, UUID targetId,
                                 String targetName, boolean testMode, double progress) {
        progressBar.progress((float) Math.max(0.0D, Math.min(1.0D, progress)));
        progressBar.name(ritualProgressName(targetName, testMode, progress));
        progressBar.color(progress < 0.33D ? BossBar.Color.PINK : progress < 0.66D ? BossBar.Color.YELLOW : BossBar.Color.BLUE);

        Set<UUID> activeViewers = new HashSet<>();
        if (caster.isOnline()) {
            activeViewers.add(caster.getUniqueId());
        }

        Player target = Bukkit.getPlayer(targetId);
        if (target != null && target.isOnline()) {
            activeViewers.add(target.getUniqueId());
        }

        for (Player nearby : Bukkit.getOnlinePlayers()) {
            if (!nearby.getWorld().equals(altarCenter.getWorld())) {
                continue;
            }
            if (nearby.getLocation().distanceSquared(altarCenter) <= 324.0D) {
                activeViewers.add(nearby.getUniqueId());
            }
        }

        for (UUID viewerId : Set.copyOf(viewers)) {
            if (activeViewers.contains(viewerId)) {
                continue;
            }
            Player online = Bukkit.getPlayer(viewerId);
            if (online != null) {
                online.hideBossBar(progressBar);
            }
            viewers.remove(viewerId);
        }

        for (UUID viewerId : activeViewers) {
            if (viewers.contains(viewerId)) {
                continue;
            }
            Player online = Bukkit.getPlayer(viewerId);
            if (online != null) {
                online.showBossBar(progressBar);
                viewers.add(viewerId);
            }
        }
    }

    private void clearRitualBar(BossBar progressBar, Set<UUID> viewers) {
        for (UUID viewerId : viewers) {
            Player online = Bukkit.getPlayer(viewerId);
            if (online != null) {
                online.hideBossBar(progressBar);
            }
        }
        viewers.clear();
    }

    private net.kyori.adventure.text.Component ritualProgressName(String targetName, boolean testMode, double progress) {
        int percent = (int) Math.round(progress * 100.0D);
        return Text.parse(
            "<gradient:#fde68a:#f9a8d4>{label}</gradient> <gray>[</gray><white>{bar}</white><gray>]</gray> <white>{percent}%</white>",
            Map.of(
                "label", (testMode ? "Simulation" : targetName) + " • " + phaseLabel(progress),
                "bar", asciiBar(progress),
                "percent", String.valueOf(percent)
            )
        );
    }

    private String asciiBar(double progress) {
        int width = 18;
        int filled = Math.max(0, Math.min(width, (int) Math.round(progress * width)));
        return "◆".repeat(filled) + "◇".repeat(width - filled);
    }

    private String phaseLabel(double progress) {
        if (progress < 0.33D) {
            return "Anchoring";
        }
        if (progress < 0.66D) {
            return "Calling";
        }
        return "Restoring";
    }

    public boolean restoreNearestScar(Player player) {
        StoredScar closest = storedScars.values().stream()
            .filter(record -> record.altarCenter().getWorld().equals(player.getWorld()))
            .min(java.util.Comparator.comparingDouble(record -> record.altarCenter().distanceSquared(player.getLocation())))
            .orElse(null);
        if (closest == null || closest.altarCenter().distanceSquared(player.getLocation()) > 400.0D) {
            return false;
        }
        restoreStoredScar(closest);
        return true;
    }

    public int restoreAllScars() {
        int restored = storedScars.size();
        for (StoredScar scar : List.copyOf(storedScars.values())) {
            restoreStoredScar(scar);
        }
        return restored;
    }

    public int storedScarCount() {
        return storedScars.size();
    }

    public boolean isAltarMaterial(Material material) {
        return AltarLayout.isAltarMaterial(material);
    }

    private void restoreStoredScar(StoredScar scar) {
        restoreBlocks(scar.blocks());
        storedScars.remove(altarKey(scar.altarCenter()));
    }

    private String friendly(Material material) {
        return material.name().toLowerCase().replace('_', ' ');
    }

    private boolean consumeReviveStar(Player player, EquipmentSlot hand) {
        if (hand == null) {
            return false;
        }

        ItemStack held = hand == EquipmentSlot.OFF_HAND
            ? player.getInventory().getItemInOffHand()
            : player.getInventory().getItemInMainHand();
        if (!isReviveStar(held)) {
            return false;
        }

        if (held.getAmount() <= 1) {
            if (hand == EquipmentSlot.OFF_HAND) {
                player.getInventory().setItemInOffHand(null);
            } else {
                player.getInventory().setItemInMainHand(null);
            }
        } else {
            held.setAmount(held.getAmount() - 1);
        }
        player.updateInventory();
        return true;
    }

    private void cancelRitual(String altarKey) {
        BukkitTask task = activeRituals.remove(altarKey);
        if (task != null) {
            task.cancel();
        }
    }

    private String altarKey(Location altarCenter) {
        return altarCenter.getWorld().getUID() + ":" + altarCenter.getBlockX() + ":" + altarCenter.getBlockY() + ":" + altarCenter.getBlockZ();
    }

    private String targetName(UUID uuid) {
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            playerDataStore.remember(online);
            return online.getName();
        }

        OfflinePlayer offline = Bukkit.getOfflinePlayer(uuid);
        if (offline.getName() != null && !offline.getName().isBlank()) {
            playerDataStore.remember(offline);
            return offline.getName();
        }
        return playerDataStore.getKnownName(uuid);
    }

    private void sendPlayer(Player player, String key, String fallback) {
        Text.sendPlain(player, languageService.translate(player, key, fallback));
    }

    private void sendPlayer(Player player, String key, String fallback, Map<String, String> placeholders) {
        Text.sendPlain(player, languageService.translate(player, key, fallback), placeholders);
    }

    private void broadcastToAll(String key, String fallback, Map<String, String> placeholders) {
        for (Player online : Bukkit.getOnlinePlayers()) {
            Text.sendPlain(online, languageService.translate(online, key, fallback), placeholders);
        }
    }

    private record StoredScar(Location altarCenter, Map<Location, BlockData> blocks) {
    }
}
