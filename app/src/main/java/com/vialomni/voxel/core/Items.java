package com.vialomni.voxel.core;

/** Envanter kimlikleri: 0..Blocks.COUNT-1 bloklar, sonrası eşyalar. */
public final class Items {
    public static final int STICK = Blocks.COUNT;
    public static final int FIRST_TOOL = STICK + 1;
    public static final int FIRST_HEAD = FIRST_TOOL + 8;
    public static final int FIBER = FIRST_HEAD + 8, ROPE = FIBER + 1, BASKET = ROPE + 1;
    public static final int BERRY = BASKET + 1,
            DRY_GRASS = BERRY + 1, FIRE_STARTER = DRY_GRASS + 1,
            RAW_MEAT = FIRE_STARTER + 1, COOKED_MEAT = RAW_MEAT + 1;
    public static final int COUNT = COOKED_MEAT + 1;
    public static final int TORCH_STICKS = 3;
    public static final int KNIFE = 0, AXE = 1, PICK = 2, SHOVEL = 3;
    public static final int FLINT = 0, STONE = 1;
    public static final String[] TOOL_NAMES = {"Bıçak", "Balta", "Kazma", "Kürek"};
    private static final String[] NAMES = {"", "Çimenli toprak", "Toprak", "Kayaç", "Granit", "Bazalt",
            "Kireçtaşı", "Çakmaktaşlı kireçtaşı", "Kum", "Çakıl", "Çakmaktaşlı çakıl", "Kil", "Su",
            "Odun", "Yaprak", "Kar", "Taş", "Çakmaktaşı", "Ot", "Ot sandık", "Meyveli çalı", "Çalı",
            "Kamp ateşi", "Yanan kamp ateşi", "Meşale",
            "Yontma", "Şekilsiz kil", "Ham çömlek", "Pişirme ateşi", "Yanan pişirme ateşi", "Çömlek"};

    /** 8x8 yontma şablonları; '#' kalması gereken kısım. */
    public static final String[][] SHAPES = {
            {"...##...", "..###...", "..###...", "..###...", "..###...", "..###...", "...##...", "...##..."},
            {"........", ".###....", ".#####..", ".######.", ".######.", ".#####..", ".###....", "........"},
            {"........", "..####..", ".######.", "###..###", "##....##", "#......#", "........", "........"},
            {"..####..", ".######.", ".######.", ".######.", ".######.", "..####..", "...##...", "...##..."},
    };

    private Items() {}

    /** Yenince kazanılan tokluk; yiyecek değilse 0. */
    public static float food(int item) { return item == BERRY || item == RAW_MEAT ? 2 : item == COOKED_MEAT ? 7 : 0; }

    public static int tool(int material, int kind) { return FIRST_TOOL + material * 4 + kind; }
    public static int head(int material, int kind) { return FIRST_HEAD + material * 4 + kind; }
    public static boolean isTool(int item) { return item >= FIRST_TOOL && item < FIRST_HEAD; }
    public static boolean isHead(int item) { return item >= FIRST_HEAD && item < FIBER; }
    public static int kind(int item) { return isTool(item) ? (item - FIRST_TOOL) % 4 : -1; }
    public static int material(int item) { return (item - (isHead(item) ? FIRST_HEAD : FIRST_TOOL)) / 4; }
    public static int durability(int item) { return material(item) == FLINT ? 90 : 50; }
    public static int materialBlock(int material) { return material == FLINT ? Blocks.LOOSE_FLINT : Blocks.LOOSE_STONE; }
    public static int max(int item) { return isTool(item) || item == BASKET || item == FIRE_STARTER ? 1 : 64; }

    public static String name(int item) {
        if (item < Blocks.COUNT) return NAMES[item];
        if (item == STICK) return "Çubuk";
        if (item == BERRY) return "Yaban meyvesi";
        if (item == RAW_MEAT) return "Çiğ et";
        if (item == COOKED_MEAT) return "Pişmiş et";
        if (item == DRY_GRASS) return "Kuru ot";
        if (item == FIRE_STARTER) return "Ateş çubuğu";
        if (item == FIBER) return "Lif";
        if (item == ROPE) return "İp";
        if (item == BASKET) return "Sepet (çanta)";
        String metal = material(item) == FLINT ? "Çakmaktaşı " : "Taş ";
        if (isTool(item)) return metal + TOOL_NAMES[kind(item)].toLowerCase(new java.util.Locale("tr"));
        return metal + TOOL_NAMES[(item - FIRST_HEAD) % 4].toLowerCase(new java.util.Locale("tr")) + " başlığı";
    }
}
