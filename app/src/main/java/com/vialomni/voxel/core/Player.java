package com.vialomni.voxel.core;

/** Oyuncu fiziği: 0,6 x 1,8 blokluk kutu; x,z merkez, y ayak hizası. */
public final class Player {
    public interface Blockmap {
        /** Yüklü olmayan yer için -1. */
        int get(int x, int y, int z);
    }

    public static final double EYE = 1.62;
    private static final double R = 0.3, HEIGHT = 1.8, EPS = 1e-4;

    public double x, y, z, vy;
    public boolean grounded;
    /** Bu karede yere çarpıldıysa düşülen yükseklik, yoksa 0. */
    public double fell;
    private double peak = -1e9;

    /** Işınlanma sonrası eski yükseklik düşme sayılmasın. */
    public void settle() { peak = y; vy = 0; }

    private static int floor(double v) { return (int) Math.floor(v); }

    public void update(Blockmap map, float dt, double wx, double wz, boolean jump, boolean down, boolean flying) {
        fell = 0;
        // Altındaki chunk henüz yoksa boşluğa düşme.
        if (map.get(floor(x), floor(y), floor(z)) < 0) return;
        // Bir bloğun içinde kaldıysa (ör. ağacın içinde doğma) yukarı çıkar.
        int feet = map.get(floor(x), floor(y), floor(z)), head = map.get(floor(x), floor(y + 1.5), floor(z));
        if (feet > 0 && Blocks.solid(feet) || head > 0 && Blocks.solid(head)) {
            y = Math.floor(y) + 1 + EPS;
            settle();
            return;
        }
        boolean water = map.get(floor(x), floor(y + 0.5), floor(z)) == Blocks.WATER;
        double speed = flying ? 12 : water ? 2.8 : 4.5;
        if (flying) {
            vy = ((jump ? 1 : 0) - (down ? 1 : 0)) * 10;
        } else if (water) {
            vy = Math.max(vy - 8 * dt, -3);
            if (jump) vy = 4;
        } else {
            vy = Math.max(vy - 26 * dt, -40);
            if (jump && grounded) vy = 8.2;
        }
        grounded = false;
        // Hızlı düşerken blokların içinden geçmemek için küçük adımlara bölünür.
        double dx = wx * speed * dt, dy = vy * dt, dz = wz * speed * dt;
        int steps = 1 + (int) (Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz))) / 0.4);
        for (int i = 0; i < steps; i++) {
            move(map, 0, dx / steps);
            move(map, 2, dz / steps);
            move(map, 1, dy / steps);
        }
        // Uçarken ya da suya girince düşme sıfırlanır.
        if (flying || water || map.get(floor(x), floor(y + 0.5), floor(z)) == Blocks.WATER) peak = y;
        else if (grounded) {
            fell = Math.max(0, peak - y);
            peak = y;
        } else peak = Math.max(peak, y);
    }

    private void move(Blockmap map, int axis, double d) {
        if (d == 0) return;
        double nx = x + (axis == 0 ? d : 0), ny = y + (axis == 1 ? d : 0), nz = z + (axis == 2 ? d : 0);
        if (!collides(map, nx, ny, nz)) {
            x = nx; y = ny; z = nz;
            return;
        }
        // Engele bitişik konuma yanaş.
        if (axis == 0) {
            double snap = d > 0 ? Math.floor(nx + R) - R - EPS : Math.floor(nx - R) + 1 + R + EPS;
            if (!collides(map, snap, y, z)) x = snap;
        } else if (axis == 2) {
            double snap = d > 0 ? Math.floor(nz + R) - R - EPS : Math.floor(nz - R) + 1 + R + EPS;
            if (!collides(map, x, y, snap)) z = snap;
        } else {
            double snap = d > 0 ? Math.floor(ny + HEIGHT) - HEIGHT - EPS : Math.floor(ny) + 1 + EPS;
            if (!collides(map, x, snap, z)) y = snap;
            if (d < 0) grounded = true;
            vy = 0;
        }
    }

    private static boolean collides(Blockmap map, double px, double py, double pz) {
        for (int bx = floor(px - R); bx <= floor(px + R); bx++)
            for (int by = floor(py); by <= floor(py + HEIGHT); by++)
                for (int bz = floor(pz - R); bz <= floor(pz + R); bz++) {
                    int b = map.get(bx, by, bz);
                    if (b < 0 || Blocks.solid(b)) return true;
                }
        return false;
    }

    public boolean overlaps(int bx, int by, int bz) {
        return bx + 1 > x - R && bx < x + R && by + 1 > y && by < y + HEIGHT && bz + 1 > z - R && bz < z + R;
    }

    /** out: vurulan blok (0-2) ve ondan önceki boş hücre (3-5). */
    public static boolean raycast(Blockmap map, double ox, double oy, double oz,
                                  double dx, double dy, double dz, double reach, int[] out) {
        int x = floor(ox), y = floor(oy), z = floor(oz);
        double tx = Math.abs(1 / dx), ty = Math.abs(1 / dy), tz = Math.abs(1 / dz);
        double mx = (dx > 0 ? x + 1 - ox : ox - x) * tx;
        double my = (dy > 0 ? y + 1 - oy : oy - y) * ty;
        double mz = (dz > 0 ? z + 1 - oz : oz - z) * tz;
        while (true) {
            int px = x, py = y, pz = z;
            double t;
            if (mx < my && mx < mz) { t = mx; mx += tx; x += dx > 0 ? 1 : -1; }
            else if (my < mz) { t = my; my += ty; y += dy > 0 ? 1 : -1; }
            else { t = mz; mz += tz; z += dz > 0 ? 1 : -1; }
            if (t > reach) return false;
            int b = map.get(x, y, z);
            if (b < 0) return false;
            if (b != Blocks.AIR && b != Blocks.WATER) {
                out[0] = x; out[1] = y; out[2] = z;
                out[3] = px; out[4] = py; out[5] = pz;
                return true;
            }
        }
    }
}
