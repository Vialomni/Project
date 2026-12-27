package com.vialomni.voxel;

import android.opengl.GLES30;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import com.vialomni.voxel.core.Blocks;
import com.vialomni.voxel.core.DayCycle;
import com.vialomni.voxel.core.Farming;
import com.vialomni.voxel.core.Season;
import com.vialomni.voxel.core.Textures;
import com.vialomni.voxel.core.Player;
import com.vialomni.voxel.core.SaveData;
import com.vialomni.voxel.core.Stack;
import com.vialomni.voxel.core.Vitals;
import com.vialomni.voxel.core.Animal;
import com.vialomni.voxel.core.Work;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;
import android.util.Log;
import java.io.File;
import java.io.IOException;
import java.nio.FloatBuffer;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import com.vialomni.voxel.core.Inventory;
import com.vialomni.voxel.core.Items;
import com.vialomni.voxel.core.Rules;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Random;
import com.vialomni.voxel.core.WorldGen;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

final class Renderer implements GLSurfaceView.Renderer {
    private static final String VERTEX =
            "#version 300 es\n"
            + "layout(location=0) in vec4 aPos;\n"
            + "layout(location=1) in vec4 aTex;\n"
            + "uniform mat4 uMatrix;\n"
            + "uniform vec3 uOffset;\n"
            + "out vec3 vTex;\n"
            + "out float vLight;\n"
            + "out float vDist;\n"
            + "out float vBlock;\n"
            + "out float vSky;\n"
            + "flat out int vPlant;\n"
            + "out float vNear;\n"
            + "void main() {\n"
            + "  vec3 p = aPos.xyz / 8.0 + uOffset;\n"
            + "  gl_Position = uMatrix * vec4(p, 1.0);\n"
            + "  vTex = vec3(aTex.xy / 8.0, aTex.z);\n"
            + "  vLight = aPos.w / 255.0;\n"
            + "  vDist = length(p.xz);\n"
            + "  float sun = floor(aTex.w / 16.0);\n"
            + "  vSky = sun / 15.0;\n"
            + "  vBlock = (aTex.w - sun * 16.0) / 15.0;\n"
            + "  vNear = length(p);\n"
            + "  int layer = int(aTex.z + 0.5);\n"
            + "  vPlant = layer == " + Blocks.GRASS + " || layer == " + Blocks.TEX_GRASS_SIDE
            + " || layer == " + Blocks.TALL_GRASS + " ? 1 : layer == " + Blocks.LEAVES
            + " || layer == " + Blocks.BERRY_BUSH + " || layer == " + Blocks.BUSH + " ? 2 : 0;\n"
            + "}\n";
    private static final String FRAGMENT =
            "#version 300 es\n"
            + "precision mediump float;\n"
            + "precision mediump sampler2DArray;\n"
            + "uniform sampler2DArray uTex;\n"
            + "uniform float uFar;\n"
            + "uniform vec3 uSky;\n"
            + "uniform vec3 uLight;\n"
            + "uniform float uHeld;\n"
            + "in float vBlock;\n"
            + "in float vSky;\n"
            + "flat in int vPlant;\n"
            + "uniform vec4 uGrass;\n"
            + "uniform vec4 uLeaf;\n"
            + "in float vNear;\n"
            + "in vec3 vTex;\n"
            + "in float vLight;\n"
            + "in float vDist;\n"
            + "out vec4 color;\n"
            + "void main() {\n"
            + "  vec4 t = texture(uTex, vec3(vTex.xy, floor(vTex.z + 0.5)));\n"
            + "  if (t.a < 0.4) discard;\n"
            + "  float glow = max(vBlock, uHeld * clamp(1.0 - vNear / 11.0, 0.0, 1.0));\n"
            + "  vec3 sun = uLight * (vSky * (0.3 + 0.7 * vSky));\n"
            + "  vec3 lamp = vec3(1.0, 0.82, 0.58) * (glow * (0.5 + 0.5 * glow));\n"
            + "  vec3 base = t.rgb;\n"
            // Yalnızca yeşil pikseller mevsime göre boyanır; toprak ve meyve aynı kalır.
            + "  if (vPlant > 0 && t.g > t.r) {\n"
            + "    vec4 s = vPlant == 1 ? uGrass : uLeaf;\n"
            + "    base = mix(base, s.rgb * clamp(t.g * 1.7, 0.6, 1.25), s.a);\n"
            + "  }\n"
            + "  vec3 c = base * vLight * max(sun + lamp * (1.0 - min(sun, vec3(1.0))), vec3(0.025));\n"
            + "  float fog = clamp((vDist - uFar * 0.7) / (uFar * 0.3), 0.0, 1.0);\n"
            + "  color = vec4(mix(c, uSky * vSky, fog), 1.0);\n"
            + "}\n";
    private static final long SEED = 2026;
    private static final int POT_SIZE = 8;
    private static final float COOK_SECONDS = 4;

    volatile float moveX, moveZ;
    volatile boolean jump, down, breaking, flying;
    final AtomicBoolean place = new AtomicBoolean();
    volatile int selected;          // hotbar slot numarası
    volatile String action = "KOY";
    volatile String notice = "";
    volatile float hurt;            // hasar sonrası kırmızı yanıp sönme süresi
    volatile String formAction = "";        // "Yont" / "Çömlek" ya da boş
    final AtomicInteger form = new AtomicInteger(-1);
    final AtomicReference<float[]> tap = new AtomicReference<>();
    final AtomicBoolean summon = new AtomicBoolean();
    private final ArrayList<Animal> animals = new ArrayList<>();
    private final Boxes boxes = new Boxes();
    private Animal prey;
    private float attackWait, spawnWait, cooking;
    private long cookKey;
    private boolean aimsChest;
    private float noticeTime, bushWait;
    private double lastGame = -1;
    final AtomicReference<int[]> openChest = new AtomicReference<>();
    volatile float progress;
    volatile boolean underwater;
    volatile String hint = "";
    private final Random random = new Random();
    volatile int radius = 4;
    volatile int timeSpeed = 1;     // geçici test paneli
    private final float[] sky = new float[3], light = new float[3];
    private FloatBuffer disc;
    private int uSky, uLight, uHeld, uGrass, uLeaf, lineColor;
    private final float[] grassTint = new float[4], leafTint = new float[4];
    volatile String status = "Dünya hazırlanıyor...", position = "";
    private volatile float yaw = 0.7f, pitch = -0.35f;

    final SaveData save;
    private final World world;
    private final Player player = new Player();
    private final int[] target = new int[6];
    private boolean targeting;
    private float breakTime, placeWait;
    private long breakKey, saveTime;
    private int lineProgram, lineMatrix, lineOffset;
    private FloatBuffer cube;
    private final float[] projection = new float[16], view = new float[16], matrix = new float[16];
    private float aspect = 1;
    private int program, uMatrix, uOffset, uFar;
    private long lastTime, statTime;
    private int frames;

    private final File file;

    Renderer(File file) {
        this.file = file;
        save = SaveData.load(file);
        world = new World(new WorldGen(SEED), save);
        if (save.hasPlayer) {
            player.x = save.x;
            player.y = save.y;
            player.z = save.z;
            yaw = save.yaw;
            pitch = save.pitch;
        } else {
            spawn();
        }
    }

    void persist() {
        try {
            save.write(file);
        } catch (IOException e) {
            Log.e("TasDevri", "Kayıt yazılamadı", e);
        }
    }

    synchronized void look(float dx, float dy, int width) {
        float k = 4f / width;
        yaw -= dx * k;
        pitch = Math.max(-1.55f, Math.min(1.55f, pitch - dy * k));
    }

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        program = GLES30.glCreateProgram();
        GLES30.glAttachShader(program, shader(GLES30.GL_VERTEX_SHADER, VERTEX));
        GLES30.glAttachShader(program, shader(GLES30.GL_FRAGMENT_SHADER, FRAGMENT));
        GLES30.glLinkProgram(program);
        uMatrix = GLES30.glGetUniformLocation(program, "uMatrix");
        uOffset = GLES30.glGetUniformLocation(program, "uOffset");
        uFar = GLES30.glGetUniformLocation(program, "uFar");
        uSky = GLES30.glGetUniformLocation(program, "uSky");
        uLight = GLES30.glGetUniformLocation(program, "uLight");
        uHeld = GLES30.glGetUniformLocation(program, "uHeld");
        uGrass = GLES30.glGetUniformLocation(program, "uGrass");
        uLeaf = GLES30.glGetUniformLocation(program, "uLeaf");
        textures();
        // Bütün chunk'lar aynı indeks tamponunu kullanır.
        int quads = 12288;
        ShortBuffer data = ByteBuffer.allocateDirect(quads * 12).order(ByteOrder.nativeOrder()).asShortBuffer();
        for (int q = 0; q < quads; q++) {
            int v = q * 4;
            data.put((short) v).put((short) (v + 1)).put((short) (v + 2))
                    .put((short) v).put((short) (v + 2)).put((short) (v + 3));
        }
        data.position(0);
        int[] id = new int[1];
        GLES30.glGenBuffers(1, id, 0);
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, id[0]);
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, quads * 12, data, GLES30.GL_STATIC_DRAW);
        world.reset(id[0]);
        lines();
        boxes.create();
    }

    private void lines() {
        lineProgram = GLES30.glCreateProgram();
        GLES30.glAttachShader(lineProgram, shader(GLES30.GL_VERTEX_SHADER,
                "#version 300 es\nlayout(location=0) in vec3 aPos;\nuniform mat4 uMatrix;\nuniform vec3 uOffset;\n"
                + "void main() { gl_Position = uMatrix * vec4(aPos + uOffset, 1.0); }\n"));
        GLES30.glAttachShader(lineProgram, shader(GLES30.GL_FRAGMENT_SHADER,
                "#version 300 es\nprecision mediump float;\nuniform vec3 uColor;\nout vec4 color;\n"
                + "void main() { color = vec4(uColor, 1.0); }\n"));
        GLES30.glLinkProgram(lineProgram);
        lineMatrix = GLES30.glGetUniformLocation(lineProgram, "uMatrix");
        lineOffset = GLES30.glGetUniformLocation(lineProgram, "uOffset");
        lineColor = GLES30.glGetUniformLocation(lineProgram, "uColor");
        disc = ByteBuffer.allocateDirect(18 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        // Seçili bloğun 12 kenarı, bloktan çok az büyük.
        cube = ByteBuffer.allocateDirect(72 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        for (int axis = 0; axis < 3; axis++)
            for (int corner = 0; corner < 4; corner++)
                for (int end = 0; end < 2; end++) {
                    float[] p = new float[3];
                    p[axis] = end;
                    p[(axis + 1) % 3] = corner & 1;
                    p[(axis + 2) % 3] = corner >> 1;
                    for (float v : p) cube.put(v * 1.004f - 0.002f);
                }
        cube.position(0);
    }

    private void play(float dt, float yawNow, float pitchNow) {
        double sin = Math.sin(yawNow), cos = Math.cos(yawNow);
        double wx = sin * moveZ - cos * moveX, wz = cos * moveZ + sin * moveX;
        player.update(world::get, dt, wx, wz, jump, down, flying);
        underwater = world.get((int) Math.floor(player.x), (int) Math.floor(player.y + Player.EYE),
                (int) Math.floor(player.z)) == Blocks.WATER;

        double cp = Math.cos(pitchNow);
        targeting = Player.raycast(world::get, player.x, player.y + Player.EYE, player.z,
                sin * cp, Math.sin(pitchNow), cos * cp, 5, target);

        findPrey(sin * cp, Math.sin(pitchNow), cos * cp);

        long key = targeting ? target[0] * 73856093L ^ target[1] * 19349663L ^ target[2] * 83492791L : 0;
        if (!breaking || !targeting || key != breakKey) breakTime = 0;
        breakKey = key;
        progress = 0;
        hint = "";
        int aimed = targeting ? world.get(target[0], target[1], target[2]) : Blocks.AIR;
        aimsChest = aimed == Blocks.CHEST;
        synchronized (save) {
            Stack held = save.inventory.slots[selected];
            int id = held == null ? 0 : held.id;
            boolean food = Items.food(id) > 0;
            boolean fire = aimed == Blocks.CAMPFIRE_LIT;
            boolean cook = fire && (id == Items.RAW_MEAT || id == Items.DOUGH);
            boolean till = Items.isHoe(id) && (aimed == Blocks.GRASS || aimed == Blocks.DIRT || aimed == Blocks.TALL_GRASS);
            boolean sow = Farming.planted(id) != 0 && aimed == Blocks.FARMLAND;
            boolean dip = fire && id == Items.STICK;
            boolean stack = aimed == Blocks.RAW_POT && id == Items.DRY_GRASS;
            boolean kindle = aimed == Blocks.CAMPFIRE || aimed == Blocks.KILN;
            boolean open = aimsChest || aimed == Blocks.POT;
            action = open ? "AÇ" : aimed == Blocks.BERRY_BUSH ? "TOPLA" : cook ? "PİŞİR" : dip ? "MEŞALE"
                    : till ? "ÇAPALA" : sow ? "EK" : food ? "YE" : stack ? "ÇUKUR" : kindle ? "YAK" : "KOY";
            formAction = id == Blocks.LOOSE_STONE || id == Blocks.LOOSE_FLINT ? "Yont"
                    : id == Blocks.CLAY ? "Çömlek" : "";
            if (breaking && prey != null) attack();
            else if (breaking && targeting) mine(dt);
            attackWait -= dt;
            if (place.getAndSet(false)) {
                if (open) openChest.set(new int[]{target[0], target[1], target[2],
                        aimsChest ? SaveData.CHEST_SIZE : POT_SIZE});
                else if (aimed == Blocks.BERRY_BUSH) pick();
                else if (cook) {
                    cooking = COOK_SECONDS;
                    cookKey = key;
                } else if (dip) makeTorch();
                else if (till) till();
                else if (sow) sow(id);
                else if (food) eat();
                else if (stack) buildKiln();
                else if (kindle) kindle(held);
                else if (targeting) interact();
            }
            if (cooking > 0) cook(dt, cook && key == cookKey);
            int kind = form.getAndSet(-1);
            if (kind >= 0) startWork(kind);
            float[] at = tap.getAndSet(null);
            if (at != null) tapWork(at[0], at[1], yawNow, pitchNow);
            wildlife(dt);
            live(dt);
        }
        noticeTime -= dt;
        if (noticeTime > 0) hint = notice;
        save.player(player.x, player.y, player.z, yawNow, pitchNow);
    }

    static int shader(int type, String source) {
        int s = GLES30.glCreateShader(type);
        GLES30.glShaderSource(s, source);
        GLES30.glCompileShader(s);
        int[] ok = new int[1];
        GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) throw new RuntimeException(GLES30.glGetShaderInfoLog(s));
        return s;
    }

    private static void textures() {
        int[] id = new int[1];
        GLES30.glGenTextures(1, id, 0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D_ARRAY, id[0]);
        ByteBuffer pixels = ByteBuffer.allocateDirect(16 * 16 * 4 * Blocks.TEX_COUNT);
        for (int layer = 0; layer < Blocks.TEX_COUNT; layer++)
            for (int argb : Textures.make(layer))
                pixels.put((byte) (argb >> 16)).put((byte) (argb >> 8)).put((byte) argb).put((byte) (argb >>> 24));
        pixels.position(0);
        GLES30.glTexImage3D(GLES30.GL_TEXTURE_2D_ARRAY, 0, GLES30.GL_RGBA8, 16, 16, Blocks.TEX_COUNT, 0,
                GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, pixels);
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D_ARRAY);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D_ARRAY, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST_MIPMAP_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D_ARRAY, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST);
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int width, int height) {
        GLES30.glViewport(0, 0, width, height);
        aspect = (float) width / height;
    }

    private void mine(float dt) {
        Inventory inv = save.inventory;
        int x = target[0], y = target[1], z = target[2];
        int block = world.get(x, y, z);
        int slot = selected;
        int item = inv.slots[slot] == null ? Blocks.AIR : inv.slots[slot].id;
        float needed = Rules.breakTime(block, item);
        if (needed < 0) {
            hint = block == Blocks.LOG ? "Odun için balta gerek" : "Kaya için kazma gerek";
            return;
        }
        if (block == Blocks.TALL_GRASS && Items.kind(item) != Items.KNIFE) hint = "Ot toplamak için bıçak gerek";
        breakTime += dt;
        progress = breakTime / needed;
        if (progress < 1) return;
        breakTime = progress = 0;
        targeting = false;
        if (block == Blocks.LOG) {
            if (!inv.fits(new int[][]{{Blocks.LOG, 1}})) {
                hint = "Envanter dolu";
                return;
            }
            if (Rules.wears(block, item)) inv.use(slot);
            fell(x, y, z, item);
            return;
        }
        int above = world.get(x, y + 1, z);
        boolean dropsAbove = above > 0 && Blocks.loose(above);
        if (dropsAbove && above == Blocks.POT && !save.empty(x, y + 1, z)
                || block == Blocks.POT && !save.empty(x, y, z)) {
            hint = "Önce çömleği boşalt";
            return;
        }
        if (block == Blocks.CHEST && !save.empty(x, y, z)) {
            hint = "Önce sandığı boşalt";
            return;
        }
        ArrayList<int[]> all = new ArrayList<>();
        Collections.addAll(all, dropsAt(x, y, z, block, item));
        // Altı boşalan şey de toplanır (ot kaybolur).
        if (dropsAbove) Collections.addAll(all, dropsAt(x, y + 1, z, above, Blocks.AIR));
        if (!inv.fits(all.toArray(new int[0][]))) {
            hint = "Envanter dolu";
            return;
        }
        forget(x, y, z);
        world.set(x, y, z, Blocks.AIR);
        if (dropsAbove) {
            forget(x, y + 1, z);
            world.set(x, y + 1, z, Blocks.AIR);
        }
        if (Rules.wears(block, item)) inv.use(slot);
        for (int[] d : all) inv.add(d[0], d[1]);
    }

    private int[][] dropsAt(int x, int y, int z, int block, int item) {
        Work w = block == Blocks.KNAP ? save.work(x, y, z) : null;
        if (block == Blocks.KNAP)
            return w == null ? new int[0][] : new int[][]{{Items.materialBlock(w.material), 1}};
        return Rules.drops(block, item, random.nextFloat());
    }

    private void forget(int x, int y, int z) {
        save.removeChest(x, y, z);
        save.removeWork(x, y, z);
        save.forgetBush(x, y, z);
    }

    private void attack() {
        if (attackWait > 0) return;
        attackWait = 0.5f;
        Stack s = save.inventory.slots[selected];
        int kind = s == null ? -1 : Items.kind(s.id);
        prey.hit(kind == Items.KNIFE ? 4 : kind == Items.AXE ? 5 : 1);
        if (kind == Items.KNIFE || kind == Items.AXE) save.inventory.use(selected);
        if (prey.health > 0) return;
        animals.remove(prey);
        int left = save.inventory.add(Items.RAW_MEAT, prey.meat());
        say(left > 0 ? "Envanter dolu, et ziyan oldu" : "Çiğ et x" + prey.meat());
        prey = null;
    }

    /** Nişangâhtaki, baktığımız bloktan daha yakın hayvan. */
    private void findPrey(double dx, double dy, double dz) {
        double ex = player.x, ey = player.y + Player.EYE, ez = player.z, best = 3.5;
        if (targeting) {
            double t = Animal.ray(ex, ey, ez, dx, dy, dz, target[0], target[1], target[2],
                    target[0] + 1, target[1] + 1, target[2] + 1);
            // Yerdeki ot hayvanı perdelemesin.
            if (t >= 0 && Blocks.solid(world.get(target[0], target[1], target[2]))) best = Math.min(best, t);
        }
        prey = null;
        for (Animal a : animals) {
            double h = a.half();
            double t = Animal.ray(ex, ey, ez, dx, dy, dz, a.x - h, a.y, a.z - h, a.x + h, a.y + a.height(), a.z + h);
            if (t >= 0 && t < best) {
                best = t;
                prey = a;
            }
        }
    }

    private void wildlife(float dt) {
        for (Animal a : animals) a.update(world::get, dt, random, player.x, player.z);
        if (summon.getAndSet(false))
            for (int i = 0; i < 2; i++)
                animals.add(new Animal(i, player.x + Math.sin(yaw + i * 0.4 - 0.2) * 4, player.y + 1,
                        player.z + Math.cos(yaw + i * 0.4 - 0.2) * 4));
        spawnWait -= dt;
        if (spawnWait > 0) return;
        spawnWait = 3;
        animals.removeIf(a -> Math.hypot(a.x - player.x, a.z - player.z) > 48);
        if (animals.size() >= 6) return;
        double angle = random.nextDouble() * 6.283, far = 14 + random.nextInt(16);
        int x = (int) Math.floor(player.x + Math.sin(angle) * far);
        int z = (int) Math.floor(player.z + Math.cos(angle) * far);
        for (int y = (int) player.y + 10; y > player.y - 12; y--) {
            if (world.get(x, y, z) != Blocks.GRASS) continue;
            int above = world.get(x, y + 1, z);
            if (above == Blocks.AIR || above == Blocks.TALL_GRASS)
                animals.add(new Animal(random.nextInt(2), x + 0.5, y + 1, z + 0.5));
            return;
        }
    }

    private void cook(float dt, boolean stillAiming) {
        if (!stillAiming) {
            cooking = 0;
            return;
        }
        cooking -= dt;
        if (cooking > 0) {
            progress = 1 - cooking / COOK_SECONDS;
            hint = "Pişiyor...";
            return;
        }
        Inventory inv = save.inventory;
        Stack raw = inv.slots[selected];
        if (raw == null) return;
        int id = raw.id;
        inv.take(selected);
        if (inv.add(id == Items.DOUGH ? Items.BREAD : Items.COOKED_MEAT, 1) > 0) {
            inv.add(id, 1);
            say("Envanter dolu");
        }
    }

    private void till() {
        int x = target[0], y = target[1], z = target[2];
        if (world.get(x, y, z) == Blocks.TALL_GRASS) y--;
        int ground = world.get(x, y, z), above = world.get(x, y + 1, z);
        if (ground != Blocks.GRASS && ground != Blocks.DIRT || above != Blocks.AIR && above != Blocks.TALL_GRASS) {
            say("Üstü açık toprağa bak");
            return;
        }
        if (above == Blocks.TALL_GRASS) world.set(x, y + 1, z, Blocks.AIR);
        world.set(x, y, z, Blocks.FARMLAND);
        save.inventory.use(selected);
    }

    private void sow(int seed) {
        int x = target[0], y = target[1] + 1, z = target[2];
        if (world.get(x, y, z) != Blocks.AIR) return;
        int block = Farming.planted(seed);
        save.inventory.take(selected);
        world.set(x, y, z, (byte) block);
        save.schedule(x, y, z, Farming.stageDays(block, Season.of(save.calendar()), watered(x, y - 1, z)));
    }

    /** Tarlanın 4 blok çevresinde aynı seviyede ya da bir altta su var mı? */
    private boolean watered(int x, int y, int z) {
        for (int dx = -4; dx <= 4; dx++)
            for (int dz = -4; dz <= 4; dz++)
                for (int dy = -1; dy <= 0; dy++)
                    if (world.get(x + dx, y + dy, z + dz) == Blocks.WATER) return true;
        return false;
    }

    private void buildKiln() {
        Inventory inv = save.inventory;
        if (inv.count(Items.DRY_GRASS) < 4 || inv.count(Items.STICK) < 4 || inv.count(Blocks.LOG) < 2) {
            say("Gerekli: 4 kuru ot, 4 çubuk, 2 odun");
            return;
        }
        inv.remove(Items.DRY_GRASS, 4);
        inv.remove(Items.STICK, 4);
        inv.remove(Blocks.LOG, 2);
        world.set(target[0], target[1], target[2], Blocks.KILN);
    }

    /** Baktığımız zeminin üstüne yontma taşı ya da kil koyar. */
    private void startWork(int kind) {
        Stack held = save.inventory.slots[selected];
        if (held == null) return;
        boolean clay = held.id == Blocks.CLAY;
        if (!clay && held.id != Blocks.LOOSE_STONE && held.id != Blocks.LOOSE_FLINT) return;
        if (!targeting) {
            say("Koymak için yere bak");
            return;
        }
        boolean onGrass = world.get(target[0], target[1], target[2]) == Blocks.TALL_GRASS;
        int x = target[onGrass ? 0 : 3], y = target[onGrass ? 1 : 4], z = target[onGrass ? 2 : 5];
        int old = world.get(x, y, z);
        if (old != Blocks.AIR && old != Blocks.TALL_GRASS || !Blocks.solid(world.get(x, y - 1, z))) {
            say("Düz bir zeminin üstüne bak");
            return;
        }
        if (clay && save.inventory.count(Blocks.CLAY) < Work.CLAY_COST) {
            say("Çömlek için " + Work.CLAY_COST + " kil gerek");
            return;
        }
        int material = held.id == Blocks.LOOSE_FLINT ? Items.FLINT : Items.STONE;
        if (clay) save.inventory.remove(Blocks.CLAY, Work.CLAY_COST);
        else save.inventory.take(selected);
        save.putWork(x, y, z, new Work(clay, material, kind));
        world.set(x, y, z, clay ? Blocks.CLAYFORM : Blocks.KNAP);
        say(clay ? "Açık işaretlere dokunarak kil ekle" : "Koyu parçalara dokunarak yont");
    }

    /** Ekranda dokunulan noktadan ışın atıp yontma/kil hücresini bulur. */
    private void tapWork(float sx, float sy, float yawNow, float pitchNow) {
        double half = Math.tan(Math.toRadians(aspect < 1 ? 80 : 60) / 2);
        double right = (sx * 2 - 1) * half * aspect, up = (1 - sy * 2) * half;
        double sin = Math.sin(yawNow), cos = Math.cos(yawNow), sp = Math.sin(pitchNow), cp = Math.cos(pitchNow);
        double dx = sin * cp - cos * right - sin * sp * up;
        double dy = sp + cp * up;
        double dz = cos * cp + sin * right - cos * sp * up;
        double ex = player.x, ey = player.y + Player.EYE, ez = player.z;
        double[] best = {4.5};
        int[] hit = new int[5];
        Work[] found = {null};
        save.forEachWork((x, y, z, w) -> {
            int layer = w.layer();
            if (layer < 0) return;
            double t = (y + (layer + 1) / 8.0 - ey) / dy;
            double px = ex + dx * t - x, pz = ez + dz * t - z;
            if (t <= 0 || t >= best[0] || px < 0 || pz < 0 || px >= 1 || pz >= 1) return;
            best[0] = t;
            found[0] = w;
            hit[0] = x; hit[1] = y; hit[2] = z;
            hit[3] = (int) (px * 8); hit[4] = (int) (pz * 8);
        });
        Work w = found[0];
        if (w == null || !w.tap(hit[3], hit[4]) || w.layer() >= 0) return;
        if (w.clay) {
            save.removeWork(hit[0], hit[1], hit[2]);
            world.set(hit[0], hit[1], hit[2], Blocks.RAW_POT);
            say("Ham çömlek hazır. Pişirmek için elinde kuru otla bak.");
        } else {
            int head = Items.head(w.material, w.kind);
            if (save.inventory.add(head, 1) > 0) {
                say("Envanter dolu");
                return;
            }
            save.removeWork(hit[0], hit[1], hit[2]);
            world.set(hit[0], hit[1], hit[2], Blocks.AIR);
            say(Items.name(head) + " hazır");
        }
    }

    private void drawBoxes(double ex, double ey, double ez) {
        boxes.clear();
        for (Animal a : animals) animal(a, a.x - ex, a.y - ey, a.z - ez);
        synchronized (save) {
            save.forEachWork((x, y, z, w) -> {
                if (Math.abs(x - ex) > 24 || Math.abs(z - ez) > 24) return;
                work(w, x - ex, y - ey, z - ez);
            });
        }
        // Gece de seçilebilsin diye en az yarı aydınlık.
        boxes.draw(matrix, Math.max(light[0], 0.5f), Math.max(light[1], 0.5f), Math.max(light[2], 0.5f));
    }

    private void work(Work w, double x, double y, double z) {
        int current = w.layer();
        for (int layer = 0; layer < (w.clay ? Work.CLAY_LAYERS : 1); layer++) {
            long target = w.target(layer);
            for (int i = 0; i < 64; i++) {
                float x0 = i % 8 / 8f, z0 = i / 8 / 8f, y0 = layer / 8f;
                boolean shape = (target >>> i & 1) != 0;
                if ((w.layers[layer] >>> i & 1) != 0) {
                    int color = w.clay ? (layer % 2 == 0 ? 0x8E8FA6 : 0x83849A)
                            : w.material == Items.FLINT ? (shape ? 0x8C90A8 : 0x3E404C)
                            : (shape ? 0xC4C4C8 : 0x66666C);
                    boxes.add(x, y, z, 0, x0 + 0.004f, y0, z0 + 0.004f, x0 + 0.121f, y0 + 0.125f, z0 + 0.121f, color);
                } else if (w.clay && layer == current && shape) {
                    boxes.add(x, y, z, 0, x0 + 0.035f, y0 + 0.11f, z0 + 0.035f, x0 + 0.09f, y0 + 0.125f, z0 + 0.09f, 0xE8E8F8);
                }
            }
        }
    }

    private void animal(Animal a, double x, double y, double z) {
        float t = a.yaw;
        if (a.type == Animal.PIG) {
            boxes.add(x, y, z, t, -0.3f, 0.3f, -0.45f, 0.3f, 0.8f, 0.35f, 0xD99A94);
            boxes.add(x, y, z, t, -0.22f, 0.45f, 0.35f, 0.22f, 0.9f, 0.68f, 0xE0A6A0);
            boxes.add(x, y, z, t, -0.11f, 0.52f, 0.68f, 0.11f, 0.68f, 0.74f, 0xB87070);
            boxes.add(x, y, z, t, -0.17f, 0.72f, 0.68f, -0.1f, 0.78f, 0.69f, 0x201818);
            boxes.add(x, y, z, t, 0.1f, 0.72f, 0.68f, 0.17f, 0.78f, 0.69f, 0x201818);
            for (int i = 0; i < 4; i++) {
                float lx = (i & 1) == 0 ? -0.28f : 0.12f, lz = i < 2 ? -0.42f : 0.16f;
                boxes.add(x, y, z, t, lx, 0, lz, lx + 0.16f, 0.3f, lz + 0.16f, 0xB87870);
            }
        } else {
            boxes.add(x, y, z, t, -0.16f, 0.08f, -0.25f, 0.16f, 0.36f, 0.12f, 0xA8957C);
            boxes.add(x, y, z, t, -0.11f, 0.26f, 0.1f, 0.11f, 0.48f, 0.32f, 0xB6A48A);
            boxes.add(x, y, z, t, -0.09f, 0.48f, 0.12f, -0.03f, 0.72f, 0.18f, 0x8E7A62);
            boxes.add(x, y, z, t, 0.03f, 0.48f, 0.12f, 0.09f, 0.72f, 0.18f, 0x8E7A62);
            boxes.add(x, y, z, t, -0.06f, 0.22f, -0.31f, 0.06f, 0.32f, -0.25f, 0xF0ECE4);
            for (int i = 0; i < 4; i++) {
                float lx = (i & 1) == 0 ? -0.15f : 0.07f, lz = i < 2 ? -0.22f : 0.08f;
                boxes.add(x, y, z, t, lx, 0, lz, lx + 0.08f, 0.09f, lz + 0.12f, 0x8E7A62);
            }
        }
    }

    private void say(String text) {
        notice = text;
        noticeTime = 2.5f;
    }

    private void pick() {
        int count = Rules.berries(random.nextFloat());
        if (!save.inventory.fits(new int[][]{{Items.BERRY, count}})) {
            say("Envanter dolu");
            return;
        }
        save.inventory.add(Items.BERRY, count);
        world.set(target[0], target[1], target[2], Blocks.BUSH);
        save.bushPicked(target[0], target[1], target[2]);
    }

    private void kindle(Stack held) {
        if (held == null || held.id != Items.FIRE_STARTER) {
            say("Yakmak için ateş çubuğu gerek");
            return;
        }
        boolean kiln = world.get(target[0], target[1], target[2]) == Blocks.KILN;
        world.set(target[0], target[1], target[2], kiln ? Blocks.KILN_LIT : Blocks.CAMPFIRE_LIT);
        if (kiln) {
            save.kilnLit(target[0], target[1], target[2]);
            say("Çömlek pişiyor (12 dakika)");
        }
    }

    /** Yanan ateşte birkaç çubuk tutuşturulup meşale olur. */
    private void makeTorch() {
        Inventory inv = save.inventory;
        Stack sticks = inv.slots[selected];
        if (sticks.count < Items.TORCH_STICKS) {
            say("Meşale için " + Items.TORCH_STICKS + " çubuk gerek");
            return;
        }
        Stack before = sticks.copy();
        sticks.count -= Items.TORCH_STICKS;
        if (sticks.count == 0) inv.slots[selected] = null;
        if (inv.add(Blocks.TORCH, 1) > 0) {
            inv.slots[selected] = before;
            say("Envanter dolu");
        }
    }

    private void eat() {
        if (save.vitals.eat(Items.food(save.inventory.slots[selected].id))) save.inventory.take(selected);
        else say("Tok karnına yenmez");
    }

    /** Açlık, nefes, düşme hasarı, ölüm ve çalıların olgunlaşması. */
    private void live(float dt) {
        Vitals v = save.vitals;
        float before = v.health;
        double time = save.time();
        // Dünya yüklenmeden hiçbir şey işlemez.
        if (world.get((int) Math.floor(player.x), (int) Math.floor(player.y), (int) Math.floor(player.z)) >= 0) {
            // Test panelinden günlerce atlanınca açlıktan ölünmesin.
            if (lastGame >= 0 && time - lastGame < 2) v.pass(time - lastGame);
            v.breathe(dt, underwater && !flying);
            v.fall(player.fell);
        }
        lastGame = time;
        hurt = v.health < before - 0.01f ? 0.35f : Math.max(0, hurt - dt);
        if (v.dead()) {
            v.revive();
            spawn();
            animals.clear();
            say("Öldün! Eşyaların sende kaldı.");
        }
        bushWait -= dt;
        if (bushWait > 0) return;
        bushWait = 1;
        for (int[] b : save.dueBushes()) {
            int block = world.get(b[0], b[1], b[2]);
            if (block < 0) continue;        // chunk yüklü değil; sonra bakılır
            int season = Season.of(save.calendar());
            // Kışın çalı meyve vermez, ekin büyümez.
            if (season == Season.WINTER && (block == Blocks.BUSH || Farming.crop(block))) {
                save.schedule(b[0], b[1], b[2], 1);
                continue;
            }
            if (Farming.crop(block) && !Farming.ripe(block)) {
                world.set(b[0], b[1], b[2], (byte) (block + 1));
                if (!Farming.ripe(block + 1)) {
                    save.postpone(b[0], b[1], b[2], Farming.stageDays(block, season, watered(b[0], b[1] - 1, b[2])));
                    continue;
                }
            }
            if (block == Blocks.BUSH) world.set(b[0], b[1], b[2], Blocks.BERRY_BUSH);
            if (block == Blocks.KILN_LIT) world.set(b[0], b[1], b[2], Blocks.POT);
            save.forgetBush(b[0], b[1], b[2]);
        }
    }

    private void spawn() {
        player.x = player.z = 0.5;
        player.y = Math.max(new WorldGen(SEED).height(0, 0), 0) + 2;
        player.settle();
    }

    private void interact() {
        Inventory inv = save.inventory;
        int slot = selected;
        if (inv.slots[slot] == null || inv.slots[slot].id >= Blocks.COUNT) return;
        int block = inv.slots[slot].id;
        // Ota dokunulursa blok otun yerine konur.
        boolean onGrass = world.get(target[0], target[1], target[2]) == Blocks.TALL_GRASS;
        int x = target[onGrass ? 0 : 3], y = target[onGrass ? 1 : 4], z = target[onGrass ? 2 : 5];
        int old = world.get(x, y, z);
        if (old != Blocks.AIR && old != Blocks.WATER && old != Blocks.TALL_GRASS) return;
        if (Blocks.loose(block) && (old == Blocks.WATER || !Blocks.solid(world.get(x, y - 1, z)))) return;
        if (Blocks.solid(block) && player.overlaps(x, y, z)) return;
        inv.take(slot);
        world.set(x, y, z, (byte) block);
        if (block == Blocks.BUSH) save.bushPicked(x, y, z);
    }

    /** Baltayla kesilen gövdenin üstündeki odun ve yakın yapraklar birlikte düşer. */
    private void fell(int x, int y, int z, int item) {
        ArrayList<int[]> logs = new ArrayList<>(), leaves = new ArrayList<>();
        ArrayDeque<int[]> open = new ArrayDeque<>();
        HashSet<String> seen = new HashSet<>();
        open.add(new int[]{x, y, z});
        seen.add(x + "," + y + "," + z);
        while (!open.isEmpty() && logs.size() + leaves.size() < 160) {
            int[] p = open.poll();
            int block = world.get(p[0], p[1], p[2]);
            (block == Blocks.LOG ? logs : leaves).add(p);
            for (int f = 0; f < 6; f++) {
                int[] n = p.clone();
                n[f >> 1] += (f & 1) == 0 ? -1 : 1;
                if (n[1] < y || Math.abs(n[0] - x) > 2 || Math.abs(n[2] - z) > 2) continue;
                int next = world.get(n[0], n[1], n[2]);
                // Yapraktan oduna geçilmez, böylece komşu ağaç kesilmez.
                if ((next == Blocks.LEAVES || next == Blocks.LOG && block == Blocks.LOG)
                        && seen.add(n[0] + "," + n[1] + "," + n[2])) open.add(n);
            }
        }
        world.setAll(logs, Blocks.AIR);
        world.setAll(leaves, Blocks.AIR);
        save.inventory.add(Blocks.LOG, logs.size());
        for (int i = 0; i < leaves.size(); i++)
            for (int[] d : Rules.drops(Blocks.LEAVES, item, random.nextFloat())) save.inventory.add(d[0], d[1]);
    }

    /** Gökyüzünde kare güneş ya da ay. Kamera merkezde olduğu için yürürken yaklaşmaz. */
    private void body(double angle, float half, float r, float g, float b) {
        // Yörünge düzlemi hafif eğik; u ve v kareyi yörüngeye dik ve teğet tutar.
        float tilt = 0.35f, norm = (float) Math.sqrt(1 + tilt * tilt), distance = 50;
        float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
        float[] center = {cos * distance / norm, sin * distance / norm, tilt * distance / norm};
        float[] u = {-sin * half, cos * half, 0};
        float[] v = {-cos * tilt * half / norm, -sin * tilt * half / norm, half / norm};
        int[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, -1}, {1, 1}, {-1, 1}};
        disc.clear();
        for (int k = 0; k < 6; k++)
            for (int i = 0; i < 3; i++)
                disc.put(center[i] + u[i] * corners[k][0] + v[i] * corners[k][1]);
        disc.position(0);
        GLES30.glUseProgram(lineProgram);
        GLES30.glUniformMatrix4fv(lineMatrix, 1, false, matrix, 0);
        GLES30.glUniform3f(lineOffset, 0, 0, 0);
        GLES30.glUniform3f(lineColor, r, g, b);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0);
        GLES30.glEnableVertexAttribArray(0);
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 0, disc);
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6);
        GLES30.glDisableVertexAttribArray(0);
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        long now = System.nanoTime();
        float dt = lastTime == 0 ? 0 : Math.min((now - lastTime) / 1e9f, 0.1f);
        lastTime = now;

        float yawNow = yaw, pitchNow = pitch;
        save.advance(dt * timeSpeed / DayCycle.DAY_SECONDS);
        play(dt, yawNow, pitchNow);
        if (now - saveTime > 30_000_000_000L) {
            if (saveTime != 0) persist();
            saveTime = now;
        }
        double x = player.x, y = player.y + Player.EYE, z = player.z;
        double sin = Math.sin(yawNow), cos = Math.cos(yawNow);

        int r = radius;
        float far = r * 16;
        // Yatay görüş açısı dikey tutuşta çok daralmasın diye dikey açı büyütülür.
        Matrix.perspectiveM(projection, 0, aspect < 1 ? 80 : 60, aspect, 0.1f, far * 1.8f);
        double cp = Math.cos(pitchNow);
        Matrix.setLookAtM(view, 0, 0, 0, 0,
                (float) (sin * cp), (float) Math.sin(pitchNow), (float) (cos * cp), 0, 1, 0);
        Matrix.multiplyMM(matrix, 0, projection, 0, view, 0);

        world.update(x, y, z, r);

        double time = save.time();
        DayCycle.colors(time, sky, light);
        // Yer altında boşluklar gök mavisi değil karanlık görünsün.
        int roof = world.top((int) Math.floor(x), (int) Math.floor(z));
        float open = Math.max(0, Math.min(1, 1 - (float) (roof - y - 2) / 8));
        GLES30.glClearColor(sky[0] * open, sky[1] * open, sky[2] * open, 1);
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);
        // Güneş ve ay dünyadan önce, derinliksiz çizilir; arazi üstlerini kapatır.
        GLES30.glDisable(GLES30.GL_DEPTH_TEST);
        GLES30.glDisable(GLES30.GL_CULL_FACE);
        double angle = DayCycle.angle(time);
        if (open > 0) {
            body(angle, 3.5f, 1f, 0.93f, 0.62f);
            body(angle + Math.PI, 2.5f, 0.80f, 0.84f, 0.92f);
        }
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glEnable(GLES30.GL_CULL_FACE);
        GLES30.glUseProgram(program);
        GLES30.glUniformMatrix4fv(uMatrix, 1, false, matrix, 0);
        GLES30.glUniform1f(uFar, far);
        GLES30.glUniform3fv(uSky, 1, sky, 0);
        GLES30.glUniform3fv(uLight, 1, light, 0);
        Season.tint(save.calendar(), grassTint, leafTint);
        GLES30.glUniform4fv(uGrass, 1, grassTint, 0);
        GLES30.glUniform4fv(uLeaf, 1, leafTint, 0);
        Stack inHand = save.inventory.slots[selected];
        GLES30.glUniform1f(uHeld, inHand != null && inHand.id == Blocks.TORCH ? 0.85f : 0);
        world.draw(x, y, z, matrix, uOffset);
        drawBoxes(x, y, z);
        if (targeting) {
            GLES30.glUseProgram(lineProgram);
            GLES30.glUniformMatrix4fv(lineMatrix, 1, false, matrix, 0);
            GLES30.glUniform3f(lineColor, 0.05f, 0.05f, 0.05f);
            GLES30.glUniform3f(lineOffset, (float) (target[0] - x), (float) (target[1] - y), (float) (target[2] - z));
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0);
            GLES30.glEnableVertexAttribArray(0);
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 0, cube);
            GLES30.glDrawArrays(GLES30.GL_LINES, 0, 24);
            GLES30.glDisableVertexAttribArray(0);
        }

        frames++;
        if (now - statTime > 500_000_000L) {
            status = "FPS " + Math.round(frames * 1e9 / (now - statTime)) + "  chunk " + world.drawn
                    + "  üçgen " + world.quads * 2 / 1000 + "b";
            position = "X " + (int) Math.floor(x) + "  Y " + (int) Math.floor(y) + "  Z " + (int) Math.floor(z)
                    + "   " + Season.NAMES[Season.of(save.calendar())] + " " + Season.dayOf(save.calendar()) + "/" + Season.DAYS;
            statTime = now;
            frames = 0;
        }
    }
}
