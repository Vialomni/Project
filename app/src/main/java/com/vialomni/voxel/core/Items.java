package com.vialomni.voxel.core;

/** Envanter kimlikleri: 0..Blocks.COUNT-1 bloklar, sonrası eşyalar. */
public final class Items {
    public static final int STICK = Blocks.COUNT;
    public static final int FIRST_TOOL = STICK + 1;
    public static final int KNIFE = 0, AXE = 1, PICK = 2, SHOVEL = 3;
    public static final int FLINT = 0, STONE = 1;
    public static final int COUNT = FIRST_TOOL + 8;
    public static final String[] TOOL_NAMES = {"Bıçak", "Balta", "Kazma", "Kürek"};

    /** 8x8 yontma şablonları; '#' kalması gereken kısım. */
    public static final String[][] SHAPES = {
            {"...##...", "..###...", "..###...", "..###...", "..###...", "..###...", "...##...", "...##..."},
            {"........", ".###....", ".#####..", ".######.", ".######.", ".#####..", ".###....", "........"},
            {"........", "..####..", ".######.", "###..###", "##....##", "#......#", "........", "........"},
            {"..####..", ".######.", ".######.", ".######.", ".######.", "..####..", "...##...", "...##..."},
    };

    private Items() {}

    public static int tool(int material, int kind) { return FIRST_TOOL + material * 4 + kind; }
    public static boolean isTool(int item) { return item >= FIRST_TOOL; }
    public static int kind(int item) { return isTool(item) ? (item - FIRST_TOOL) % 4 : -1; }
    public static int material(int item) { return (item - FIRST_TOOL) / 4; }
    public static int durability(int item) { return material(item) == FLINT ? 90 : 50; }
    public static int materialBlock(int material) { return material == FLINT ? Blocks.LOOSE_FLINT : Blocks.LOOSE_STONE; }
}
