package com.vialomni.voxel;

import android.opengl.GLES30;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import com.vialomni.voxel.core.Blocks;
import com.vialomni.voxel.core.Textures;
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
            + "void main() {\n"
            + "  vec3 p = aPos.xyz + uOffset;\n"
            + "  gl_Position = uMatrix * vec4(p, 1.0);\n"
            + "  vTex = aTex.xyz;\n"
            + "  vLight = aPos.w / 255.0;\n"
            + "  vDist = length(p.xz);\n"
            + "}\n";
    private static final String FRAGMENT =
            "#version 300 es\n"
            + "precision mediump float;\n"
            + "precision mediump sampler2DArray;\n"
            + "uniform sampler2DArray uTex;\n"
            + "uniform float uFar;\n"
            + "in vec3 vTex;\n"
            + "in float vLight;\n"
            + "in float vDist;\n"
            + "out vec4 color;\n"
            + "void main() {\n"
            + "  vec3 c = texture(uTex, vec3(vTex.xy, floor(vTex.z + 0.5))).rgb * vLight;\n"
            + "  float fog = clamp((vDist - uFar * 0.7) / (uFar * 0.3), 0.0, 1.0);\n"
            + "  color = vec4(mix(c, vec3(0.55, 0.75, 0.94), fog), 1.0);\n"
            + "}\n";
    private static final long SEED = 2026;

    volatile float moveX, moveY, moveZ;
    volatile int radius = 4;
    volatile String status = "Dünya hazırlanıyor...", position = "";
    private volatile float yaw = 0.7f, pitch = -0.35f;

    private final World world = new World(new WorldGen(SEED));
    private final float[] projection = new float[16], view = new float[16], matrix = new float[16];
    private double x = 0.5, y, z = 0.5;
    private float aspect = 1;
    private int program, uMatrix, uOffset, uFar;
    private long lastTime, statTime;
    private int frames;

    Renderer() {
        y = Math.max(new WorldGen(SEED).height(0, 0), 0) + 14;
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
                pixels.put((byte) (argb >> 16)).put((byte) (argb >> 8)).put((byte) argb).put((byte) 255);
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

    @Override
    public void onDrawFrame(GL10 gl) {
        long now = System.nanoTime();
        float dt = lastTime == 0 ? 0 : Math.min((now - lastTime) / 1e9f, 0.1f);
        lastTime = now;

        float yawNow = yaw, pitchNow = pitch;
        double sin = Math.sin(yawNow), cos = Math.cos(yawNow);
        double speed = 14 * dt;
        x += (sin * moveZ - cos * moveX) * speed;
        z += (cos * moveZ + sin * moveX) * speed;
        y += moveY * speed;

        int r = radius;
        float far = r * 16;
        // Yatay görüş açısı dikey tutuşta çok daralmasın diye dikey açı büyütülür.
        Matrix.perspectiveM(projection, 0, aspect < 1 ? 80 : 60, aspect, 0.1f, far * 1.8f);
        double cp = Math.cos(pitchNow);
        Matrix.setLookAtM(view, 0, 0, 0, 0,
                (float) (sin * cp), (float) Math.sin(pitchNow), (float) (cos * cp), 0, 1, 0);
        Matrix.multiplyMM(matrix, 0, projection, 0, view, 0);

        world.update(x, y, z, r);

        GLES30.glClearColor(0.55f, 0.75f, 0.94f, 1);
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glEnable(GLES30.GL_CULL_FACE);
        GLES30.glUseProgram(program);
        GLES30.glUniformMatrix4fv(uMatrix, 1, false, matrix, 0);
        GLES30.glUniform1f(uFar, far);
        world.draw(x, y, z, matrix, uOffset);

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
