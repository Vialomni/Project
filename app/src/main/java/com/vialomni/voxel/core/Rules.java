package com.vialomni.voxel.core;

/** Hangi blok neyle, ne kadar sürede kırılır ve ne düşürür. */
public final class Rules {
    private Rules() {}

    public static boolean rock(int b) {
        return b == Blocks.STONE || b == Blocks.GRANITE || b == Blocks.BASALT
                || b == Blocks.LIMESTONE || b == Blocks.FLINT_LIMESTONE;
    }

    private static boolean soil(int b) {
        return b == Blocks.GRASS || b == Blocks.DIRT || b == Blocks.SAND || b == Blocks.GRAVEL
                || b == Blocks.FLINT_GRAVEL || b == Blocks.CLAY || b == Blocks.SNOW;
    }

    /** Saniye; bu eşyayla kırılamıyorsa -1. */
    public static float breakTime(int block, int item) {
        int kind = Items.kind(item);
        float speed = Items.isTool(item) && Items.material(item) == Items.FLINT ? 1.35f : 1f;
        if (Blocks.bush(block) || block == Blocks.CAMPFIRE || block == Blocks.CAMPFIRE_LIT
                || block >= Blocks.KNAP && block <= Blocks.POT) return 0.6f;
        if (Blocks.loose(block)) return 0.15f;
        if (rock(block)) return kind == Items.PICK ? 1.8f / speed : -1;
        if (block == Blocks.LOG) return kind == Items.AXE ? 2.4f / speed : -1;
        if (soil(block)) return kind == Items.SHOVEL ? 0.3f / speed : 0.8f;
        if (block == Blocks.LEAVES) return kind == Items.KNIFE ? 0.15f : 0.4f;
        if (block == Blocks.CHEST) return kind == Items.AXE ? 0.6f : 1.5f;
        return 1f;
    }

    /** Olgun bir çalıdan toplanan meyve sayısı. */
    public static int berries(float roll) { return roll < 0.5f ? 2 : 3; }

    /** Alet bu blokta aşınır mı? */
    public static boolean wears(int block, int item) {
        int kind = Items.kind(item);
        return rock(block) && kind == Items.PICK || block == Blocks.LOG && kind == Items.AXE
                || soil(block) && kind == Items.SHOVEL
                || (block == Blocks.LEAVES || block == Blocks.TALL_GRASS) && kind == Items.KNIFE;
    }

    /** Düşenler, {eşya, miktar}. roll: 0..1 arası rastgele sayı. */
    public static int[][] drops(int block, int item, float roll) {
        if (block == Blocks.TALL_GRASS)
            // Bıçakla: %45 lif, %45 kuru ot, %10 ikisi birden.
            return Items.kind(item) != Items.KNIFE ? new int[0][]
                    : roll < 0.45f ? new int[][]{{Items.FIBER, 1}}
                    : roll < 0.9f ? new int[][]{{Items.DRY_GRASS, 1}}
                    : new int[][]{{Items.FIBER, 1}, {Items.DRY_GRASS, 1}};
        if (block == Blocks.CLAYFORM) return new int[][]{{Blocks.CLAY, Work.CLAY_COST}};
        if (block == Blocks.KILN)
            return new int[][]{{Blocks.RAW_POT, 1}, {Items.DRY_GRASS, 4}, {Items.STICK, 4}, {Blocks.LOG, 2}};
        if (block == Blocks.KILN_LIT) return new int[][]{{Blocks.RAW_POT, 1}};
        if (block == Blocks.CAMPFIRE_LIT) return new int[][]{{Blocks.CAMPFIRE, 1}};
        if (block == Blocks.LEAVES)
            return new int[][]{{roll < (Items.kind(item) == Items.KNIFE ? 0.8f : 0.3f) ? Items.STICK : Blocks.LEAVES, 1}};
        if (block == Blocks.BERRY_BUSH)
            return new int[][]{{Blocks.BUSH, 1}, {Items.BERRY, berries(roll)}};
        if (block == Blocks.GRASS) return new int[][]{{Blocks.DIRT, 1}};
        if (block == Blocks.FLINT_GRAVEL) return new int[][]{{Blocks.GRAVEL, 1}, {Blocks.LOOSE_FLINT, 1}};
        if (block == Blocks.FLINT_LIMESTONE) return new int[][]{{Blocks.LIMESTONE, 1}, {Blocks.LOOSE_FLINT, 1}};
        if (rock(block) && roll < 0.5f) return new int[][]{{block, 1}, {Blocks.LOOSE_STONE, 1}};
        return new int[][]{{block, 1}};
    }
}
