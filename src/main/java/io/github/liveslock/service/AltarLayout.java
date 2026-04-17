package io.github.liveslock.service;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;

public final class AltarLayout {

    private static final List<BlockSpec> BLOCKS = build();

    private AltarLayout() {
    }

    public static List<BlockSpec> blocks() {
        return BLOCKS;
    }

    public static boolean isAltarMaterial(Material material) {
        return material == Material.CRYING_OBSIDIAN
            || material == Material.GOLD_BLOCK
            || material == Material.DIAMOND_BLOCK;
    }

    public static Block bestCenter(Block clicked) {
        Block best = null;
        int bestScore = Integer.MIN_VALUE;
        for (int y = 0; y <= 3; y++) {
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    Block candidate = clicked.getRelative(x, -y, z);
                    int score = score(candidate);
                    if (score > bestScore) {
                        bestScore = score;
                        best = candidate;
                    }
                }
            }
        }
        return best;
    }

    public static int score(Block center) {
        int score = 0;
        for (BlockSpec expected : BLOCKS) {
            if (center.getRelative(expected.x(), expected.y(), expected.z()).getType() == expected.material()) {
                score++;
            }
        }
        return score;
    }

    public static boolean isValid(Block center) {
        for (BlockSpec expected : BLOCKS) {
            if (center.getRelative(expected.x(), expected.y(), expected.z()).getType() != expected.material()) {
                return false;
            }
        }
        return true;
    }

    public static PlacementCheck validatePlacement(Block center, boolean force) {
        List<String> issues = new ArrayList<>();
        for (BlockSpec spec : BLOCKS) {
            Block target = center.getRelative(spec.x(), spec.y(), spec.z());
            Material current = target.getType();
            if (!force && current != spec.material() && !isReplaceable(current)) {
                issues.add(describeBlocked(target.getLocation(), current));
            }
            if (!force && spec.y() == 0) {
                Material below = target.getRelative(0, -1, 0).getType();
                if (!below.isSolid() && !isAltarMaterial(below)) {
                    issues.add(describeUnsupported(target.getLocation()));
                }
            }
        }
        return new PlacementCheck(issues.isEmpty(), trimIssues(issues));
    }

    public static void place(Block center) {
        for (BlockSpec spec : BLOCKS) {
            center.getRelative(spec.x(), spec.y(), spec.z()).setType(spec.material(), false);
        }
    }

    private static List<String> trimIssues(List<String> issues) {
        List<String> distinct = new ArrayList<>();
        for (String issue : issues) {
            if (!distinct.contains(issue)) {
                distinct.add(issue);
            }
            if (distinct.size() >= 6) {
                break;
            }
        }
        return List.copyOf(distinct);
    }

    private static String describeBlocked(Location location, Material material) {
        return friendly(material) + " at " + location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ();
    }

    private static String describeUnsupported(Location location) {
        return "no support at " + location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ();
    }

    private static boolean isReplaceable(Material material) {
        String name = material.name();
        return material.isAir()
            || material == Material.SHORT_GRASS
            || material == Material.TALL_GRASS
            || material == Material.FERN
            || material == Material.LARGE_FERN
            || material == Material.VINE
            || material == Material.SNOW
            || material == Material.DEAD_BUSH
            || name.endsWith("FLOWER")
            || name.endsWith("BLOSSOM")
            || name.endsWith("TULIP")
            || name.endsWith("ORCHID")
            || name.endsWith("DAISY")
            || name.endsWith("ROSE")
            || name.endsWith("LILAC")
            || name.endsWith("PEONY")
            || name.endsWith("SAPLING")
            || name.endsWith("ROOTS");
    }

    private static List<BlockSpec> build() {
        List<BlockSpec> blocks = new ArrayList<>();

        addRow(blocks, -3, "DCCGCCD");
        addRow(blocks, -2, "CGCCCGC");
        addRow(blocks, -1, "CCDGDCC");
        addRow(blocks, 0, "GCGCGCG");
        addRow(blocks, 1, "CCDGDCC");
        addRow(blocks, 2, "CGCCCGC");
        addRow(blocks, 3, "DCCGCCD");

        blocks.addAll(List.of(
            new BlockSpec(-2, 1, -2, Material.CRYING_OBSIDIAN),
            new BlockSpec(0, 1, -2, Material.GOLD_BLOCK),
            new BlockSpec(2, 1, -2, Material.CRYING_OBSIDIAN),
            new BlockSpec(-2, 1, 0, Material.GOLD_BLOCK),
            new BlockSpec(2, 1, 0, Material.GOLD_BLOCK),
            new BlockSpec(-2, 1, 2, Material.CRYING_OBSIDIAN),
            new BlockSpec(0, 1, 2, Material.GOLD_BLOCK),
            new BlockSpec(2, 1, 2, Material.CRYING_OBSIDIAN),
            new BlockSpec(0, 1, 0, Material.CRYING_OBSIDIAN),
            new BlockSpec(-1, 2, 0, Material.DIAMOND_BLOCK),
            new BlockSpec(1, 2, 0, Material.DIAMOND_BLOCK),
            new BlockSpec(0, 2, -1, Material.DIAMOND_BLOCK),
            new BlockSpec(0, 2, 1, Material.DIAMOND_BLOCK),
            new BlockSpec(0, 2, 0, Material.GOLD_BLOCK),
            new BlockSpec(0, 3, 0, Material.DIAMOND_BLOCK)
        ));

        return List.copyOf(blocks);
    }

    private static void addRow(List<BlockSpec> blocks, int z, String pattern) {
        int startX = -3;
        for (int index = 0; index < pattern.length(); index++) {
            blocks.add(new BlockSpec(startX + index, 0, z, materialFor(pattern.charAt(index))));
        }
    }

    private static Material materialFor(char token) {
        return switch (token) {
            case 'D' -> Material.DIAMOND_BLOCK;
            case 'G' -> Material.GOLD_BLOCK;
            default -> Material.CRYING_OBSIDIAN;
        };
    }

    private static String friendly(Material material) {
        return material.name().toLowerCase().replace('_', ' ');
    }

    public record BlockSpec(int x, int y, int z, Material material) {
    }

    public record PlacementCheck(boolean valid, List<String> issues) {
    }
}
