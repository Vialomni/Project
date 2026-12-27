package com.vialomni.voxel.core;

/** Ekinler: her türün dört büyüme aşaması ardışık bloklardır. */
public final class Farming {
    public static final int STAGES = 4;

    private Farming() {}

    public static boolean crop(int block) { return block >= Blocks.WHEAT && block < Blocks.CARROTS + STAGES; }

    public static boolean ripe(int block) {
        return block == Blocks.WHEAT + STAGES - 1 || block == Blocks.CARROTS + STAGES - 1;
    }

    /** Tohumun ektiği ilk aşama; tohum değilse 0. */
    public static int planted(int item) {
        return item == Items.WHEAT_SEEDS ? Blocks.WHEAT : item == Items.CARROT_SEEDS ? Blocks.CARROTS : 0;
    }

    /** Bir sonraki aşamaya kadar geçecek oyun günü. */
    public static double stageDays(int block, int season, boolean watered) {
        double days = block >= Blocks.CARROTS ? 0.8 : 1.2;
        if (season == Season.AUTUMN) days *= 1.5;
        return watered ? days * 0.7 : days;
    }
}
