package com.vialomni.voxel;

import android.opengl.GLES30;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import com.vialomni.voxel.core.Blocks;
import com.vialomni.voxel.core.DayCycle;
import com.vialomni.voxel.core.Textures;
import com.vialomni.voxel.core.Player;
import com.vialomni.voxel.core.SaveData;
import com.vialomni.voxel.core.Stack;
import com.vialomni.voxel.core.Vitals;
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
            + "out float vNear;\n"
            + "void main() {\n"
            + "  vec3 p = aPos.xyz / 8.0 + uOffset;\n"
            + "  gl_Position = uMatrix * vec4(p, 1.0);\n"
            + "  vTex = vec3(aTex.xy / 8.0, aTex.z);\n"
            + "  vLight = aPos.w / 255.0;\n"
            + "  vDist = length(p.xz);\n"
            + "  vBlock = aTex.w / 255.0;\n"
            + "  vNear = length(p);\n"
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
            + "in float vNear;\n"
            + "in vec3 vTex;\n"
            + "in float vLight;\n"
            + "in float vDist;\n"
            + "out vec4 color;\n"
            + "void main() {\n"
            + "  vec4 t = texture(uTex, vec3(vTex.xy, floor(vTex.z + 0.5)));\n"
            + "  if (t.a < 0.4) discard;\n"
            + "  float glow = max(vBlock, uHeld * clamp(1.0 - vNear / 11.0, 0.0, 1.0));\n"
            + "  vec3 c = t.rgb * vLight * max(uLight, vec3(1.0, 0.82, 0.58) * glow);\n"
            + "  float fog = clamp((vDist - uFar * 0.7) / (uFar * 0.3), 0.0, 1.0);\n"
            + "  color = vec4(mix(c, uSky, fog), 1.0);\n"
            + "}\n";
    private static final long SEED = 2026;

    volatile float moveX, moveZ;
    volatile boolean jump, down, breaking, flying;
    final AtomicBoolean place = new AtomicBoolean();
    volatile int selected;          // hotbar slot numarası
    volatile String action = "KOY";
    volatile String notice = "";
    volatile float hurt;            // hasar sonrası kırmızı yanıp sönme süresi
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
    private int uSky, uLight, uHeld, lineColor;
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

        long key = targeting ? target[0] * 73856093L ^ target[1] * 19349663L ^ target[2] * 83492791L : 0;
        if (!breaking || !targeting || key != breakKey) breakTime = 0;
        breakKey = key;
        progress = 0;
        hint = "";
        int aimed = targeting ? world.get(target[0], target[1], target[2]) : Blocks.AIR;
        aimsChest = aimed == Blocks.CHEST;
        synchronized (save) {
            Stack held = save.inventory.slots[selected];
            boolean food = held != null && held.id == Items.BERRY;
            boolean kindle = aimed == Blocks.CAMPFIRE;
            boolean dip = aimed == Blocks.CAMPFIRE_LIT && held != null && held.id == Items.STICK;
            action = aimsChest ? "AÇ" : aimed == Blocks.BERRY_BUSH ? "TOPLA" : food ? "YE"
                    : kindle ? "YAK" : dip ? "MEŞALE" : "KOY";
            if (breaking && targeting) mine(dt);
            if (place.getAndSet(false)) {
                if (aimsChest) openChest.set(new int[]{target[0], target[1], target[2]});
                else if (aimed == Blocks.BERRY_BUSH) pick();
                else if (food) eat();
                else if (kindle) kindle(held);
                else if (dip) makeTorch();
                else if (targeting) interact();
            }
            live(dt);
        }
        noticeTime -= dt;
        if (noticeTime > 0) hint = notice;
        save.player(player.x, player.y, player.z, yawNow, pitchNow);
    }

    private static int shader(int type, String source) {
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
        int[][] drops = Rules.drops(block, item, random.nextFloat());
        if (!inv.fits(drops)) {
            hint = "Envanter dolu";
            return;
        }
        if (block == Blocks.CHEST && !save.removeChest(x, y, z)) {
            hint = "Önce sandığı boşalt";
            return;
        }
        int above = world.get(x, y + 1, z);
        world.set(x, y, z, Blocks.AIR);
        if (Rules.wears(block, item)) inv.use(slot);
        for (int[] d : drops) inv.add(d[0], d[1]);
        // Altı boşalan ot kaybolur, yerdeki taş envantere girer.
        if (above > 0 && Blocks.loose(above)) {
            world.set(x, y + 1, z, Blocks.AIR);
            if (Blocks.bush(above)) inv.add(Blocks.BUSH, 1);
            else if (above == Blocks.CAMPFIRE_LIT) inv.add(Blocks.CAMPFIRE, 1);
            else if (above != Blocks.TALL_GRASS) inv.add(above, 1);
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
        if (held == null || held.id != Items.FIRE_STARTER) say("Yakmak için ateş çubuğu gerek");
        else world.set(target[0], target[1], target[2], Blocks.CAMPFIRE_LIT);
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
        if (save.vitals.eat(Vitals.BERRY_FOOD)) save.inventory.take(selected);
        else say("Tok karnına yenmez");
    }

    /** Açlık, nefes, düşme hasarı, ölüm ve çalıların olgunlaşması. */
    private void live(float dt) {
        Vitals v = save.vitals;
        float before = v.health;
        double time = save.time();
        // Dünya yüklenmeden hiçbir şey işlemez.
        if (world.get((int) Math.floor(player.x), (int) Math.floor(player.y), (int) Math.floor(player.z)) >= 0) {
            if (lastGame >= 0) v.pass(time - lastGame);
            v.breathe(dt, underwater && !flying);
            v.fall(player.fell);
        }
        lastGame = time;
        hurt = v.health < before - 0.01f ? 0.35f : Math.max(0, hurt - dt);
        if (v.dead()) {
            v.revive();
            spawn();
            say("Öldün! Eşyaların sende kaldı.");
        }
        bushWait -= dt;
        if (bushWait > 0) return;
        bushWait = 1;
        for (int[] b : save.dueBushes()) {
            int block = world.get(b[0], b[1], b[2]);
            if (block < 0) continue;        // chunk yüklü değil; sonra bakılır
            if (block == Blocks.BUSH) world.set(b[0], b[1], b[2], Blocks.BERRY_BUSH);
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
        GLES30.glClearColor(sky[0], sky[1], sky[2], 1);
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);
        // Güneş ve ay dünyadan önce, derinliksiz çizilir; arazi üstlerini kapatır.
        GLES30.glDisable(GLES30.GL_DEPTH_TEST);
        GLES30.glDisable(GLES30.GL_CULL_FACE);
        double angle = DayCycle.angle(time);
        body(angle, 3.5f, 1f, 0.93f, 0.62f);
        body(angle + Math.PI, 2.5f, 0.80f, 0.84f, 0.92f);
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glEnable(GLES30.GL_CULL_FACE);
        GLES30.glUseProgram(program);
        GLES30.glUniformMatrix4fv(uMatrix, 1, false, matrix, 0);
        GLES30.glUniform1f(uFar, far);
        GLES30.glUniform3fv(uSky, 1, sky, 0);
        GLES30.glUniform3fv(uLight, 1, light, 0);
        Stack inHand = save.inventory.slots[selected];
        GLES30.glUniform1f(uHeld, inHand != null && inHand.id == Blocks.TORCH ? 0.85f : 0);
        world.draw(x, y, z, matrix, uOffset);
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
            position = "X " + (int) Math.floor(x) + "  Y " + (int) Math.floor(y) + "  Z " + (int) Math.floor(z);
            statTime = now;
            frames = 0;
        }
    }
}
