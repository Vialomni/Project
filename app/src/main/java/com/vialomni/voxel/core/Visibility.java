package com.vialomni.voxel.core;

/** Bir chunk'ın hangi yüzlerinden hangilerine hava yoluyla görülebildiği (mağara elemesi). */
public final class Visibility {
    public static final long ALL = (1L << 36) - 1;

    private Visibility() {}

    public static boolean connected(long mask, int from, int to) {
        return (mask & 1L << (from * 6 + to)) != 0;
    }

    public static long compute(byte[] blocks) {
        boolean[] seen = new boolean[4096];
        int[] stack = new int[4096];
        long result = 0;
        for (int start = 0; start < 4096; start++) {
            if (seen[start] || Blocks.solid(blocks[start])) continue;
            int n = 0, faces = 0;
            stack[n++] = start;
            seen[start] = true;
            while (n > 0) {
                int i = stack[--n];
                int x = i & 15, z = i >> 4 & 15, y = i >> 8;
                for (int f = 0; f < 6; f++) {
                    int axis = f >> 1;
                    int c = axis == 0 ? x : axis == 1 ? y : z;
                    int step = axis == 0 ? 1 : axis == 1 ? 256 : 16;
                    if (c == ((f & 1) == 0 ? 0 : 15)) {
                        faces |= 1 << f;
                        continue;
                    }
                    int next = i + ((f & 1) == 0 ? -step : step);
                    if (!seen[next] && !Blocks.solid(blocks[next])) {
                        seen[next] = true;
                        stack[n++] = next;
                    }
                }
            }
            for (int a = 0; a < 6; a++)
                if ((faces & 1 << a) != 0) result |= (long) faces << (a * 6);
        }
        return result;
    }
}
