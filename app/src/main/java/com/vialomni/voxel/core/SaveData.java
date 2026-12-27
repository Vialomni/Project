package com.vialomni.voxel.core;

import java.io.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Kayıt: değiştirilen bloklar, envanter, sandıklar ve oyuncunun yeri. */
public final class SaveData {
    public static final int CHEST_SIZE = 16;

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
    private final HashMap<Pos, Stack[]> chests = new HashMap<>();
    /** Sütun başına değişiklikler (x,z -> y -> blok). Kendi kilidi var; arka plan işleri okur. */
    private final HashMap<Long, java.util.TreeMap<Integer, Byte>> columns = new HashMap<>();

    public java.util.TreeMap<Integer, Byte> column(int x, int z) {
        synchronized (columns) {
            java.util.TreeMap<Integer, Byte> c = columns.get((long) x << 32 | z & 0xFFFFFFFFL);
            return c == null ? null : new java.util.TreeMap<>(c);
        }
    }

    public final Inventory inventory = new Inventory();
    public boolean hasPlayer;
    public double x, y, z;
    public float yaw, pitch;
    private double time = DayCycle.START;
    public final Vitals vitals = new Vitals();
    /** Boş çalıların yeniden meyve vereceği oyun zamanı. */
    private final HashMap<Pos, Double> bushes = new HashMap<>();
    private static final double REGROW_DAYS = 2;

    public synchronized void bushPicked(int x, int y, int z) { bushes.put(new Pos(x, y, z), time + REGROW_DAYS); }

    /** Pişirme ateşi çeyrek oyun gününde (12 gerçek dakika) biter; aynı zamanlayıcıyı kullanır. */
    public synchronized void kilnLit(int x, int y, int z) { bushes.put(new Pos(x, y, z), time + 0.25); }

    private final HashMap<Pos, Work> works = new HashMap<>();

    public synchronized Work work(int x, int y, int z) { return works.get(new Pos(x, y, z)); }

    public synchronized void putWork(int x, int y, int z, Work w) { works.put(new Pos(x, y, z), w); }

    public synchronized void removeWork(int x, int y, int z) { works.remove(new Pos(x, y, z)); }

    public interface WorkVisitor { void visit(int x, int y, int z, Work work); }

    public synchronized void forEachWork(WorkVisitor visitor) {
        for (Map.Entry<Pos, Work> w : works.entrySet())
            visitor.visit(w.getKey().x, w.getKey().y, w.getKey().z, w.getValue());
    }

    /** Sandık ya da çömlek boş mu? */
    public synchronized boolean empty(int x, int y, int z) {
        Stack[] c = chests.get(new Pos(x, y, z));
        if (c != null) for (Stack s : c) if (s != null) return false;
        return true;
    }

    /** Süresi dolan çalılar, {x, y, z}. */
    public synchronized List<int[]> dueBushes() {
        List<int[]> due = new ArrayList<>();
        for (Map.Entry<Pos, Double> b : bushes.entrySet())
            if (b.getValue() <= time) due.add(new int[]{b.getKey().x, b.getKey().y, b.getKey().z});
        return due;
    }

    public synchronized void forgetBush(int x, int y, int z) { bushes.remove(new Pos(x, y, z)); }

    public synchronized double time() { return time; }

    private double calendarStart;

    /** Mevsim takvimindeki gün; 0 ilk ilkbaharın başı. */
    public synchronized double calendar() { return time - calendarStart; }

    /** Ekinin bir sonraki aşaması bugünden "days" gün sonra. */
    public synchronized void schedule(int x, int y, int z, double days) { bushes.put(new Pos(x, y, z), time + days); }

    /** Süresi gelen işi öteler; uzak kalınan günler kaybolmasın diye eski süreden sayılır. */
    public synchronized void postpone(int x, int y, int z, double days) {
        Pos p = new Pos(x, y, z);
        Double due = bushes.get(p);
        bushes.put(p, (due == null ? time : due) + days);
    }

    public synchronized void advance(double days) { time += days; }

    public synchronized void skipTo(float hour) { time = DayCycle.next(time, hour); }

    public synchronized Stack[] chest(int x, int y, int z) {
        return chests.computeIfAbsent(new Pos(x, y, z), k -> new Stack[CHEST_SIZE]);
    }

    /** Sandık boşsa kaydını siler ve true döner. */
    public synchronized boolean removeChest(int x, int y, int z) {
        Stack[] c = chests.get(new Pos(x, y, z));
        if (c != null) for (Stack s : c) if (s != null) return false;
        chests.remove(new Pos(x, y, z));
        return true;
    }

    public synchronized void player(double x, double y, double z, float yaw, float pitch) {
        this.x = x; this.y = y; this.z = z;
        this.yaw = yaw; this.pitch = pitch;
        hasPlayer = true;
    }

    public synchronized void edit(int cx, int cy, int cz, int index, byte block) {
        edits.computeIfAbsent(new Pos(cx, cy, cz), k -> new HashMap<>()).put(index, block);
        int x = cx * 16 + (index & 15), y = cy * 16 + (index >> 8), z = cz * 16 + (index >> 4 & 15);
        synchronized (columns) {
            columns.computeIfAbsent((long) x << 32 | z & 0xFFFFFFFFL, k -> new java.util.TreeMap<>()).put(y, block);
        }
    }

    /** Üretilen chunk'a oyuncunun değişikliklerini uygular. */
    public synchronized byte[] apply(int cx, int cy, int cz, byte[] blocks) {
        HashMap<Integer, Byte> map = edits.get(new Pos(cx, cy, cz));
        if (map == null) return blocks;
        byte[] copy = blocks.clone();
        for (Map.Entry<Integer, Byte> e : map.entrySet()) copy[e.getKey()] = e.getValue();
        return copy;
    }

    private static void writeStacks(DataOutputStream out, Stack... stacks) throws IOException {
        out.writeInt(stacks.length);
        for (Stack s : stacks) {
            out.writeInt(s == null ? 0 : s.id);
            if (s == null) continue;
            out.writeInt(s.count);
            out.writeInt(s.damage);
        }
    }

    private static void readStacks(DataInputStream in, Stack[] into, int version) throws IOException {
        int n = in.readInt();
        for (int i = 0; i < n; i++) {
            int id = in.readInt();
            // v5'te iki yeni blok eklendi; eski eşya kimlikleri (20 ve üstü) iki kaydı.
            if (version < 5 && id >= 20) id += 2;
            // v6'da üç blok daha.
            if (version < 6 && id >= 22) id += 3;
            // v7'de altı blok daha.
            if (version < 7 && id >= 25) id += 6;
            // v8: tarla ve ekin blokları.
            if (version < 8 && id >= 31) id += 9;
            Stack s = id == 0 ? null : new Stack(id, in.readInt(), in.readInt());
            if (i < into.length && id < Items.COUNT) into[i] = s;
        }
    }

    public synchronized void write(File file) throws IOException {
        File temp = new File(file.getPath() + ".tmp");
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(temp)))) {
            out.writeInt(8);
            out.writeBoolean(hasPlayer);
            out.writeDouble(x); out.writeDouble(y); out.writeDouble(z);
            out.writeFloat(yaw); out.writeFloat(pitch);
            out.writeDouble(time);
            out.writeDouble(calendarStart);
            out.writeFloat(vitals.health); out.writeFloat(vitals.hunger);
            writeStacks(out, inventory.slots);
            writeStacks(out, inventory.bags);
            writeStacks(out, inventory.grid);
            writeStacks(out, inventory.held);
            out.writeInt(chests.size());
            for (Map.Entry<Pos, Stack[]> c : chests.entrySet()) {
                out.writeInt(c.getKey().x); out.writeInt(c.getKey().y); out.writeInt(c.getKey().z);
                writeStacks(out, c.getValue());
            }
            out.writeInt(edits.size());
            for (Map.Entry<Pos, HashMap<Integer, Byte>> c : edits.entrySet()) {
                out.writeInt(c.getKey().x); out.writeInt(c.getKey().y); out.writeInt(c.getKey().z);
                out.writeInt(c.getValue().size());
                for (Map.Entry<Integer, Byte> e : c.getValue().entrySet()) {
                    out.writeShort(e.getKey());
                    out.writeByte(e.getValue());
                }
            }
            out.writeInt(bushes.size());
            for (Map.Entry<Pos, Double> b : bushes.entrySet()) {
                out.writeInt(b.getKey().x); out.writeInt(b.getKey().y); out.writeInt(b.getKey().z);
                out.writeDouble(b.getValue());
            }
            out.writeInt(works.size());
            for (Map.Entry<Pos, Work> w : works.entrySet()) {
                out.writeInt(w.getKey().x); out.writeInt(w.getKey().y); out.writeInt(w.getKey().z);
                out.writeBoolean(w.getValue().clay);
                out.writeByte(w.getValue().material);
                out.writeByte(w.getValue().kind);
                for (long layer : w.getValue().layers) out.writeLong(layer);
            }
        }
        if (!temp.renameTo(file)) throw new IOException("rename");
    }

    /** Eski sayaçlı envanteri slotlara taşır; 9 slota sığmazsa sepet hediye edilir. */
    private void migrate(int[] counts, int[] wear) {
        for (int old = 1; old < counts.length && old < 27; old++) {
            // Eski kimlikler: 0..17 blok, 18 çubuk, 19..26 alet.
            int id = old < 18 ? old : old == 18 ? Items.STICK : Items.FIRST_TOOL + old - 19;
            int left = counts[old], damage = wear[old];
            while (left > 0) {
                left = inventory.add(id, left);
                if (Items.isTool(id) && damage > 0)
                    for (Stack s : inventory.slots)
                        if (s != null && s.id == id) {
                            s.damage = damage;
                            damage = 0;
                            break;
                        }
                if (left == 0) break;
                int bag = 0;
                while (bag < Inventory.BAGS && inventory.bags[bag] != null) bag++;
                if (bag == Inventory.BAGS) break;
                inventory.bags[bag] = new Stack(Items.BASKET, 1, 0);
            }
        }
    }

    /** Dosya yoksa ya da bozuksa boş kayıt döner; bozuk dosya yedeklenir. */
    public static SaveData load(File file) {
        SaveData s = new SaveData();
        if (!file.exists()) return s;
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(file)))) {
            int version = in.readInt();
            if (version < 1 || version > 8) throw new IOException("version");
            s.hasPlayer = in.readBoolean();
            s.x = in.readDouble(); s.y = in.readDouble(); s.z = in.readDouble();
            s.yaw = in.readFloat(); s.pitch = in.readFloat();
            if (version >= 4) s.time = in.readDouble();
            // Eski dünyalar ilkbaharın başından devam eder.
            s.calendarStart = version >= 8 ? in.readDouble() : Math.floor(s.time);
            if (version >= 5) {
                s.vitals.health = in.readFloat();
                s.vitals.hunger = in.readFloat();
            }
            if (version < 3) {
                int n = in.readInt();
                if (n < 0 || n > 1000) throw new IOException("items");
                int[] counts = new int[n], wear = new int[n];
                for (int i = 0; i < n; i++) counts[i] = in.readInt();
                for (int i = 0; version == 2 && i < n; i++) wear[i] = in.readInt();
                s.migrate(counts, wear);
            } else {
                readStacks(in, s.inventory.slots, version);
                readStacks(in, s.inventory.bags, version);
                readStacks(in, s.inventory.grid, version);
                Stack[] held = new Stack[1];
                readStacks(in, held, version);
                s.inventory.held = held[0];
                for (int c = in.readInt(); c > 0; c--)
                    readStacks(in, s.chest(in.readInt(), in.readInt(), in.readInt()), version);
            }
            for (int c = in.readInt(); c > 0; c--) {
                int cx = in.readInt(), cy = in.readInt(), cz = in.readInt();
                for (int e = in.readInt(); e > 0; e--) s.edit(cx, cy, cz, in.readShort(), in.readByte());
            }
            if (version >= 5)
                for (int c = in.readInt(); c > 0; c--)
                    s.bushes.put(new Pos(in.readInt(), in.readInt(), in.readInt()), in.readDouble());
            if (version >= 7)
                for (int c = in.readInt(); c > 0; c--) {
                    Pos p = new Pos(in.readInt(), in.readInt(), in.readInt());
                    Work w = new Work(in.readBoolean(), in.readByte(), in.readByte());
                    for (int i = 0; i < w.layers.length; i++) w.layers[i] = in.readLong();
                    s.works.put(p, w);
                }
            return s;
        } catch (IOException e) {
            file.renameTo(new File(file.getPath() + ".bozuk"));
            return new SaveData();
        }
    }
}
