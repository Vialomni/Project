package com.vialomni.voxel.core;

/**
 * 9 hotbar slotu + takılı her sepet için 6 slot. İş parçacıkları arasında
 * paylaşılır; çağıran SaveData üzerinde kilit tutar.
 */
public final class Inventory {
    public static final int HOTBAR = 9, BAG_SIZE = 6, BAGS = 4;
    public final Stack[] slots = new Stack[HOTBAR + BAGS * BAG_SIZE];
    public final Stack[] bags = new Stack[BAGS];
    public final Stack[] grid = new Stack[9];
    /** Envanter ekranında parmakla taşınan yığın. */
    public Stack held;

    public boolean active(int i) { return i < HOTBAR || bags[(i - HOTBAR) / BAG_SIZE] != null; }

    public int count(int id) {
        int n = 0;
        for (int i = 0; i < slots.length; i++)
            if (active(i) && slots[i] != null && slots[i].id == id) n += slots[i].count;
        return n;
    }

    private int add(Stack[] target, int id, int n) {
        int max = Items.max(id);
        for (int i = 0; i < target.length && n > 0; i++) {
            Stack s = target[i];
            if (active(i) && s != null && s.id == id && s.count < max) {
                int k = Math.min(n, max - s.count);
                s.count += k;
                n -= k;
            }
        }
        for (int i = 0; i < target.length && n > 0; i++) {
            if (active(i) && target[i] == null) {
                int k = Math.min(n, max);
                target[i] = new Stack(id, k, 0);
                n -= k;
            }
        }
        return n;
    }

    /** Sığmayan miktarı döndürür. */
    public int add(int id, int n) { return add(slots, id, n); }

    /** {eşya, miktar} listesinin tamamı sığar mı? */
    public boolean fits(int[][] items) {
        Stack[] copy = new Stack[slots.length];
        for (int i = 0; i < slots.length; i++) if (slots[i] != null) copy[i] = slots[i].copy();
        for (int[] it : items) if (add(copy, it[0], it[1]) > 0) return false;
        return true;
    }

    public void remove(int id, int n) {
        for (int i = slots.length - 1; i >= 0 && n > 0; i--) {
            if (!active(i) || slots[i] == null || slots[i].id != id) continue;
            int k = Math.min(n, slots[i].count);
            slots[i].count -= k;
            n -= k;
            if (slots[i].count == 0) slots[i] = null;
        }
    }

    /** Slottaki yığından bir tane eksiltir. */
    public void take(int slot) {
        if (slots[slot] != null && --slots[slot].count == 0) slots[slot] = null;
    }

    /** Slottaki aleti aşındırır; kırılırsa slot boşalır. */
    public void use(int slot) {
        Stack s = slots[slot];
        if (s != null && ++s.damage >= Items.durability(s.id)) slots[slot] = null;
    }

    /** Dokunma: al / bırak / birleştir / yer değiştir. single: yarısını al ya da bir tane bırak. */
    public void click(Stack[] box, int i, boolean single) {
        Stack s = box[i];
        if (held == null) {
            if (s == null) return;
            int n = single ? (s.count + 1) / 2 : s.count;
            held = new Stack(s.id, n, s.damage);
            if ((s.count -= n) == 0) box[i] = null;
        } else if (s == null) {
            int n = single ? 1 : held.count;
            box[i] = new Stack(held.id, n, held.damage);
            if ((held.count -= n) == 0) held = null;
        } else if (s.id == held.id && Items.max(s.id) > 1) {
            int n = Math.min(single ? 1 : held.count, Items.max(s.id) - s.count);
            s.count += n;
            if ((held.count -= n) == 0) held = null;
        } else {
            box[i] = held;
            held = s;
        }
    }

    /** Çanta slotuna yalnızca sepet takılır; dolu çanta çıkarılamaz. */
    public boolean clickBag(int bag) {
        if (held != null && (held.id != Items.BASKET || bags[bag] != null)) return false;
        if (held == null) {
            for (int i = 0; i < BAG_SIZE; i++) if (slots[HOTBAR + bag * BAG_SIZE + i] != null) return false;
        }
        Stack old = bags[bag];
        bags[bag] = held;
        held = old;
        return true;
    }

    /** Sonucu eldeki yığına alır. */
    public void craft() {
        Recipes.Recipe r = Recipes.match(grid);
        if (r == null) return;
        if (held != null && (held.id != r.result || held.count + r.count > Items.max(r.result))) return;
        Recipes.consume(grid, r);
        if (held == null) held = new Stack(r.result, r.count, 0);
        else held.count += r.count;
    }

    /** Ekran kapanırken eldekini yerleştirir; yer yoksa elde (kayıtta) kalır. */
    public void release() {
        if (held == null) return;
        if (held.damage == 0) {
            held.count = add(held.id, held.count);
            if (held.count == 0) held = null;
        }
        if (held != null) {
            for (int i = 0; i < slots.length; i++)
                if (active(i) && slots[i] == null) {
                    slots[i] = held;
                    held = null;
                    return;
                }
            for (int i = 0; i < grid.length; i++)
                if (grid[i] == null) {
                    grid[i] = held;
                    held = null;
                    return;
                }
        }
    }
}
