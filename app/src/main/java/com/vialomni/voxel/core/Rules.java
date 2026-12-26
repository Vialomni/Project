package com.vialomni.voxel.core;

/** Hangi blok neyle, ne kadar sürede kırılır. */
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
        if (Blocks.loose(block)) return 0.15f;
        if (rock(block)) return kind == Items.PICK ? 1.8f / speed : -1;
        if (block == Blocks.LOG) return kind == Items.AXE ? 2.4f / speed : -1;
        if (soil(block)) return kind == Items.SHOVEL ? 0.3f / speed : 0.8f;
        if (block == Blocks.LEAVES) return kind == Items.KNIFE ? 0.15f : 0.4f;
        return 1f;
    }

    /** Alet bu blokta aşınır mı? */
    public static boolean wears(int block, int item) {
        int kind = Items.kind(item);
        return rock(block) && kind == Items.PICK || block == Blocks.LOG && kind == Items.AXE
                || soil(block) && kind == Items.SHOVEL || block == Blocks.LEAVES && kind == Items.KNIFE;
    }

    /** roll: 0..1 arası rastgele sayı. */
    public static void collect(SaveData save, int block, int item, float roll) {
        if (block == Blocks.LEAVES) {
            if (roll < (Items.kind(item) == Items.KNIFE ? 0.8f : 0.3f)) save.add(Items.STICK, 1);
            else save.add(Blocks.LEAVES, 1);
        } else if (block == Blocks.GRASS) {
            save.add(Blocks.DIRT, 1);
        } else if (block == Blocks.FLINT_GRAVEL) {
            save.add(Blocks.GRAVEL, 1);
            save.add(Blocks.LOOSE_FLINT, 1);
        } else if (block == Blocks.FLINT_LIMESTONE) {
            save.add(Blocks.LIMESTONE, 1);
            save.add(Blocks.LOOSE_FLINT, 1);
        } else {
            save.add(block, 1);
            if (rock(block) && roll < 0.5f) save.add(Blocks.LOOSE_STONE, 1);
        }
    }
}
