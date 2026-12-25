package com.standoff.casesim;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;
import java.nio.FloatBuffer;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class ModelViewer3DActivity extends Activity implements GLSurfaceView.Renderer {
    private static final String[] MODEL_LABELS = {
        "AKR-12","AKR","M4","M4A1","M16","FAMAS","FN FAL","AWM","M40","M110",
        "Deagle","USP","G22","P350","Tec-9","Berettas","P90","MP7","MP5","UMP45","MAC-10",
        "SM1014","FABM","M1014","Karambit","M9","Butterfly","Kunai","Flip",
        "JKommand","Scorpion","Tanto","Gloves C","Gloves P","Кейс","CT","T"
    };
    private static final String[] MODEL_FILES = {
        "models/akr12.obj","models/akr.obj","models/m4.obj","models/m4a1.obj","models/m16.obj",
        "models/famas.obj","models/fn_fal.obj","models/awm.obj","models/m40.obj","models/m110.obj",
        "models/deagle.obj","models/usp.obj","models/g22.obj","models/p350.obj","models/tec9.obj","models/berettas.obj",
        "models/p90.obj","models/mp7.obj","models/mp5.obj","models/ump45.obj","models/mac10.obj",
        "models/sm1014.obj","models/fabm.obj","models/m1014.obj",
        "models/karambit.obj","models/m9_bayonet.obj","models/butterfly.obj","models/kunai.obj","models/flip_knife.obj",
        "models/jkommand.obj","models/scorpion_knife.obj","models/tanto.obj",
        "models/gloves_champion.obj","models/gloves_phoenix.obj",
        "models/case_origin.obj","models/operator_ct.obj","models/operator_t.obj"
    };

    private GLSurfaceView glView;
    private int program, aPos, aNormal, aTex, uMVP, uModel, uColor, uLightDir, uFogColor, uFogStart, uFogEnd, uUseTex;
    private FloatBuffer cubeBuf;
    private final ObjMesh[] cachedMeshes = new ObjMesh[MODEL_FILES.length];
    private final float[] proj = new float[16], view = new float[16], vp = new float[16], model = new float[16], mvp = new float[16];
    private volatile float rotY = 28f, rotX = 14f;
    private volatile int modelIdx = 0;
    private volatile int accentHex = 0xFFF5A623;
    private TextView sourceBadge;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);

        if (!CacheManager.isCacheReady(this)) {
            android.widget.Toast.makeText(this, "Без реального кэша осмотр 3D-моделей недоступен.", android.widget.Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        int initIdx = getIntent().getIntExtra("modelIdx", 0);
        if (initIdx >= 0 && initIdx < MODEL_FILES.length) modelIdx = initIdx;

        // Preload any extracted real .obj meshes from downloaded cache
        int loadedCount = 0;
        for (int i = 0; i < MODEL_FILES.length; i++) {
            File f = CacheManager.getAssetFile(this, MODEL_FILES[i]);
            if (f.isFile()) {
                cachedMeshes[i] = ObjMesh.loadFromFile(f);
                if (cachedMeshes[i] != null) loadedCount++;
            }
        }

        FrameLayout root = new FrameLayout(this);
        glView = new GLSurfaceView(this);
        glView.setEGLContextClientVersion(2);
        glView.setRenderer(this);
        glView.setOnTouchListener(new View.OnTouchListener() {
            private float lx, ly;
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) { lx = e.getX(); ly = e.getY(); }
                else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    rotY += (e.getX() - lx) * 0.45f;
                    rotX = Math.max(-45f, Math.min(55f, rotX + (e.getY() - ly) * 0.35f));
                    lx = e.getX(); ly = e.getY();
                }
                return true;
            }
        });
        root.addView(glView, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout topLeft = new LinearLayout(this);
        topLeft.setOrientation(LinearLayout.HORIZONTAL);
        topLeft.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = chip("Назад", 0xCC0C1016, 0xFFF1F5F9);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        topLeft.addView(back);

        sourceBadge = new TextView(this);
        sourceBadge.setText(loadedCount > 0 ? ("КЭШ OBJ: " + loadedCount + " моделей") : "Встроенная геометрия (скачай кэш для OBJ)");
        sourceBadge.setTextColor(loadedCount > 0 ? 0xFF4ADE80 : 0xFFF5A623);
        sourceBadge.setTextSize(11);
        sourceBadge.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        sourceBadge.setPadding(20, 12, 20, 12);
        sourceBadge.setBackground(pill(0xBB0C1016, 0xFF253042));
        LinearLayout.LayoutParams sblp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sblp.leftMargin = 14;
        topLeft.addView(sourceBadge, sblp);

        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.LEFT);
        blp.leftMargin = 22; blp.topMargin = 18;
        root.addView(topLeft, blp);

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout dock = new LinearLayout(this);
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setGravity(Gravity.CENTER_VERTICAL);
        dock.setPadding(12, 10, 12, 10);
        dock.setBackground(pill(0xCC111722, 0xFF253042));

        for (int i = 0; i < MODEL_LABELS.length; i++) {
            final int idx = i;
            TextView tv = chip(MODEL_LABELS[i], 0xFF1A2230, 0xFFF1F5F9);
            tv.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { modelIdx = idx; }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.leftMargin = 8;
            dock.addView(tv, lp);
        }
        int[] colors = {0xFFF5A623, 0xFFEF4444, 0xFF3B82F6, 0xFF10B981, 0xFFE2E8F0};
        for (final int col : colors) {
            View sw = new View(this);
            sw.setBackground(pill(col, 0xFFFFFFFF));
            sw.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { accentHex = col; }
            });
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(42, 42);
            slp.leftMargin = 10;
            dock.addView(sw, slp);
        }
        hsv.addView(dock);

        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        dlp.bottomMargin = 18; dlp.leftMargin = 18; dlp.rightMargin = 18;
        root.addView(hsv, dlp);
        setContentView(root);
    }

    private GradientDrawable pill(int bg, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(bg);
        g.setCornerRadius(12);
        g.setStroke(2, stroke);
        return g;
    }

    private TextView chip(String t, int bg, int fg) {
        TextView tv = new TextView(this);
        tv.setText(t);
        tv.setTextColor(fg);
        tv.setTextSize(12);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(22, 13, 22, 13);
        tv.setBackground(pill(bg, 0xFF2F3C52));
        return tv;
    }

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        program = GlUtils.createProgram(
            GlUtils.readAsset(this, "shaders/lit.vert"),
            GlUtils.readAsset(this, "shaders/lit.frag"));
        aPos = GLES20.glGetAttribLocation(program, "aPos");
        aNormal = GLES20.glGetAttribLocation(program, "aNormal");
        aTex = GLES20.glGetAttribLocation(program, "aTex");
        uMVP = GLES20.glGetUniformLocation(program, "uMVP");
        uModel = GLES20.glGetUniformLocation(program, "uModel");
        uColor = GLES20.glGetUniformLocation(program, "uColor");
        uLightDir = GLES20.glGetUniformLocation(program, "uLightDir");
        uFogColor = GLES20.glGetUniformLocation(program, "uFogColor");
        uFogStart = GLES20.glGetUniformLocation(program, "uFogStart");
        uFogEnd = GLES20.glGetUniformLocation(program, "uFogEnd");
        uUseTex = GLES20.glGetUniformLocation(program, "uUseTex");
        cubeBuf = GlUtils.makeCubeBuffer();
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int w, int h) {
        GLES20.glViewport(0, 0, w, h);
        Matrix.perspectiveM(proj, 0, 42f, (float) w / Math.max(1, h), 0.1f, 50f);
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        GLES20.glClearColor(0.05f, 0.07f, 0.10f, 1f);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        GLES20.glUseProgram(program);
        GLES20.glUniform3f(uLightDir, 0.7f, 0.9f, 0.55f);
        GLES20.glUniform3f(uFogColor, 0.05f, 0.07f, 0.10f);
        GLES20.glUniform1f(uFogStart, 10f);
        GLES20.glUniform1f(uFogEnd, 28f);
        GLES20.glUniform1f(uUseTex, 0f);

        Matrix.setLookAtM(view, 0, 0, 0.8f, 4.3f, 0, 0.05f, 0, 0, 1, 0);
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0);

        float ar = ((accentHex >> 16) & 255) / 255f;
        float ag = ((accentHex >> 8) & 255) / 255f;
        float ab = (accentHex & 255) / 255f;

        ObjMesh mesh = cachedMeshes[modelIdx];
        if (mesh != null) {
            bindBuffer(mesh.buffer);
            Matrix.setIdentityM(model, 0);
            Matrix.rotateM(model, 0, rotX, 1, 0, 0);
            Matrix.rotateM(model, 0, rotY, 0, 1, 0);
            Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);
            GLES20.glUniformMatrix4fv(uMVP, 1, false, mvp, 0);
            GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0);
            GLES20.glUniform3f(uColor, ar, ag, ab);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount);
            return;
        }

        // Built-in fallback geometry when cache hasn't been downloaded yet
        bindBuffer(cubeBuf);
        if (modelIdx >= 7 && modelIdx <= 9) {
            part(-0.1f, 0.12f, 0, 2.0f, 0.22f, 0.18f, 0.22f, 0.25f, 0.32f);
            part(1.6f, 0.16f, 0, 1.85f, 0.08f, 0.08f, 0.1f, 0.12f, 0.16f);
            part(2.45f, 0.16f, 0, 0.45f, 0.14f, 0.14f, ar, ag, ab);
            part(0.05f, 0.46f, 0, 0.92f, 0.16f, 0.16f, 0.09f, 0.10f, 0.13f);
            part(-1.25f, 0.05f, 0, 0.85f, 0.28f, 0.16f, 0.18f, 0.20f, 0.24f);
        } else if (modelIdx >= 10 && modelIdx <= 15) {
            part(0.15f, 0.22f, 0, 1.25f, 0.30f, 0.22f, ar, ag, ab);
            part(-0.35f, -0.35f, 0, 0.34f, 0.85f, 0.20f, 0.16f, 0.19f, 0.24f);
        } else if (modelIdx >= 24 && modelIdx <= 31) {
            part(-0.4f, 0.05f, 0, 0.9f, 0.20f, 0.14f, 0.12f, 0.14f, 0.18f);
            part(0.45f, 0.12f, 0, 1.15f, 0.18f, 0.07f, ar, ag, ab);
        } else if (modelIdx == 32 || modelIdx == 33) {
            part(-0.55f, 0.0f, 0, 0.6f, 0.35f, 0.85f, ar, ag, ab);
            part(0.55f, 0.0f, 0, 0.6f, 0.35f, 0.85f, ar, ag, ab);
        } else if (modelIdx == 34) {
            part(0, -0.1f, 0, 1.8f, 0.68f, 1.15f, 0.16f, 0.20f, 0.26f);
            part(0, 0.45f, -0.05f, 1.84f, 0.28f, 1.18f, 0.22f, 0.26f, 0.33f);
            part(0, 0.26f, 0, 1.62f, 0.08f, 0.92f, ar, ag, ab);
        } else if (modelIdx == 35 || modelIdx == 36) {
            part(0, 0.45f, 0, 0.72f, 0.88f, 0.38f, ar, ag, ab);
            part(0, 1.15f, 0, 0.36f, 0.38f, 0.36f, 0.25f, 0.29f, 0.36f);
            part(-0.22f, -0.45f, 0, 0.26f, 0.90f, 0.26f, 0.16f, 0.20f, 0.28f);
            part(0.22f, -0.45f, 0, 0.26f, 0.90f, 0.26f, 0.16f, 0.20f, 0.28f);
        } else {
            part(0, 0.15f, 0, 1.6f, 0.28f, 0.20f, 0.15f, 0.18f, 0.24f);
            part(1.3f, 0.18f, 0, 1.25f, 0.09f, 0.09f, 0.09f, 0.10f, 0.13f);
            part(1.9f, 0.18f, 0, 0.22f, 0.13f, 0.13f, ar, ag, ab);
            part(0.32f, -0.26f, 0, 0.24f, 0.65f, 0.14f, ar, ag, ab);
            part(-1.18f, 0.08f, 0, 0.90f, 0.24f, 0.16f, 0.28f, 0.22f, 0.18f);
            part(-0.12f, 0.42f, 0, 0.36f, 0.16f, 0.15f, ar, ag, ab);
        }
    }

    private void bindBuffer(FloatBuffer buf) {
        buf.position(0);
        GLES20.glEnableVertexAttribArray(aPos);
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 32, buf);
        buf.position(3);
        GLES20.glEnableVertexAttribArray(aNormal);
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, 32, buf);
        buf.position(6);
        GLES20.glEnableVertexAttribArray(aTex);
        GLES20.glVertexAttribPointer(aTex, 2, GLES20.GL_FLOAT, false, 32, buf);
    }

    private void part(float x, float y, float z, float sx, float sy, float sz, float r, float g, float b) {
        Matrix.setIdentityM(model, 0);
        Matrix.rotateM(model, 0, rotX, 1, 0, 0);
        Matrix.rotateM(model, 0, rotY, 0, 1, 0);
        Matrix.translateM(model, 0, x, y, z);
        Matrix.scaleM(model, 0, sx, sy, sz);
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);
        GLES20.glUniformMatrix4fv(uMVP, 1, false, mvp, 0);
        GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0);
        GLES20.glUniform3f(uColor, r, g, b);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36);
    }

    private OnlineGuard onlineGuard;

    @Override protected void onResume() {
        super.onResume();
        glView.onResume();
        if (onlineGuard == null) onlineGuard = new OnlineGuard(this, null);
        onlineGuard.start();
    }
    @Override protected void onPause() {
        if (onlineGuard != null) onlineGuard.stop();
        super.onPause();
        glView.onPause();
    }
}
