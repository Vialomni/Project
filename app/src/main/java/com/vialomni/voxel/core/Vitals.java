package com.vialomni.voxel.core;

/** Can, açlık ve nefes. Açlık ve iyileşme oyun zamanıyla, boğulma gerçek zamanla işler. */
public final class Vitals {
    public static final float MAX = 20, BREATH = 10, BERRY_FOOD = 2;
    /** Tam tokluk 1,5 oyun gününde biter. */
    private static final double HUNGER_PER_DAY = MAX / 1.5;
    private static final double STEP = 1 / 48.0;     // yarım oyun saati

    public float health = MAX, hunger = MAX, breath = BREATH;

    /** Geçen oyun zamanı (gün). Büyük atlamalar küçük adımlara bölünür. */
    public void pass(double days) {
        while (days > 0 && health > 0) {
            double d = Math.min(days, STEP);
            days -= d;
            hunger = (float) Math.max(0, hunger - HUNGER_PER_DAY * d);
            if (hunger <= 0) {
                health -= (float) (d * 24);          // saatte 1 can
            } else if (hunger > MAX / 2 && health < MAX) {
                float heal = (float) Math.min(d * 48, MAX - health);   // yarım saatte 1 can
                health += heal;
                hunger = Math.max(0, hunger - heal * 0.25f);
            }
        }
    }

    /** Gerçek saniye; baş su altındaysa nefes tükenir, sonra can azalır. */
    public void breathe(float dt, boolean underwater) {
        if (!underwater) {
            breath = Math.min(BREATH, breath + dt * 5);
            return;
        }
        breath -= dt;
        if (breath < 0) {
            health += breath * 2;                    // saniyede 2 can
            breath = 0;
        }
    }

    /** İlk 3 blok zararsız, sonraki her blok 2 can. */
    public void fall(double blocks) {
        health -= Math.max(0, (int) Math.floor(blocks - 3)) * 2;
    }

    /** Toksa yemez ve false döner. */
    public boolean eat(float food) {
        if (hunger > MAX - 0.5f) return false;
        hunger = Math.min(MAX, hunger + food);
        return true;
    }

    public boolean dead() { return health <= 0; }

    public void revive() {
        health = hunger = MAX;
        breath = BREATH;
    }
}
