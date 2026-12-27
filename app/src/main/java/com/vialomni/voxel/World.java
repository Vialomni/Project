package com.vialomni.voxel;

import android.opengl.GLES30;
import com.vialomni.voxel.core.Blocks;
import com.vialomni.voxel.core.Light;
import com.vialomni.voxel.core.Mesher;
import com.vialomni.voxel.core.SaveData;
import com.vialomni.voxel.core.Sky;
import com.vialomni.voxel.core.Visibility;
import com.vialomni.voxel.core.WorldGen;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Chunk yaşam döngüsü. Harita yalnızca GL iş parçacığında değişir;
 * üretim ve mesh işleri arka planda yapılıp sonuçlar kuyruğa bırakılır.
 */
final class World {
    private static final int VERTICAL = 4, MAX_PENDING = 12, UPLOADS_PER_FRAME = 6;

    private static final class Chunk {
        final int cx, cy, cz;
        byte[] blocks;          // hava chunk'larında paylaşılan boş dizi
        boolean meshing, meshed;
        boolean emits;          // içinde ışık kaynağı var
        long visibility = Visibility.ALL;
        int vao, vbo, quads, seen, version;

        Chunk(int cx, int cy, int cz) { this.cx = cx; this.cy = cy; this.cz = cz; }
    }

    private static final class Result {
        Chunk chunk;
        byte[] blocks, mesh;
        long visibility;
        int version;
    }

    private static final byte[] EMPTY = new byte[4096];

    private final WorldGen gen;
    private final HashMap<Long, Chunk> chunks = new HashMap<>();
    private final ConcurrentLinkedQueue<Result> done = new ConcurrentLinkedQueue<>();
    private final ExecutorService workers = Executors.newFixedThreadPool(
            Math.max(1, Math.min(3, Runtime.getRuntime().availableProcessors() - 2)), task -> {
                Thread t = new Thread(() -> {
                    android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                    task.run();
                });
                t.setDaemon(true);
                return t;
            });
    private final ThreadLocal<Mesher> mesher = ThreadLocal.withInitial(Mesher::new);

    private int[][] offsets = new int[0][];
    private int offsetRadius, indexBuffer, pending, frame;
    int drawn, quads;

    private final SaveData save;

    World(WorldGen gen, SaveData save) {
        this.gen = gen;
        this.save = save;
        this.sky = new Sky(gen, save);
    }

    private final Sky sky;

    /** Oyuncunun sütununda gökyüzünü kapatan en üst blok. */
    int top(int x, int z) { return sky.top(x, z); }

    /** GL bağlamı yenilendiğinde eski tamponlar geçersizdir. */
    void reset(int indexBuffer) {
        this.indexBuffer = indexBuffer;
        chunks.clear();
        done.clear();
        pending = 0;
    }

    private static long key(int x, int y, int z) {
        return (x & 0x1FFFFFL) << 42 | (y & 0x1FFFFFL) << 21 | (z & 0x1FFFFFL);
    }

    private static int cell(double v) { return (int) Math.floor(v / 16); }

    void update(double px, double py, double pz, int radius) {
        int cx = cell(px), cy = cell(py), cz = cell(pz);
        upload();
        if (radius != offsetRadius) buildOffsets(radius);
        if (++frame % 30 == 0) unload(cx, cy, cz, radius);
        for (int[] o : offsets) {
            if (pending >= MAX_PENDING) break;
            int x = cx + o[0], y = cy + o[1], z = cz + o[2];
            Chunk c = chunks.get(key(x, y, z));
            if (c == null) {
                generate(x, y, z);
                continue;
            }
            boolean edge = Math.abs(o[0]) > radius || Math.abs(o[2]) > radius || Math.abs(o[1]) > VERTICAL;
            if (!edge && c.blocks != null && !c.meshed && !c.meshing) mesh(c);
        }
    }

    /** Yakından uzağa sıralı yükleme listesi; dıştaki bir sıra yalnızca komşu verisi içindir. */
    private void buildOffsets(int radius) {
        List<int[]> list = new ArrayList<>();
        int r = radius + 1;
        for (int x = -r; x <= r; x++)
            for (int z = -r; z <= r; z++)
                if (x * x + z * z <= (r + 0.5) * (r + 0.5) + r)
                    for (int y = -VERTICAL - 1; y <= VERTICAL + 1; y++) list.add(new int[]{x, y, z});
        Collections.sort(list, (a, b) -> Integer.compare(
                a[0] * a[0] + a[1] * a[1] * 2 + a[2] * a[2], b[0] * b[0] + b[1] * b[1] * 2 + b[2] * b[2]));
        offsets = list.toArray(new int[0][]);
        offsetRadius = radius;
    }

    private void generate(int x, int y, int z) {
        Chunk c = new Chunk(x, y, z);
        chunks.put(key(x, y, z), c);
        pending++;
        workers.execute(() -> {
            Result r = new Result();
            r.chunk = c;
            byte[] b = new byte[4096];
            gen.generate(x, y, z, b);
            r.blocks = Arrays.equals(b, EMPTY) ? EMPTY : b;
            done.add(r);
        });
    }

    private void mesh(Chunk c) {
        // Tümü hava olan chunk'ın mesh'i yoktur.
        if (c.blocks == EMPTY) {
            c.meshed = true;
            return;
        }
        byte[] volume = volume(c);
        if (volume == null) return;
        byte[][] near = near(c);
        boolean emitters = emitters(c);
        c.meshing = true;
        pending++;
        byte[] blocks = c.blocks;
        int version = c.version;
        workers.execute(() -> {
            Result r = new Result();
            r.chunk = c;
            r.version = version;
            r.mesh = mesher.get().build(volume, light(c, near, emitters));
            r.visibility = Visibility.compute(blocks);
            done.add(r);
        });
    }

    /** 27 chunk'ın blokları. volume() başarılı olduktan sonra çağrılır. */
    private byte[][] near(Chunk c) {
        byte[][] near = new byte[27][];
        for (int i = 0; i < 27; i++)
            near[i] = chunks.get(key(c.cx + i % 3 - 1, c.cy + i / 9 - 1, c.cz + i / 3 % 3 - 1)).blocks;
        return near;
    }

    private boolean emitters(Chunk c) {
        for (int i = 0; i < 27; i++)
            if (chunks.get(key(c.cx + i % 3 - 1, c.cy + i / 9 - 1, c.cz + i / 3 % 3 - 1)).emits) return true;
        return false;
    }

    private byte[] light(Chunk c, byte[][] near, boolean emitters) {
        int[] tops = new int[Light.S * Light.S];
        sky.fill(c.cx * 16 - 15, c.cz * 16 - 15, Light.S, tops);
        return Light.compute(near, tops, c.cy * 16, emitters);
    }

    /** Chunk ve çevresi; komşulardan biri hazır değilse null. */
    private byte[] volume(Chunk c) {
        Chunk[] near = new Chunk[27];
        for (int i = 0; i < 27; i++) {
            Chunk n = chunks.get(key(c.cx + i % 3 - 1, c.cy + i / 9 - 1, c.cz + i / 3 % 3 - 1));
            if (n == null || n.blocks == null) {
                // Köşe komşuları yarıçap dışında kalabilir; eksik olanı iste.
                if (n == null) generate(c.cx + i % 3 - 1, c.cy + i / 9 - 1, c.cz + i / 3 % 3 - 1);
                return null;
            }
            near[i] = n;
        }
        byte[] volume = new byte[Mesher.P * Mesher.P * Mesher.P];
        for (int y = -1; y <= 16; y++)
            for (int z = -1; z <= 16; z++) {
                int row = 9 * ((y + 16) >> 4) + 3 * ((z + 16) >> 4);
                int from = (z & 15) << 4 | (y & 15) << 8;
                int to = Mesher.index(-1, y, z);
                volume[to] = near[row].blocks[from + 15];
                System.arraycopy(near[row + 1].blocks, from, volume, to + 1, 16);
                volume[to + 17] = near[row + 2].blocks[from];
            }
        return volume;
    }

    private void upload() {
        int uploads = 0;
        Result r;
        while (uploads < UPLOADS_PER_FRAME && (r = done.poll()) != null) {
            Chunk c = r.chunk;
            if (chunks.get(key(c.cx, c.cy, c.cz)) != c) {
                // Sayaç yalnızca hâlâ geçerli sıfırlamaya ait işler için düşer.
                pending = Math.max(0, pending - 1);
                continue;
            }
            pending = Math.max(0, pending - 1);
            if (r.mesh == null) {
                c.blocks = save.apply(c.cx, c.cy, c.cz, r.blocks);
                // Üretilen arazide ışık kaynağı yoktur; yalnızca oyuncu değişiklikleri taranır.
                c.emits = c.blocks != r.blocks && Light.emits(c.blocks);
                continue;
            }
            c.meshing = false;
            // Mesh hazırlanırken blok değiştiyse sonuç eskidir.
            if (r.version != c.version) continue;
            if (store(c, r.mesh, r.visibility)) uploads++;
        }
    }

    private void free(Chunk c) {
        if (c.vao != 0) {
            GLES30.glDeleteVertexArrays(1, new int[]{c.vao}, 0);
            GLES30.glDeleteBuffers(1, new int[]{c.vbo}, 0);
            c.vao = c.vbo = 0;
        }
    }

    private boolean store(Chunk c, byte[] mesh, long visibility) {
            free(c);
            c.meshed = true;
            c.visibility = visibility;
            c.quads = Math.min(mesh.length / 32, 12288);
            if (c.quads == 0) return false;
            ByteBuffer data = ByteBuffer.allocateDirect(mesh.length).order(ByteOrder.nativeOrder());
            data.put(mesh).position(0);
            int[] id = new int[1];
            GLES30.glGenVertexArrays(1, id, 0);
            c.vao = id[0];
            GLES30.glGenBuffers(1, id, 0);
            c.vbo = id[0];
            GLES30.glBindVertexArray(c.vao);
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, c.vbo);
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, mesh.length, data, GLES30.GL_STATIC_DRAW);
            GLES30.glEnableVertexAttribArray(0);
            GLES30.glVertexAttribPointer(0, 4, GLES30.GL_UNSIGNED_BYTE, false, 8, 0);
            GLES30.glEnableVertexAttribArray(1);
            GLES30.glVertexAttribPointer(1, 4, GLES30.GL_UNSIGNED_BYTE, false, 8, 4);
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, indexBuffer);
            GLES30.glBindVertexArray(0);
            return true;
    }

    /** Yüklü olmayan yer için -1. */
    int get(int x, int y, int z) {
        Chunk c = chunks.get(key(x >> 4, y >> 4, z >> 4));
        if (c == null || c.blocks == null) return -1;
        return c.blocks[(x & 15) | (z & 15) << 4 | (y & 15) << 8];
    }

    void set(int x, int y, int z, byte block) {
        setAll(Collections.singletonList(new int[]{x, y, z}), block);
    }

    /** Çok sayıda blok değişse de her chunk yalnızca bir kez yeniden kurulur. */
    void setAll(List<int[]> cells, byte block) {
        HashSet<Chunk> dirty = new HashSet<>(), relight = new HashSet<>();
        for (int[] p : cells) {
            int x = p[0], y = p[1], z = p[2];
            Chunk c = chunks.get(key(x >> 4, y >> 4, z >> 4));
            if (c == null || c.blocks == null) continue;
            int index = (x & 15) | (z & 15) << 4 | (y & 15) << 8;
            // Arka plan işleri eski diziyi okuyor olabilir, bu yüzden kopyası değiştirilir.
            byte[] copy = c.blocks.clone();
            copy[index] = block;
            c.blocks = copy;
            c.emits = Light.emits(copy);
            int before = sky.top(x, z);
            save.edit(c.cx, c.cy, c.cz, index, block);
            sky.update(x, z);
            // Işık 15 blok öteye taşar; komşular yeniden aydınlatılır.
            for (int i = 0; i < 27; i++) {
                Chunk n = chunks.get(key(c.cx + i % 3 - 1, c.cy + i / 9 - 1, c.cz + i / 3 % 3 - 1));
                if (n != null) relight.add(n);
            }
            // Gökyüzü açıldı ya da kapandıysa alttaki chunk'lar da değişir.
            if (sky.top(x, z) != before)
                for (int dy = 2; dy <= VERTICAL * 2; dy++)
                    for (int i = 0; i < 9; i++) {
                        Chunk n = chunks.get(key(c.cx + i % 3 - 1, c.cy - dy, c.cz + i / 3 - 1));
                        if (n != null) relight.add(n);
                    }
            // Sınırdaki bir blok komşu chunk'ların yüzlerini ve gölgesini de etkiler.
            for (int dx = (x & 15) == 0 ? -1 : 0; dx <= ((x & 15) == 15 ? 1 : 0); dx++)
                for (int dy = (y & 15) == 0 ? -1 : 0; dy <= ((y & 15) == 15 ? 1 : 0); dy++)
                    for (int dz = (z & 15) == 0 ? -1 : 0; dz <= ((z & 15) == 15 ? 1 : 0); dz++) {
                        Chunk n = chunks.get(key(c.cx + dx, c.cy + dy, c.cz + dz));
                        if (n != null) dirty.add(n);
                    }
        }
        for (Chunk c : dirty) remesh(c);
        // Kalan chunk'lar arka planda yeniden kurulur; o sırada eski görüntü çizilir.
        for (Chunk c : relight)
            if (!dirty.contains(c) && (c.meshed || c.meshing)) {
                c.version++;
                c.meshed = false;
            }
    }

    /** Değişen chunk beklemeden yeniden kurulur, böylece delik ya da gecikme görünmez. */
    private void remesh(Chunk c) {
        if (c == null || c.blocks == null) return;
        c.version++;
        // Henüz hiç çizilmemiş chunk arka planda kurulur; görünen chunk hemen güncellenir.
        if (!c.meshed && c.vao == 0) return;
        byte[] volume = volume(c);
        if (volume == null) {
            c.meshed = false;
            return;
        }
        store(c, mesher.get().build(volume, light(c, near(c), emitters(c))), Visibility.compute(c.blocks));
    }

    private void unload(int cx, int cy, int cz, int radius) {
        for (Iterator<Chunk> it = chunks.values().iterator(); it.hasNext(); ) {
            Chunk c = it.next();
            if (Math.abs(c.cx - cx) > radius + 3 || Math.abs(c.cz - cz) > radius + 3
                    || Math.abs(c.cy - cy) > VERTICAL + 3) {
                free(c);
                it.remove();
            }
        }
    }

    private static final class Node {
        final Chunk chunk;
        final int entry, directions;

        Node(Chunk chunk, int entry, int directions) {
            this.chunk = chunk;
            this.entry = entry;
            this.directions = directions;
        }
    }

    private final ArrayList<Node> queue = new ArrayList<>();
    private final float[][] planes = new float[6][4];

    /**
     * Kameradan başlayan genişlik öncelikli tarama: görüş dışındaki ve arkası
     * görünmeyen (kapalı mağara, yer altı) chunk'lar hiç çizilmez.
     * Tarama sırası yakından uzağa olduğu için fazla piksel boyaması da azalır.
     */
    void draw(double px, double py, double pz, float[] m, int uOffset) {
        frustum(m);
        drawn = 0;
        quads = 0;
        int cx = cell(px), cy = cell(py), cz = cell(pz);
        Chunk start = chunks.get(key(cx, cy, cz));
        if (start == null) return;
        queue.clear();
        queue.add(new Node(start, -1, 0));
        start.seen = frame;
        for (int head = 0; head < queue.size(); head++) {
            Node node = queue.get(head);
            Chunk c = node.chunk;
            if (c.quads > 0 && c.vao != 0) {
                GLES30.glUniform3f(uOffset, (float) (c.cx * 16 - px), (float) (c.cy * 16 - py),
                        (float) (c.cz * 16 - pz));
                GLES30.glBindVertexArray(c.vao);
                GLES30.glDrawElements(GLES30.GL_TRIANGLES, c.quads * 6, GLES30.GL_UNSIGNED_SHORT, 0);
                drawn++;
                quads += c.quads;
            }
            for (int f = 0; f < 6; f++) {
                if ((node.directions & 1 << (f ^ 1)) != 0) continue;
                if (node.entry >= 0 && !Visibility.connected(c.visibility, node.entry, f)) continue;
                int step = (f & 1) == 0 ? -1 : 1, axis = f >> 1;
                int x = c.cx + (axis == 0 ? step : 0), y = c.cy + (axis == 1 ? step : 0),
                        z = c.cz + (axis == 2 ? step : 0);
                if (Math.abs(x - cx) > offsetRadius || Math.abs(z - cz) > offsetRadius
                        || Math.abs(y - cy) > VERTICAL) continue;
                Chunk n = chunks.get(key(x, y, z));
                if (n == null || n.seen == frame) continue;
                if (!visible((float) (x * 16 - px), (float) (y * 16 - py), (float) (z * 16 - pz))) continue;
                n.seen = frame;
                queue.add(new Node(n, f ^ 1, node.directions | 1 << f));
            }
        }
        GLES30.glBindVertexArray(0);
    }

    private void frustum(float[] m) {
        for (int i = 0; i < 6; i++) {
            int row = i / 2;
            float sign = i % 2 == 0 ? 1 : -1;
            for (int k = 0; k < 4; k++) planes[i][k] = m[k * 4 + 3] + sign * m[k * 4 + row];
        }
    }

    private boolean visible(float x, float y, float z) {
        for (float[] p : planes) {
            if (p[0] * (p[0] > 0 ? x + 16 : x) + p[1] * (p[1] > 0 ? y + 16 : y)
                    + p[2] * (p[2] > 0 ? z + 16 : z) + p[3] < 0) return false;
        }
        return true;
    }
}
