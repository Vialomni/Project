package com.vialomni.voxel;

import android.opengl.GLES30;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/** Hareketli ya da ince ayrıntılı şeyler (hayvanlar, yontma, kil): düz renkli kutular, tek çizim. */
final class Boxes {
    private static final int FLOATS = 36 * 6, LIMIT = 900 * FLOATS;
    // Her yüz: 6 köşe, köşe = 3 bit (x, y, z). Sonraki dizi yüzün gölgesi.
    private static final int[][] FACES = {{0, 4, 6, 0, 6, 2}, {1, 3, 7, 1, 7, 5}, {0, 1, 5, 0, 5, 4},
            {2, 6, 7, 2, 7, 3}, {0, 2, 3, 0, 3, 1}, {4, 5, 7, 4, 7, 6}};
    private static final float[] SHADE = {0.68f, 0.68f, 0.5f, 1f, 0.82f, 0.82f};

    private final float[] data = new float[LIMIT];
    private final FloatBuffer buffer = ByteBuffer.allocateDirect(LIMIT * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer();
    private final float[] corner = new float[24];
    private int size, program, uMatrix, uLight;

    void create() {
        program = GLES30.glCreateProgram();
        GLES30.glAttachShader(program, Renderer.shader(GLES30.GL_VERTEX_SHADER,
                "#version 300 es\nlayout(location=0) in vec3 aPos;\nlayout(location=1) in vec3 aColor;\n"
                + "uniform mat4 uMatrix;\nout vec3 vColor;\n"
                + "void main() { gl_Position = uMatrix * vec4(aPos, 1.0); vColor = aColor; }\n"));
        GLES30.glAttachShader(program, Renderer.shader(GLES30.GL_FRAGMENT_SHADER,
                "#version 300 es\nprecision mediump float;\nuniform vec3 uLight;\nin vec3 vColor;\nout vec4 color;\n"
                + "void main() { color = vec4(vColor * uLight, 1.0); }\n"));
        GLES30.glLinkProgram(program);
        uMatrix = GLES30.glGetUniformLocation(program, "uMatrix");
        uLight = GLES30.glGetUniformLocation(program, "uLight");
    }

    void clear() { size = 0; }

    /**
     * (ox,oy,oz) kameraya göre merkez; kutu köşeleri merkeze göre verilir ve yaw kadar döndürülür
     * (+z ileri).
     */
    void add(double ox, double oy, double oz, float yaw, float x0, float y0, float z0,
             float x1, float y1, float z1, int rgb) {
        if (size + FLOATS > LIMIT) return;
        float sin = (float) Math.sin(yaw), cos = (float) Math.cos(yaw);
        for (int i = 0; i < 8; i++) {
            float x = (i & 1) == 0 ? x0 : x1, y = (i & 2) == 0 ? y0 : y1, z = (i & 4) == 0 ? z0 : z1;
            corner[i * 3] = (float) ox + x * cos + z * sin;
            corner[i * 3 + 1] = (float) oy + y;
            corner[i * 3 + 2] = (float) oz - x * sin + z * cos;
        }
        for (int f = 0; f < 6; f++)
            for (int i : FACES[f]) {
                data[size++] = corner[i * 3];
                data[size++] = corner[i * 3 + 1];
                data[size++] = corner[i * 3 + 2];
                data[size++] = (rgb >> 16 & 255) / 255f * SHADE[f];
                data[size++] = (rgb >> 8 & 255) / 255f * SHADE[f];
                data[size++] = (rgb & 255) / 255f * SHADE[f];
            }
    }

    void draw(float[] matrix, float r, float g, float b) {
        if (size == 0) return;
        buffer.clear();
        buffer.put(data, 0, size).position(0);
        GLES30.glUseProgram(program);
        GLES30.glUniformMatrix4fv(uMatrix, 1, false, matrix, 0);
        GLES30.glUniform3f(uLight, r, g, b);
        GLES30.glDisable(GLES30.GL_CULL_FACE);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0);
        GLES30.glEnableVertexAttribArray(0);
        GLES30.glEnableVertexAttribArray(1);
        buffer.position(0);
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 24, buffer);
        FloatBuffer colors = buffer.duplicate();
        colors.position(3);
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, 24, colors);
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, size / 6);
        GLES30.glDisableVertexAttribArray(0);
        GLES30.glDisableVertexAttribArray(1);
    }
}
