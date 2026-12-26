package com.vialomni.voxel.core;

import java.util.Random;

/** Dolaşan av hayvanı. Kayda yazılmaz; oyuncunun çevresinde yeniden doğar. */
public final class Animal {
    public static final int RABBIT = 0, PIG = 1;

    public final int type;
    public double x, y, z;
    public float yaw, health;
    private float timer, flee;
    private double speed;

    public Animal(int type, double x, double y, double z) {
        this.type = type;
        this.x = x; this.y = y; this.z = z;
        health = type == PIG ? 10 : 4;
    }

    public double half() { return type == PIG ? 0.45 : 0.25; }

    public double height() { return type == PIG ? 0.9 : 0.55; }

    public int meat() { return type == PIG ? 3 : 1; }

    public void hit(float damage) {
        health -= damage;
        flee = 5;
        timer = 0;
    }

    private static int floor(double v) { return (int) Math.floor(v); }

    public void update(Player.Blockmap map, float dt, Random random, double px, double pz) {
        if (map.get(floor(x), floor(y), floor(z)) < 0) return;
        timer -= dt;
        flee -= dt;
        if (timer <= 0) {
            if (flee > 0) {
                yaw = (float) (Math.atan2(x - px, z - pz) + random.nextFloat() - 0.5);
                speed = type == PIG ? 3 : 4;
                timer = 0.6f;
            } else {
                boolean walk = random.nextBoolean();
                if (walk) yaw = random.nextFloat() * 6.283f;
                speed = walk ? 1.1 : 0;
                timer = 1 + random.nextFloat() * 3;
            }
        }
        if (speed > 0) {
            double nx = x + Math.sin(yaw) * speed * dt, nz = z + Math.cos(yaw) * speed * dt;
            double ax = nx + Math.sin(yaw) * half(), az = nz + Math.cos(yaw) * half();
            int ahead = map.get(floor(ax), floor(y + 0.1), floor(az));
            int under = map.get(floor(ax), floor(y - 0.5), floor(az));
            int deeper = map.get(floor(ax), floor(y - 1.5), floor(az));
            if (ahead < 0 || ahead == Blocks.WATER || under == Blocks.WATER
                    || under == Blocks.AIR && deeper == Blocks.AIR) turn(random);
            else if (Blocks.solid(ahead)) {
                // Bir basamaklık engele sıçrar.
                int above = map.get(floor(ax), floor(y + 1.1), floor(az));
                if (above >= 0 && !Blocks.solid(above)) y = floor(y + 0.1) + 1;
                else turn(random);
            } else {
                x = nx;
                z = nz;
            }
        }
        double fallen = y - 7 * dt;
        int below = map.get(floor(x), floor(fallen), floor(z));
        if (below >= 0) y = Blocks.solid(below) ? floor(fallen) + 1 : fallen;
    }

    private void turn(Random random) {
        yaw += 2 + random.nextFloat() * 2;
        timer = 0.5f;
    }

    /** Işının kutuya girdiği uzaklık; ıskalarsa -1. */
    public static double ray(double ox, double oy, double oz, double dx, double dy, double dz,
                             double x0, double y0, double z0, double x1, double y1, double z1) {
        double near = 0, far = 1e9;
        double[] o = {ox, oy, oz}, d = {dx, dy, dz}, min = {x0, y0, z0}, max = {x1, y1, z1};
        for (int i = 0; i < 3; i++) {
            double a = (min[i] - o[i]) / d[i], b = (max[i] - o[i]) / d[i];
            near = Math.max(near, Math.min(a, b));
            far = Math.min(far, Math.max(a, b));
        }
        return near <= far ? near : -1;
    }
}
