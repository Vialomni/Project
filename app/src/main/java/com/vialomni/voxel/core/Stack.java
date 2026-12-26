package com.vialomni.voxel.core;

/** Bir slottaki eşya yığını. damage yalnızca aletlerde kullanılır. */
public final class Stack {
    public int id, count, damage;

    public Stack(int id, int count, int damage) {
        this.id = id;
        this.count = count;
        this.damage = damage;
    }

    public Stack copy() { return new Stack(id, count, damage); }
}
