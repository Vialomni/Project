package com.vialomni.voxel.core;

import java.util.ArrayList;
import java.util.List;

/** Şekilsiz tarifler: birleştirme alanındaki türler tam uymalı, miktar yeterli olmalı. */
public final class Recipes {
    public static final class Recipe {
        public final int result, count;
        /** {eşya, miktar} çiftleri. */
        public final int[][] needs;

        Recipe(int result, int count, int[]... needs) {
            this.result = result;
            this.count = count;
            this.needs = needs;
        }
    }

    public static final List<Recipe> ALL = new ArrayList<>();

    static {
        ALL.add(new Recipe(Items.ROPE, 1, new int[]{Items.FIBER, 3}));
        ALL.add(new Recipe(Items.BASKET, 1, new int[]{Items.ROPE, 4}));
        ALL.add(new Recipe(Blocks.CHEST, 1, new int[]{Items.ROPE, 6}, new int[]{Items.STICK, 4}));
        ALL.add(new Recipe(Blocks.CAMPFIRE, 1, new int[]{Items.DRY_GRASS, 4}, new int[]{Items.STICK, 3}));
        ALL.add(new Recipe(Items.FIRE_STARTER, 1, new int[]{Items.STICK, 3}));
        ALL.add(new Recipe(Items.DOUGH, 1, new int[]{Items.GRAIN, 3}));
        for (int m = 0; m < 2; m++)
            for (int k = 0; k < Items.KINDS; k++) {
                int[] head = {Items.head(m, k), 1}, stick = {Items.STICK, 1}, rope = {Items.ROPE, 1};
                // Bıçak ip istemez; ilk lifi toplayabilmek için gereklidir.
                ALL.add(k == Items.KNIFE ? new Recipe(Items.tool(m, k), 1, head, stick)
                        : new Recipe(Items.tool(m, k), 1, head, stick, rope));
            }
    }

    private Recipes() {}

    private static int total(Stack[] grid, int id) {
        int n = 0;
        for (Stack s : grid) if (s != null && s.id == id) n += s.count;
        return n;
    }

    public static Recipe match(Stack[] grid) {
        next:
        for (Recipe r : ALL) {
            for (int[] need : r.needs) if (total(grid, need[0]) < need[1]) continue next;
            for (Stack s : grid) {
                if (s == null) continue;
                boolean used = false;
                for (int[] need : r.needs) used |= need[0] == s.id;
                if (!used) continue next;
            }
            return r;
        }
        return null;
    }

    static void consume(Stack[] grid, Recipe r) {
        for (int[] need : r.needs) {
            int left = need[1];
            for (int i = 0; i < grid.length && left > 0; i++) {
                if (grid[i] == null || grid[i].id != need[0]) continue;
                int n = Math.min(left, grid[i].count);
                grid[i].count -= n;
                left -= n;
                if (grid[i].count == 0) grid[i] = null;
            }
        }
    }
}
