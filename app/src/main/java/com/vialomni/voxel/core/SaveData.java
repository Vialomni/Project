package com.vialomni.voxel.core;

import java.io.*;
import java.util.HashMap;
import java.util.Map;

/** Kayıt: yalnızca değiştirilen bloklar, envanter ve oyuncunun yeri. */
public final class SaveData {
    private static final class Pos {
        final int x, y, z;
        Pos(int x, int y, int z) { this.x = x; this.y = y; this.z = z; }
        @Override public boolean equals(Object o) {
            if (!(o instanceof Pos)) return false;
            Pos p = (Pos) o;
            return x == p.x && y == p.y && z == p.z;
        }
        @Override public int hashCode() { return (x * 31 + y) * 31 + z; }
    }

    private final HashMap<Pos, HashMap<Integer, Byte>> edits = new HashMap<>();
    private final int[] items = new int[Items.COUNT];
    private final int[] wear = new int[Items.COUNT];
    public boolean hasPlayer;
    public double x, y, z;
    public float yaw, pitch;

    public synchronized int count(int block) { return items[block]; }

    public synchronized void add(int block, int n) { items[block] += n; }

    /** Aleti bir kez aşındırır; kırılırsa envanterden düşer. */
    public synchronized void use(int tool) {
        if (++wear[tool] >= Items.durability(tool)) {
            wear[tool] = 0;
            items[tool]--;
        }
    }

    /** Eldeki aletin kalan sağlamlığı, 0..1. */
    public synchronized float health(int tool) { return 1 - (float) wear[tool] / Items.durability(tool); }

    public synchronized void player(double x, double y, double z, float yaw, float pitch) {
        this.x = x; this.y = y; this.z = z;
        this.yaw = yaw; this.pitch = pitch;
        hasPlayer = true;
    }

    public synchronized void edit(int cx, int cy, int cz, int index, byte block) {
        edits.computeIfAbsent(new Pos(cx, cy, cz), k -> new HashMap<>()).put(index, block);
    }

    /** Üretilen chunk'a oyuncunun değişikliklerini uygular. */
    public synchronized byte[] apply(int cx, int cy, int cz, byte[] blocks) {
        HashMap<Integer, Byte> map = edits.get(new Pos(cx, cy, cz));
        if (map == null) return blocks;
        byte[] copy = blocks.clone();
        for (Map.Entry<Integer, Byte> e : map.entrySet()) copy[e.getKey()] = e.getValue();
        return copy;
    }

    public synchronized void write(File file) throws IOException {
        File temp = new File(file.getPath() + ".tmp");
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(temp)))) {
            out.writeInt(2);
            out.writeBoolean(hasPlayer);
            out.writeDouble(x); out.writeDouble(y); out.writeDouble(z);
            out.writeFloat(yaw); out.writeFloat(pitch);
            out.writeInt(items.length);
            for (int n : items) out.writeInt(n);
            for (int n : wear) out.writeInt(n);
            out.writeInt(edits.size());
            for (Map.Entry<Pos, HashMap<Integer, Byte>> c : edits.entrySet()) {
                out.writeInt(c.getKey().x); out.writeInt(c.getKey().y); out.writeInt(c.getKey().z);
                out.writeInt(c.getValue().size());
                for (Map.Entry<Integer, Byte> e : c.getValue().entrySet()) {
                    out.writeShort(e.getKey());
                    out.writeByte(e.getValue());
                }
            }
        }
        if (!temp.renameTo(file)) throw new IOException("rename");
    }

    /** Dosya yoksa ya da bozuksa boş kayıt döner; bozuk dosya yedeklenir. */
    public static SaveData load(File file) {
        SaveData s = new SaveData();
        if (!file.exists()) return s;
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(file)))) {
            int version = in.readInt();
            if (version != 1 && version != 2) throw new IOException("version");
            s.hasPlayer = in.readBoolean();
            s.x = in.readDouble(); s.y = in.readDouble(); s.z = in.readDouble();
            s.yaw = in.readFloat(); s.pitch = in.readFloat();
            int n = in.readInt();
            for (int i = 0; i < n; i++) {
                int v = in.readInt();
                if (i < s.items.length) s.items[i] = v;
            }
            for (int i = 0; version > 1 && i < n; i++) {
                int v = in.readInt();
                if (i < s.wear.length) s.wear[i] = v;
            }
            for (int c = in.readInt(); c > 0; c--) {
                int cx = in.readInt(), cy = in.readInt(), cz = in.readInt();
                for (int e = in.readInt(); e > 0; e--) s.edit(cx, cy, cz, in.readShort(), in.readByte());
            }
            return s;
        } catch (IOException e) {
            file.renameTo(new File(file.getPath() + ".bozuk"));
            return new SaveData();
        }
    }
}
