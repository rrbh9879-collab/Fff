package com.standoff.casesim;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.opengl.GLES20;
import android.opengl.GLUtils;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Random;

public final class GlUtils {
    private GlUtils() {}

    public static String readAsset(Context ctx, String path) {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(ctx.getAssets().open(path)))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
        } catch (Throwable ignored) {}
        return sb.toString();
    }

    public static int createProgram(String vertSrc, String fragSrc) {
        int vs = compile(GLES20.GL_VERTEX_SHADER, vertSrc);
        int fs = compile(GLES20.GL_FRAGMENT_SHADER, fragSrc);
        int prog = GLES20.glCreateProgram();
        GLES20.glAttachShader(prog, vs);
        GLES20.glAttachShader(prog, fs);
        GLES20.glLinkProgram(prog);
        return prog;
    }

    private static int compile(int type, String src) {
        int s = GLES20.glCreateShader(type);
        GLES20.glShaderSource(s, src);
        GLES20.glCompileShader(s);
        return s;
    }

    public static FloatBuffer makeCubeBuffer() {
        // pos(3), normal(3), uv(2) => 8 floats * 36 vertices
        float[] v = {
            // Front (+Z)
            -0.5f,-0.5f, 0.5f, 0,0,1, 0,1,   0.5f,-0.5f, 0.5f, 0,0,1, 1,1,   0.5f, 0.5f, 0.5f, 0,0,1, 1,0,
            -0.5f,-0.5f, 0.5f, 0,0,1, 0,1,   0.5f, 0.5f, 0.5f, 0,0,1, 1,0,  -0.5f, 0.5f, 0.5f, 0,0,1, 0,0,
            // Back (-Z)
             0.5f,-0.5f,-0.5f, 0,0,-1, 0,1, -0.5f,-0.5f,-0.5f, 0,0,-1, 1,1, -0.5f, 0.5f,-0.5f, 0,0,-1, 1,0,
             0.5f,-0.5f,-0.5f, 0,0,-1, 0,1, -0.5f, 0.5f,-0.5f, 0,0,-1, 1,0,  0.5f, 0.5f,-0.5f, 0,0,-1, 0,0,
            // Left (-X)
            -0.5f,-0.5f,-0.5f,-1,0,0, 0,1,  -0.5f,-0.5f, 0.5f,-1,0,0, 1,1,  -0.5f, 0.5f, 0.5f,-1,0,0, 1,0,
            -0.5f,-0.5f,-0.5f,-1,0,0, 0,1,  -0.5f, 0.5f, 0.5f,-1,0,0, 1,0,  -0.5f, 0.5f,-0.5f,-1,0,0, 0,0,
            // Right (+X)
             0.5f,-0.5f, 0.5f, 1,0,0, 0,1,   0.5f,-0.5f,-0.5f, 1,0,0, 1,1,   0.5f, 0.5f,-0.5f, 1,0,0, 1,0,
             0.5f,-0.5f, 0.5f, 1,0,0, 0,1,   0.5f, 0.5f,-0.5f, 1,0,0, 1,0,   0.5f, 0.5f, 0.5f, 1,0,0, 0,0,
            // Top (+Y)
            -0.5f, 0.5f, 0.5f, 0,1,0, 0,1,   0.5f, 0.5f, 0.5f, 0,1,0, 1,1,   0.5f, 0.5f,-0.5f, 0,1,0, 1,0,
            -0.5f, 0.5f, 0.5f, 0,1,0, 0,1,   0.5f, 0.5f,-0.5f, 0,1,0, 1,0,  -0.5f, 0.5f,-0.5f, 0,1,0, 0,0,
            // Bottom (-Y)
            -0.5f,-0.5f,-0.5f, 0,-1,0, 0,1,  0.5f,-0.5f,-0.5f, 0,-1,0, 1,1,  0.5f,-0.5f, 0.5f, 0,-1,0, 1,0,
            -0.5f,-0.5f,-0.5f, 0,-1,0, 0,1,  0.5f,-0.5f, 0.5f, 0,-1,0, 1,0, -0.5f,-0.5f, 0.5f, 0,-1,0, 0,0
        };
        ByteBuffer bb = ByteBuffer.allocateDirect(v.length * 4).order(ByteOrder.nativeOrder());
        FloatBuffer fb = bb.asFloatBuffer();
        fb.put(v).position(0);
        return fb;
    }

    public static int createNoiseTileTexture(int baseColor, int lineColor) {
        Bitmap bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(baseColor);
        Paint p = new Paint();
        Random rng = new Random(42);
        for (int i = 0; i < 400; i++) {
            p.setColor(i % 2 == 0 ? Color.argb(20, 255, 255, 255) : Color.argb(22, 0, 0, 0));
            float x = rng.nextInt(128);
            float y = rng.nextInt(128);
            c.drawRect(x, y, x + 3, y + 3, p);
        }
        p.setColor(lineColor);
        p.setStrokeWidth(2f);
        for (int k = 0; k <= 128; k += 32) {
            c.drawLine(k, 0, k, 128, p);
            c.drawLine(0, k, 128, k, p);
        }
        int[] tex = new int[1];
        GLES20.glGenTextures(1, tex, 0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex[0]);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT);
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0);
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D);
        bmp.recycle();
        return tex[0];
    }
}
