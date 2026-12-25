package com.standoff.casesim;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.opengl.Matrix;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * DRAVEN v3.1.0 Native OpenGL ES 2.0 + C++17 NDK Match Activity.
 * - Real in-match loading screen verifying Firebase server + loading high-detail .obj models & PBR textures from cache.
 * - Classic Standoff 2 CT / T Team Selection INSIDE the match (only after server connection succeeds!).
 * - Renders REAL triangulated Wavefront .obj weapon/map meshes with normals & UVs (plus C++ PBR skin textures!).
 * - Full Standoff 2 mobile buttons: Joystick, Silent Walk, Fire, Scope, Jump, Crouch, Reload, Inspect, Grenade, Weapon Slots, Pause/Settings Gear.
 * - Bots/targets ONLY spawn in Training Arena ("training").
 */
public final class Play3DActivity extends Activity {
    private Storage storage;
    private GameCatalog.MapDef mapDef;
    private GameCatalog.ModeDef modeDef;
    private boolean isTraining;
    private OnlineGuard onlineGuard;
    private GLSurfaceView glView;
    private ArenaRenderer renderer;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private long startTimeMs;

    private FrameLayout root;
    private FrameLayout loadingOverlay;
    private FrameLayout teamSelectOverlay;
    private FrameLayout inMatchSettingsOverlay;
    private FrameLayout hudContainer;

    private TextView hudInfoTv, ammoTv, pingTv, centerMsgTv, modeBadgeTv, teamBadgeTv;
    private View scopeOverlay;
    private View joyKnob;
    private CrosshairView crosshairView;

    private int selectedTeam = -1; // -1 = unselected, 0 = CT, 1 = T
    private volatile boolean matchReady = false;

    private static final String[] WEAPON_NAMES = {"AKR-12", "M4A1-S", "AWM", "Deagle", "USP-S", "P90", "SM1014", "Karambit"};
    private static final String[] WEAPON_OBJ = {
        "models/akr12.obj", "models/m4a1.obj", "models/awm.obj", "models/deagle.obj",
        "models/usp.obj", "models/p90.obj", "models/sm1014.obj", "models/karambit.obj"
    };
    private static final int[] WEAPON_SLOTS_CT = {1, 2, 4, 7};
    private static final int[] WEAPON_SLOTS_T = {0, 2, 3, 7};
    private LinearLayout botBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        if (!CacheManager.isCacheReady(this)) {
            Toast.makeText(this, "Без реального кэша запуск матча запрещён.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        storage = new Storage(this);
        SoundFx.muted = storage.muted;
        SoundFx.initFromCache(this);

        String modeId = getIntent().getStringExtra("modeId");
        String mapId = getIntent().getStringExtra("mapId");
        modeDef = GameCatalog.findMode(modeId != null ? modeId : storage.selectedModeId);
        mapDef = GameCatalog.findMap(mapId != null ? mapId : storage.selectedMapId);
        isTraining = "training".equals(modeDef.id);
        startTimeMs = System.currentTimeMillis();

        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        glView = new GLSurfaceView(this);
        glView.setEGLContextClientVersion(2);
        renderer = new ArenaRenderer(this, storage, mapDef, isTraining);
        glView.setRenderer(renderer);
        glView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        root.addView(glView, match());

        scopeOverlay = new ScopeOverlayView(this);
        scopeOverlay.setVisibility(View.GONE);
        root.addView(scopeOverlay, match());

        crosshairView = new CrosshairView(this, storage);
        root.addView(crosshairView, match());

        hudContainer = new FrameLayout(this);
        hudContainer.setVisibility(View.GONE);
        buildHud(hudContainer);
        root.addView(hudContainer, match());

        teamSelectOverlay = buildTeamSelectOverlay();
        teamSelectOverlay.setVisibility(View.GONE);
        root.addView(teamSelectOverlay, match());

        inMatchSettingsOverlay = buildInMatchSettingsOverlay();
        inMatchSettingsOverlay.setVisibility(View.GONE);
        root.addView(inMatchSettingsOverlay, match());

        loadingOverlay = buildMatchLoadingOverlay();
        root.addView(loadingOverlay, match());

        setContentView(root);

        onlineGuard = new OnlineGuard(this, new OnlineGuard.StatusListener() {
            @Override
            public void onPingUpdated(boolean online, long rttMs) {
                if (pingTv != null) {
                    pingTv.setText(online ? ("PING " + rttMs + " ms") : "OFFLINE");
                    pingTv.setTextColor(online ? (rttMs < 140 ? 0xFF4ADE80 : 0xFFFBBF24) : 0xFFEF4444);
                }
            }
        });

        startMatchLoadingPipeline();
        uiHandler.post(hudRefresher);
    }

    // ========================== 1. REAL MATCH LOADER ==========================
    private ProgressBar loadPb;
    private TextView loadPctTv, loadDetailTv;

    private FrameLayout buildMatchLoadingOverlay() {
        FrameLayout fl = new FrameLayout(this);
        fl.setClickable(true);
        ImageView bg = new ImageView(this);
        bg.setImageResource(mapDef.bgRes);
        bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        fl.addView(bg, match());
        View dim = new View(this);
        dim.setBackgroundColor(0xD8070B12);
        fl.addView(dim, match());

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(dp(28), dp(24), dp(28), dp(24));

        col.addView(tv(modeDef.title.toUpperCase() + " (" + modeDef.format + ")", 0xFFF5A623, 13, true));
        col.addView(tv(mapDef.name.toUpperCase(), Color.WHITE, 34, true));
        col.addView(tv(mapDef.desc, 0xFFCBD5E1, 12, false), mb(wrap(), 20));

        loadPb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        loadPb.setMax(100);
        col.addView(loadPb, mb(new LinearLayout.LayoutParams(dp(440), dp(12)), 10));

        loadPctTv = tv("0% · Подключение к серверу матча...", Color.WHITE, 13, true);
        col.addView(loadPctTv);
        loadDetailTv = tv("Проверка соединения и кэша...", 0xFF94A3B8, 11, false);
        col.addView(loadDetailTv);

        fl.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        return fl;
    }

    private void startMatchLoadingPipeline() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final FirebaseServer.PingResult ping = FirebaseServer.pingServer(Play3DActivity.this, 5000);
                if (!ping.online) {
                    uiHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            loadPctTv.setText("Ошибка подключения к серверу");
                            loadDetailTv.setText(ping.error != null ? ping.error : "Нет интернета");
                            if (onlineGuard != null) onlineGuard.runCheckNow();
                        }
                    });
                    return;
                }
                setLoad(20, "Подключено к серверу (" + ping.rttMs + " ms)", "Загрузка C++ движка карты...");

                if (NativeEngine.isLoaded()) {
                    NativeEngine.nativeLoadMap(mapDef.id);
                }
                setLoad(45, "Геометрия C++ готова", "Загрузка детализированных .obj моделей оружия...");

                // Preload ALL 8 high-detail .obj weapon models from cache!
                int objOk = 0;
                for (int i = 0; i < WEAPON_OBJ.length; i++) {
                    File f = CacheManager.getAssetFile(Play3DActivity.this, WEAPON_OBJ[i]);
                    if (f.isFile()) {
                        ObjMesh m = ObjMesh.loadScaled(f, i == 7 ? 0.34f : (i == 2 ? 1.15f : (i == 3 || i == 4 ? 0.38f : 0.86f)));
                        if (m != null) {
                            renderer.weaponObjMeshes[i] = m;
                            objOk++;
                        }
                    }
                }
                final int loadedObj = objOk;
                setLoad(78, "Загружено 3D-моделей оружия: " + loadedObj + " / " + WEAPON_OBJ.length, "Загрузка 3D-карты " + mapDef.name + "...");

                // Preload biome map .obj if present
                File mapObjFile = CacheManager.getAssetFile(Play3DActivity.this, "models/map_" + mapDef.id + ".obj");
                if (mapObjFile.isFile()) {
                    renderer.mapObjMesh = ObjMesh.loadWorldMesh(mapObjFile);
                }

                // Preload real PBR texture from cache if present
                File biomeBmp = CacheManager.getAssetFile(Play3DActivity.this, "textures/biomes/biome_" + (Math.abs(mapDef.id.hashCode()) % 16) + "_albedo.bmp");
                if (biomeBmp.isFile()) {
                    renderer.cachedBiomeBmp = BitmapFactory.decodeFile(biomeBmp.getAbsolutePath());
                }

                setLoad(100, "Готово! Открытие выбора команды...", "Подключено к серверу Firebase");
                try { Thread.sleep(220); } catch (InterruptedException ignored) {}

                uiHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        matchReady = true;
                        loadingOverlay.setVisibility(View.GONE);
                        teamSelectOverlay.setVisibility(View.VISIBLE);
                        teamSelectOverlay.bringToFront();
                    }
                });
            }
        }).start();
    }

    private void setLoad(final int pct, final String title, final String detail) {
        uiHandler.post(new Runnable() {
            @Override
            public void run() {
                loadPb.setProgress(pct);
                loadPctTv.setText(pct + "% · " + title);
                loadDetailTv.setText(detail);
            }
        });
    }

    // ========================== 2. IN-MATCH TEAM SELECT (CT vs T) ==========================
    private FrameLayout buildTeamSelectOverlay() {
        FrameLayout fl = new FrameLayout(this);
        fl.setBackgroundColor(0xEE070B12);
        fl.setClickable(true);

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setPadding(dp(24), dp(16), dp(24), dp(16));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(tv("ВЫБОР КОМАНДЫ · " + mapDef.name.toUpperCase() + " (" + modeDef.title + ")", Color.WHITE, 18, true),
            new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button exit = makeBtn("ВЫЙТИ В МЕНЮ", 0xFF7F1D1D, Color.WHITE);
        exit.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { finishMatchAndExit(); } });
        top.addView(exit, new LinearLayout.LayoutParams(dp(130), dp(36)));
        shell.addView(top, mb(matchW(ViewGroup.LayoutParams.WRAP_CONTENT), 14));

        LinearLayout cards = new LinearLayout(this);
        cards.setOrientation(LinearLayout.HORIZONTAL);

        // CT CARD (Blue)
        cards.addView(makeTeamCard(0, "СПЕЦНАЗ (CT)", "Оборона · M4A1-S / USP-S", R.drawable.operator_ct, 0xFF38BDF8),
            mr(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f), 14));
        // T CARD (Amber)
        cards.addView(makeTeamCard(1, "НАЁМНИКИ (T)", "Атака · AKR-12 / Deagle", R.drawable.operator_t, 0xFFF5A623),
            new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        shell.addView(cards, mb(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f), 12));

        Button autoBtn = makeBtn("АВТО-ВЫБОР КОМАНДЫ", 0xFF1E293B, Color.WHITE);
        autoBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { joinTeam(new Random().nextInt(2)); }
        });
        shell.addView(autoBtn, matchW(dp(42)));

        fl.addView(shell, match());
        return fl;
    }

    private View makeTeamCard(final int teamId, String title, String sub, int imgRes, int accent) {
        FrameLayout card = new FrameLayout(this);
        card.setBackground(roundRect(0xFF111824, 10, accent, 2f));
        ImageView iv = new ImageView(this);
        iv.setImageResource(imgRes);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        card.addView(iv, match());
        View grad = new View(this);
        grad.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, new int[]{0xF2070B12, 0x11070B12}));
        card.addView(grad, match());

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(18), dp(14), dp(18), dp(14));
        info.addView(tv(title, accent, 22, true));
        info.addView(tv(sub, 0xFFE2E8F0, 12, false));
        info.addView(tv(isTraining ? "Полигон · Соло" : "Игроков: 0 / 5 (онлайн, без ботов)", 0xFF94A3B8, 11, true));
        card.addView(info, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));

        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { joinTeam(teamId); }
        });
        return card;
    }

    private void joinTeam(int teamId) {
        selectedTeam = teamId;
        SoundFx.playClick();
        teamSelectOverlay.setVisibility(View.GONE);
        hudContainer.setVisibility(View.VISIBLE);

        // Apply faction spawn & loadout from C++ engine!
        renderer.setTeam(teamId);
        teamBadgeTv.setText(teamId == 0 ? "CT" : "T");
        teamBadgeTv.setTextColor(teamId == 0 ? 0xFF38BDF8 : 0xFFF5A623);

        rebuildWeaponBar();
        updateScopeUi();
        updateAmmoUi();

        String arch = NativeEngine.isLoaded() ? NativeEngine.nativeGetMapArchetype() : "";
        showBanner((teamId == 0 ? "СПЕЦНАЗ" : "НАЁМНИКИ") + " · " + mapDef.name + " (" + arch + ")");
        SoundFx.startAmbient(this, NativeEngine.isLoaded() ? NativeEngine.nativeGetMapSurface() : "sand");
    }

    // ========================== 3. STANDOFF 2 MOBILE HUD ==========================
    private void buildHud(FrameLayout parent) {
        // Touch Look zone (behind buttons)
        View lookLayer = new View(this);
        lookLayer.setOnTouchListener(new View.OnTouchListener() {
            private float lastX, lastY;
            private int activeId = -1;
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                int act = e.getActionMasked();
                int idx = e.getActionIndex();
                if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_POINTER_DOWN) {
                    if (activeId == -1) {
                        activeId = e.getPointerId(idx);
                        lastX = e.getX(idx);
                        lastY = e.getY(idx);
                    }
                } else if (act == MotionEvent.ACTION_MOVE) {
                    int pIdx = e.findPointerIndex(activeId);
                    if (pIdx >= 0) {
                        float dx = e.getX(pIdx) - lastX;
                        float dy = e.getY(pIdx) - lastY;
                        lastX = e.getX(pIdx);
                        lastY = e.getY(pIdx);
                        float sens = renderer.scoped ? storage.scopeSensitivity : storage.sensitivity;
                        renderer.yaw -= dx * 0.24f * sens;
                        renderer.pitch = Math.max(-72f, Math.min(72f, renderer.pitch - dy * 0.20f * sens));
                    }
                } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_POINTER_UP || act == MotionEvent.ACTION_CANCEL) {
                    if (e.getPointerId(idx) == activeId) activeId = -1;
                }
                return true;
            }
        });
        parent.addView(lookLayer, match());

        // Top HUD Strip
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(10), dp(6), dp(10), dp(6));

        teamBadgeTv = pill("CT", 0xDD0D131C, 0xFF38BDF8);
        top.addView(teamBadgeTv);
        modeBadgeTv = pill(modeDef.shortName + " · " + mapDef.name, 0xCC0D131C, 0xFFF5A623);
        top.addView(modeBadgeTv, ml(wrap(), 6));
        pingTv = pill("PING —", 0xCC0D131C, 0xFF4ADE80);
        top.addView(pingTv, ml(wrap(), 6));

        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        hudInfoTv = pill(isTraining ? "ПОЛИГОН" : "ОНЛАЙН КАРТА", 0xCC0D131C, Color.WHITE);
        top.addView(hudInfoTv);

        // Standoff 2 Settings Gear Button
        Button gearBtn = makeBtn("⚙", 0xDD16202E, Color.WHITE);
        gearBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        gearBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { inMatchSettingsOverlay.setVisibility(View.VISIBLE); inMatchSettingsOverlay.bringToFront(); }
        });
        top.addView(gearBtn, ml(new LinearLayout.LayoutParams(dp(40), dp(34)), 6));
        parent.addView(top, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));

        centerMsgTv = tv("", 0xFFFBBF24, 15, true);
        centerMsgTv.setShadowLayer(4, 0, 2, Color.BLACK);
        FrameLayout.LayoutParams cmLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        cmLp.topMargin = dp(52);
        parent.addView(centerMsgTv, cmLp);

        // All Standoff 2 Mobile Controls positioned from Storage
        final int sw = getResources().getDisplayMetrics().widthPixels;
        final int sh = getResources().getDisplayMetrics().heightPixels;
        final float sc = Math.max(0.65f, Math.min(1.45f, storage.hudScale));
        final float alpha = Math.max(0.35f, Math.min(1.0f, storage.hudAlpha));

        // Left Joystick
        int joySize = dp(126 * sc);
        FrameLayout joyBase = new FrameLayout(this);
        joyBase.setAlpha(alpha);
        GradientDrawable jBg = new GradientDrawable();
        jBg.setShape(GradientDrawable.OVAL);
        jBg.setColor(0x330F172A);
        jBg.setStroke(dp(2), 0x88FFFFFF);
        joyBase.setBackground(jBg);
        joyKnob = new View(this);
        GradientDrawable kBg = new GradientDrawable();
        kBg.setShape(GradientDrawable.OVAL);
        kBg.setColor(0xAAF5A623);
        joyKnob.setBackground(kBg);
        int knobSize = dp(48 * sc);
        joyBase.addView(joyKnob, new FrameLayout.LayoutParams(knobSize, knobSize, Gravity.CENTER));
        joyBase.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                float cx = v.getWidth() * 0.5f, cy = v.getHeight() * 0.5f;
                float maxR = v.getWidth() * 0.36f;
                int act = e.getActionMasked();
                if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_MOVE) {
                    float dx = e.getX() - cx, dy = e.getY() - cy;
                    float dist = (float) Math.hypot(dx, dy);
                    if (dist > maxR && dist > 0) { dx = dx / dist * maxR; dy = dy / dist * maxR; }
                    joyKnob.setTranslationX(dx);
                    joyKnob.setTranslationY(dy);
                    renderer.moveX = dx / maxR;
                    renderer.moveZ = dy / maxR;
                } else {
                    joyKnob.setTranslationX(0);
                    joyKnob.setTranslationY(0);
                    renderer.moveX = 0;
                    renderer.moveZ = 0;
                }
                return true;
            }
        });
        placeCentered(parent, joyBase, storage.joyX * sw, storage.joyY * sh, joySize, joySize);

        // Silent Walk button
        final Button walkBtn = circleBtn("ШАГ", 0xAA1E293B, 0xAAFFFFFF, Color.WHITE, alpha);
        walkBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                renderer.walking = !renderer.walking;
                walkBtn.setTextColor(renderer.walking ? 0xFFF5A623 : Color.WHITE);
            }
        });
        placeCentered(parent, walkBtn, storage.walkX * sw, storage.walkY * sh, dp(50 * sc), dp(50 * sc));

        // Grenade button
        Button nadeBtn = circleBtn("ГРН", 0xAA1E293B, 0xAAEF4444, 0xFFFCA5A5, alpha);
        nadeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                SoundFx.playGunshot(true);
                showBanner("ГРАНАТА БРОШЕНА");
            }
        });
        placeCentered(parent, nadeBtn, storage.nadeX * sw, storage.nadeY * sh, dp(50 * sc), dp(50 * sc));

        // Fire button
        Button fireBtn = circleBtn("ОГОНЬ", 0xCCF5A623, 0xFFFFFFFF, 0xFF0A0F16, alpha);
        fireBtn.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) { renderer.firing = true; renderer.triggerShot(); }
                else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) renderer.firing = false;
                return true;
            }
        });
        placeCentered(parent, fireBtn, storage.fireX * sw, storage.fireY * sh, dp(82 * sc), dp(82 * sc));

        // Jump, Crouch, Reload, Scope, Inspect
        int bSz = dp(54 * sc);
        Button jumpBtn = circleBtn("ПРЫЖ", 0xAA1E293B, 0xAAFFFFFF, Color.WHITE, alpha);
        jumpBtn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { renderer.jump(); } });
        placeCentered(parent, jumpBtn, storage.jumpX * sw, storage.jumpY * sh, bSz, bSz);

        final Button crouchBtn = circleBtn("ПРИС", 0xAA1E293B, 0xAAFFFFFF, Color.WHITE, alpha);
        crouchBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                renderer.crouched = !renderer.crouched;
                crouchBtn.setText(renderer.crouched ? "СТОЙ" : "ПРИС");
            }
        });
        placeCentered(parent, crouchBtn, storage.crouchX * sw, storage.crouchY * sh, bSz, bSz);

        Button reloadBtn = circleBtn("R", 0xAA1E293B, 0xAAF5A623, 0xFFF5A623, alpha);
        reloadBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { renderer.reload(); showBanner("ПЕРЕЗАРЯДКА..."); }
        });
        placeCentered(parent, reloadBtn, storage.reloadX * sw, storage.reloadY * sh, bSz, bSz);

        Button scopeBtn = circleBtn("ПРЦ", 0xAA1E293B, 0xAA38BDF8, 0xFF38BDF8, alpha);
        scopeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { renderer.scoped = !renderer.scoped; updateScopeUi(); }
        });
        placeCentered(parent, scopeBtn, storage.scopeX * sw, storage.scopeY * sh, dp(50 * sc), dp(50 * sc));

        Button inspectBtn = circleBtn("ОСМ", 0xAA1E293B, 0xAA4ADE80, 0xFF4ADE80, alpha);
        inspectBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                renderer.inspectTimer = 1.6f;
                SoundFx.playClick();
                showBanner("ОСМОТР ОРУЖИЯ");
            }
        });
        placeCentered(parent, inspectBtn, storage.inspectX * sw, storage.inspectY * sh, dp(48 * sc), dp(48 * sc));

        // Bottom Weapon Bar
        botBar = new LinearLayout(this);
        botBar.setOrientation(LinearLayout.HORIZONTAL);
        botBar.setGravity(Gravity.CENTER_VERTICAL);
        botBar.setPadding(dp(10), dp(6), dp(10), dp(10));
        ammoTv = pill("AKR-12 · 30 / 90", 0xDD0D131C, 0xFFF5A623);
        botBar.addView(ammoTv);
        parent.addView(botBar, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
    }

    private void rebuildWeaponBar() {
        while (botBar.getChildCount() > 1) botBar.removeViewAt(1);
        int[] slots = (selectedTeam == 0) ? WEAPON_SLOTS_CT : WEAPON_SLOTS_T;
        for (final int wId : slots) {
            Button wb = makeBtn(WEAPON_NAMES[wId], 0xCC16202E, Color.WHITE);
            wb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            wb.setPadding(dp(10), 0, dp(10), 0);
            wb.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    renderer.switchWeapon(wId);
                    SoundFx.playClick();
                    updateScopeUi();
                    updateAmmoUi();
                }
            });
            botBar.addView(wb, ml(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32)), 6));
        }
    }

    // ========================== 4. IN-MATCH STANDOFF 2 SETTINGS OVERLAY ==========================
    private FrameLayout buildInMatchSettingsOverlay() {
        final FrameLayout fl = new FrameLayout(this);
        fl.setBackgroundColor(0xEE080C12);
        fl.setClickable(true);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(22), dp(18), dp(22), dp(18));
        card.setBackground(roundRect(0xFF141C28, 10, 0xFFF5A623, 1.5f));

        card.addView(tv("НАСТРОЙКИ МАТЧА (STANDOFF STYLE)", Color.WHITE, 16, true), mb(wrap(), 12));

        final TextView sTv = tv(String.format(Locale.US, "Чувствительность: %.2f", storage.sensitivity), 0xFFE2E8F0, 12, true);
        card.addView(sTv);
        SeekBar sSb = new SeekBar(this);
        sSb.setMax(250);
        sSb.setProgress(Math.round(storage.sensitivity * 100));
        sSb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                storage.sensitivity = Math.max(0.2f, p / 100f);
                sTv.setText(String.format(Locale.US, "Чувствительность: %.2f", storage.sensitivity));
                storage.save();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        card.addView(sSb, mb(matchW(ViewGroup.LayoutParams.WRAP_CONTENT), 8));

        final TextView scTv = tv(String.format(Locale.US, "Чувств. в прицеле: %.2f", storage.scopeSensitivity), 0xFFE2E8F0, 12, true);
        card.addView(scTv);
        SeekBar scSb = new SeekBar(this);
        scSb.setMax(150);
        scSb.setProgress(Math.round(storage.scopeSensitivity * 100));
        scSb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                storage.scopeSensitivity = Math.max(0.15f, p / 100f);
                scTv.setText(String.format(Locale.US, "Чувств. в прицеле: %.2f", storage.scopeSensitivity));
                storage.save();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        card.addView(scSb, mb(matchW(ViewGroup.LayoutParams.WRAP_CONTENT), 8));

        final TextView chTv = tv("Размер прицела: " + storage.crosshairSize + " · Зазор: " + storage.crosshairGap, 0xFFE2E8F0, 12, true);
        card.addView(chTv);
        SeekBar chSb = new SeekBar(this);
        chSb.setMax(22);
        chSb.setProgress(storage.crosshairSize);
        chSb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                storage.crosshairSize = Math.max(3, p);
                chTv.setText("Размер прицела: " + storage.crosshairSize + " · Зазор: " + storage.crosshairGap);
                storage.save();
                crosshairView.invalidate();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        card.addView(chSb, mb(matchW(ViewGroup.LayoutParams.WRAP_CONTENT), 12));

        LinearLayout br = new LinearLayout(this);
        br.setOrientation(LinearLayout.HORIZONTAL);
        Button resume = makeBtn("ПРОДОЛЖИТЬ", 0xFFF5A623, 0xFF0A0F16);
        resume.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { fl.setVisibility(View.GONE); } });
        br.addView(resume, mr(new LinearLayout.LayoutParams(0, dp(38), 1f), 6));

        Button swTeam = makeBtn("СМЕНИТЬ КОМАНДУ", 0xFF1E293B, Color.WHITE);
        swTeam.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                fl.setVisibility(View.GONE);
                hudContainer.setVisibility(View.GONE);
                teamSelectOverlay.setVisibility(View.VISIBLE);
                teamSelectOverlay.bringToFront();
            }
        });
        br.addView(swTeam, mr(new LinearLayout.LayoutParams(0, dp(38), 1f), 6));

        Button leave = makeBtn("ВЫЙТИ", 0xFF7F1D1D, Color.WHITE);
        leave.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { finishMatchAndExit(); } });
        br.addView(leave, new LinearLayout.LayoutParams(0, dp(38), 0.7f));
        card.addView(br, matchW(ViewGroup.LayoutParams.WRAP_CONTENT));

        fl.addView(card, new FrameLayout.LayoutParams(dp(470), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        return fl;
    }

    private void updateScopeUi() {
        scopeOverlay.setVisibility((renderer.scoped && renderer.currentWeapon == 2) ? View.VISIBLE : View.GONE);
    }

    private void updateAmmoUi() {
        if (ammoTv == null) return;
        ammoTv.setText(WEAPON_NAMES[renderer.currentWeapon] + " · " + renderer.ammoInMag + " / " + renderer.ammoReserve);
        if (isTraining) {
            hudInfoTv.setText("ПОЛИГОН · МИШЕНИ: " + renderer.matchKills + " (HS: " + renderer.matchHs + ")");
        } else {
            String src = renderer.weaponObjMeshes[renderer.currentWeapon] != null ? "OBJ 3D" : "C++ 3D";
            hudInfoTv.setText(src + " · " + renderer.partCount + " блоков");
        }
    }

    private final Runnable hudRefresher = new Runnable() {
        @Override public void run() {
            if (matchReady) {
                updateAmmoUi();
                if (!renderer.lastEventText.isEmpty()) {
                    showBanner(renderer.lastEventText);
                    renderer.lastEventText = "";
                }
            }
            uiHandler.postDelayed(this, 120);
        }
    };

    private void showBanner(String text) {
        if (centerMsgTv == null) return;
        centerMsgTv.setText(text);
        centerMsgTv.setAlpha(1f);
        centerMsgTv.animate().alpha(0f).setStartDelay(1300).setDuration(600).start();
    }

    private void finishMatchAndExit() {
        SoundFx.stopAmbient();
        if (selectedTeam >= 0) {
            int secs = (int) Math.max(1, (System.currentTimeMillis() - startTimeMs) / 1000L);
            boolean won = isTraining ? (renderer.matchKills >= 5) : (secs >= 20);
            String msg = storage.grantMatchReward(isTraining, renderer.matchKills, renderer.matchHs, won, secs);
            new Thread(new Runnable() { @Override public void run() { FirebaseServer.syncPlayerProfile(storage); } }).start();
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
        }
        finish();
    }

    @Override protected void onResume() { super.onResume(); if (glView != null) glView.onResume(); if (onlineGuard != null) onlineGuard.start(); }
    @Override protected void onPause() { if (onlineGuard != null) onlineGuard.stop(); SoundFx.stopAmbient(); if (glView != null) glView.onPause(); super.onPause(); }
    @Override protected void onDestroy() { uiHandler.removeCallbacks(hudRefresher); SoundFx.stopAmbient(); super.onDestroy(); }

    // ========================== HELPERS ==========================
    private void placeCentered(FrameLayout parent, View child, float cx, float cy, int w, int h) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h);
        lp.leftMargin = Math.round(cx - w * 0.5f);
        lp.topMargin = Math.round(cy - h * 0.5f);
        parent.addView(child, lp);
    }

    private Button circleBtn(String label, int fill, int stroke, int tc, float alpha) {
        Button b = new Button(this);
        b.setText(label); b.setTextColor(tc); b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        b.setTypeface(null, Typeface.BOLD); b.setPadding(0, 0, 0, 0); b.setAlpha(alpha);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL); g.setColor(fill); g.setStroke(dp(1.5f), stroke);
        b.setBackground(g);
        return b;
    }

    private Button makeBtn(String label, int bg, int fg) {
        Button b = new Button(this);
        b.setText(label); b.setTextColor(fg); b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        b.setTypeface(null, Typeface.BOLD); b.setAllCaps(false);
        b.setBackground(roundRect(bg, 6, 0x33FFFFFF, 1));
        return b;
    }

    private TextView pill(String txt, int bg, int tc) {
        TextView v = tv(txt, tc, 11, true);
        v.setPadding(dp(9), dp(4), dp(9), dp(4));
        v.setBackground(roundRect(bg, 5, 0x33FFFFFF, 1));
        return v;
    }

    private TextView tv(String t, int col, float sp, boolean bold) {
        TextView v = new TextView(this); v.setText(t); v.setTextColor(col);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) v.setTypeface(null, Typeface.BOLD);
        return v;
    }

    private GradientDrawable roundRect(int fill, float rad, int stroke, float sw) {
        GradientDrawable g = new GradientDrawable(); g.setColor(fill); g.setCornerRadius(dp(rad));
        if (sw > 0) g.setStroke(dp(sw), stroke);
        return g;
    }

    private FrameLayout.LayoutParams match() { return new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT); }
    private LinearLayout.LayoutParams wrap() { return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT); }
    private LinearLayout.LayoutParams matchW(int h) { return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h); }
    private LinearLayout.LayoutParams mb(LinearLayout.LayoutParams lp, float d) { lp.bottomMargin = dp(d); return lp; }
    private LinearLayout.LayoutParams ml(LinearLayout.LayoutParams lp, float d) { lp.leftMargin = dp(d); return lp; }
    private LinearLayout.LayoutParams mr(LinearLayout.LayoutParams lp, float d) { lp.rightMargin = dp(d); return lp; }
    private int dp(float v) { return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics())); }

    private static final class CrosshairView extends View {
        private final Storage st;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        CrosshairView(Context c, Storage st) { super(c); this.st = st; }
        @Override protected void onDraw(Canvas c) {
            float cx = getWidth() * 0.5f, cy = getHeight() * 0.5f;
            float d = getResources().getDisplayMetrics().density;
            float sz = st.crosshairSize * d, gap = st.crosshairGap * d;
            p.setColor(st.crosshairColor);
            p.setStrokeWidth(Math.max(1.5f, st.crosshairThickness) * d);
            c.drawLine(cx - gap - sz, cy, cx - gap, cy, p);
            c.drawLine(cx + gap, cy, cx + gap + sz, cy, p);
            c.drawLine(cx, cy - gap - sz, cx, cy - gap, p);
            c.drawLine(cx, cy + gap, cx, cy + gap + sz, p);
            c.drawCircle(cx, cy, 2.2f, p);
        }
    }

    private static final class ScopeOverlayView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        ScopeOverlayView(Context c) { super(c); }
        @Override protected void onDraw(Canvas c) {
            float cx = getWidth() * 0.5f, cy = getHeight() * 0.5f;
            float r = Math.min(cx, cy) * 0.85f;
            p.setColor(0xEE000000);
            c.drawRect(0, 0, cx - r, getHeight(), p);
            c.drawRect(cx + r, 0, getWidth(), getHeight(), p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(r * 0.35f);
            c.drawCircle(cx, cy, r * 1.15f, p);
            p.setStyle(Paint.Style.FILL); p.setStrokeWidth(2.5f); p.setColor(0xCC000000);
            c.drawLine(0, cy, getWidth(), cy, p); c.drawLine(cx, 0, cx, getHeight(), p);
            p.setColor(0xFFEF4444); c.drawCircle(cx, cy, 5f, p);
        }
    }

    // ========================== OPENGL ES 2.0 + REAL .OBJ + C++ RENDERER ==========================
    private static final class ArenaRenderer implements GLSurfaceView.Renderer {
        private final Context ctx;
        private final Storage storage;
        private final GameCatalog.MapDef mapDef;
        private final boolean isTraining;

        private int program, aPos, aNorm, aUv, uMvp, uModel, uLightDir, uColor, uTex, uUseTex, uFogColor, uFogStart, uFogEnd;
        private FloatBuffer cubeBuf;
        private int texFloor, texWall, texCrate, texMetal, texSkin, texTarget, texBiome;

        public final ObjMesh[] weaponObjMeshes = new ObjMesh[8];
        public volatile ObjMesh mapObjMesh = null;
        public volatile Bitmap cachedBiomeBmp = null;

        private final float[] proj = new float[16], view = new float[16], vp = new float[16], model = new float[16], mvp = new float[16];
        private float[] mapBoxes = new float[0];
        private float[] currentWeaponMesh = new float[0];
        public volatile int partCount = 0;
        private String surface = "stone";

        float px = 0f, py = 0f, pz = 28f, vy = 0f, yaw = 0f, pitch = 0f;
        volatile float moveX = 0f, moveZ = 0f, inspectTimer = 0f;
        volatile boolean firing = false, crouched = false, walking = false, scoped = false;
        volatile int currentWeapon = 0, ammoInMag = 30, ammoReserve = 90;
        int sprayCount = 0;
        float gunKick = 0f, walkBob = 0f, stepAccum = 0f;
        long lastShotMs = 0, lastFrameNs = 0, reloadUntilMs = 0;

        static final class TargetDummy {
            float x, y, z, baseX, phase; int hp; boolean moving;
            TargetDummy(float x, float y, float z, boolean m, float p) { this.x = x; this.baseX = x; this.y = y; this.z = z; this.moving = m; this.phase = p; this.hp = 100; }
        }
        private final List<TargetDummy> targets = new ArrayList<>();
        volatile int matchKills = 0, matchHs = 0;
        volatile String lastEventText = "";
        private final Random rng = new Random();

        ArenaRenderer(Context ctx, Storage st, GameCatalog.MapDef md, boolean tr) {
            this.ctx = ctx; this.storage = st; this.mapDef = md; this.isTraining = tr;
            if (tr) {
                targets.add(new TargetDummy(-8f, 0f, 25f, false, 0f));
                targets.add(new TargetDummy( 0f, 0f, 25f, false, 0f));
                targets.add(new TargetDummy( 8f, 0f, 25f, false, 0f));
                targets.add(new TargetDummy(-6f, 0f, -2f, true, 0.5f));
                targets.add(new TargetDummy( 6f, 0f, -2f, true, 2.2f));
                targets.add(new TargetDummy(-10f, 0f, -45f, false, 0f));
                targets.add(new TargetDummy( 10f, 0f, -45f, true, 1.4f));
                targets.add(new TargetDummy(  0f, 0f, -70f, false, 0f));
            }
        }

        public void setTeam(int teamId) {
            if (NativeEngine.isLoaded()) {
                float[] sp = NativeEngine.nativeGetTeamSpawn(teamId);
                px = sp[0]; py = sp[1]; pz = sp[2]; yaw = sp[3];
            }
            switchWeapon(teamId == 0 ? 1 : 0);
        }

        public void switchWeapon(int wId) {
            currentWeapon = wId; scoped = false; reloadUntilMs = 0; sprayCount = 0; inspectTimer = 0f;
            if (NativeEngine.isLoaded()) {
                currentWeaponMesh = NativeEngine.nativeGetWeaponMesh(wId);
                float[] b = NativeEngine.nativeComputeBallistics(wId, 0, false, 10f, false, false);
                ammoInMag = (int) b[6]; ammoReserve = ammoInMag * 3;
            }
        }

        public void reload() {
            if (currentWeapon == 7) return;
            long now = System.currentTimeMillis();
            if (now < reloadUntilMs) return;
            SoundFx.playReload();
            reloadUntilMs = now + 1500;
            float[] b = NativeEngine.isLoaded() ? NativeEngine.nativeComputeBallistics(currentWeapon, 0, false, 10f, false, false) : new float[]{30,1,0,0,1,0.1f,30,2};
            ammoInMag = (int) b[6];
        }

        public void jump() { if (vy == 0f) vy = 7.4f; }

        public void triggerShot() {
            long now = System.currentTimeMillis();
            if (now < reloadUntilMs) return;
            float[] bal = NativeEngine.isLoaded()
                ? NativeEngine.nativeComputeBallistics(currentWeapon, sprayCount, false, 20f, scoped, crouched)
                : new float[]{32f, 2f, 0.4f, 0.4f, 1f, 0.11f, 30f, 2f};
            if (now - lastShotMs < Math.max(55L, (long) (bal[5] * 1000f))) return;
            if (currentWeapon != 7 && ammoInMag <= 0) { reload(); return; }
            lastShotMs = now;
            if (currentWeapon != 7) ammoInMag--;
            sprayCount = Math.min(20, sprayCount + 1);
            gunKick = 1.0f;
            pitch = Math.min(72f, pitch + bal[1] * 0.45f);
            yaw += bal[2] * 0.25f;
            SoundFx.playWeaponShot(currentWeapon);

            if (!isTraining) return;

            float eyeY = py + (crouched ? 1.15f : 1.68f);
            float radYaw = (float) Math.toRadians(yaw), radP = (float) Math.toRadians(pitch);
            float dx = (float) (-Math.sin(radYaw) * Math.cos(radP)), dy = (float) Math.sin(radP), dz = (float) (-Math.cos(radYaw) * Math.cos(radP));
            TargetDummy best = null; boolean bestHs = false; float bestDist = 180f;
            for (TargetDummy t : targets) {
                float tx = t.x - px, tz = t.z - pz, dist = (float) Math.hypot(tx, tz);
                if (dist > (currentWeapon == 7 ? 3.8f : 165f)) continue;
                float projT = tx * dx + (t.y + 1.1f - eyeY) * dy + tz * dz;
                if (projT <= 0.4f) continue;
                float lat = (float) Math.hypot(px + dx * projT - t.x, pz + dz * projT - t.z);
                float hy = eyeY + dy * projT;
                boolean hs = (lat < 0.42f && hy >= t.y + 1.48f && hy <= t.y + 2.02f);
                boolean body = (!hs && lat < 0.58f && hy >= t.y && hy < t.y + 1.52f);
                if ((hs || body) && dist < bestDist) {
                    if (!NativeEngine.isLoaded() || !NativeEngine.nativeIsBlocked(px, eyeY, pz, t.x, hs ? t.y + 1.72f : t.y + 1.0f, t.z)) {
                        best = t; bestHs = hs; bestDist = dist;
                    }
                }
            }
            if (best != null) {
                float[] dmg = NativeEngine.isLoaded() ? NativeEngine.nativeComputeBallistics(currentWeapon, sprayCount, bestHs, bestDist, scoped, crouched) : new float[]{bestHs ? 120f : 36f};
                best.hp -= Math.round(dmg[0]);
                SoundFx.playHit(bestHs);
                if (best.hp <= 0) {
                    matchKills++; if (bestHs) matchHs++;
                    lastEventText = bestHs ? ("HEADSHOT! (" + Math.round(bestDist) + " м)") : ("МИШЕНЬ СБИТА (" + Math.round(bestDist) + " м)");
                    best.hp = 100; best.x = best.baseX + (rng.nextFloat() * 6f - 3f);
                }
            }
        }

        @Override public void onSurfaceCreated(GL10 gl, EGLConfig config) {
            int sky = mapDef.skyHex;
            GLES20.glClearColor(Color.red(sky) / 255f, Color.green(sky) / 255f, Color.blue(sky) / 255f, 1f);
            GLES20.glEnable(GLES20.GL_DEPTH_TEST);

            program = GlUtils.createProgram(GlUtils.readAsset(ctx, "shaders/lit.vert"), GlUtils.readAsset(ctx, "shaders/lit.frag"));
            aPos = GLES20.glGetAttribLocation(program, "aPos");
            aNorm = GLES20.glGetAttribLocation(program, "aNormal");
            aUv = GLES20.glGetAttribLocation(program, "aTex");
            uMvp = GLES20.glGetUniformLocation(program, "uMVP");
            uModel = GLES20.glGetUniformLocation(program, "uModel");
            uLightDir = GLES20.glGetUniformLocation(program, "uLightDir");
            uColor = GLES20.glGetUniformLocation(program, "uColor");
            uTex = GLES20.glGetUniformLocation(program, "uTex");
            uUseTex = GLES20.glGetUniformLocation(program, "uUseTex");
            uFogColor = GLES20.glGetUniformLocation(program, "uFogColor");
            uFogStart = GLES20.glGetUniformLocation(program, "uFogStart");
            uFogEnd = GLES20.glGetUniformLocation(program, "uFogEnd");

            cubeBuf = GlUtils.makeCubeBuffer();
            texFloor = GlUtils.createNoiseTileTexture(mapDef.floorHex, 0x33000000);
            texWall = GlUtils.createNoiseTileTexture(mapDef.wallHex, 0x44000000);
            texCrate = GlUtils.createNoiseTileTexture(mapDef.crateHex, 0x66000000);
            texMetal = GlUtils.createNoiseTileTexture(0xFF475569, 0x551E293B);
            texTarget = GlUtils.createNoiseTileTexture(0xFFDC2626, 0xFFFFFFFF);
            texBiome = 0;

            if (NativeEngine.isLoaded()) {
                mapBoxes = NativeEngine.nativeLoadMap(mapDef.id);
                partCount = mapBoxes.length / 7;
                surface = NativeEngine.nativeGetMapSurface();
                currentWeaponMesh = NativeEngine.nativeGetWeaponMesh(currentWeapon);
                Models.SkinDef eq = Models.findSkin(storage.equippedSkinId);
                byte[] rgba = NativeEngine.nativeGenerateSkinRGBA(Math.abs(eq.id.hashCode()) % 8, eq.accentA, eq.accentB, eq.id.hashCode(), 256);
                texSkin = uploadRgba(rgba, 256);
            } else {
                texSkin = GlUtils.createNoiseTileTexture(0xFFF5A623, 0xFF1F2937);
            }
            lastFrameNs = System.nanoTime();
        }

        private int uploadRgba(byte[] rgba, int sz) {
            Bitmap b = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888);
            b.copyPixelsFromBuffer(ByteBuffer.wrap(rgba));
            return uploadBmp(b, true);
        }

        private int uploadBmp(Bitmap bmp, boolean recycle) {
            int[] t = new int[1];
            GLES20.glGenTextures(1, t, 0);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t[0]);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT);
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0);
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D);
            if (recycle) bmp.recycle();
            return t[0];
        }

        @Override public void onSurfaceChanged(GL10 gl, int w, int h) {
            GLES20.glViewport(0, 0, w, h);
            Matrix.perspectiveM(proj, 0, storage.fov, (float) w / Math.max(1, h), 0.05f, 240f);
        }

        @Override public void onDrawFrame(GL10 gl) {
            long nowNs = System.nanoTime();
            float dt = Math.min(0.05f, Math.max(0.001f, (nowNs - lastFrameNs) / 1_000_000_000f));
            lastFrameNs = nowNs;

            if (cachedBiomeBmp != null && texBiome == 0) {
                texBiome = uploadBmp(cachedBiomeBmp, true);
                cachedBiomeBmp = null;
            }

            int[] vpArr = new int[4]; GLES20.glGetIntegerv(GLES20.GL_VIEWPORT, vpArr, 0);
            float fov = (scoped && currentWeapon == 2) ? 22f : Math.max(58f, Math.min(95f, storage.fov));
            Matrix.perspectiveM(proj, 0, fov, (float) vpArr[2] / Math.max(1, vpArr[3]), 0.05f, 240f);

            if (firing && currentWeapon != 2 && currentWeapon != 3 && currentWeapon != 4 && currentWeapon != 7) triggerShot();
            else if (!firing && System.currentTimeMillis() - lastShotMs > 260) sprayCount = 0;

            gunKick = Math.max(0f, gunKick - dt * 6.5f);
            if (inspectTimer > 0f) inspectTimer = Math.max(0f, inspectTimer - dt);

            float spd = (crouched ? 3.8f : (walking ? 4.4f : 7.8f)) * dt;
            float rad = (float) Math.toRadians(yaw);
            float fx = (float) -Math.sin(rad), fz = (float) -Math.cos(rad), rx = (float) Math.cos(rad), rz = (float) -Math.sin(rad);
            float reqX = px + (rx * moveX - fx * moveZ) * spd, reqZ = pz + (rz * moveX - fz * moveZ) * spd;
            float groundY = 0f;
            if (NativeEngine.isLoaded()) {
                float[] res = NativeEngine.nativeResolveMove(px, py, pz, reqX, reqZ, 0.55f);
                px = res[0]; groundY = res[1]; pz = res[2];
            } else {
                px = Math.max(-32f, Math.min(32f, reqX)); pz = Math.max(-32f, Math.min(32f, reqZ));
            }

            if (Math.abs(moveX) > 0.1f || Math.abs(moveZ) > 0.1f) {
                walkBob += dt * (walking || crouched ? 6f : 10.5f);
                if (!walking && !crouched) {
                    stepAccum += dt * 2.6f;
                    if (stepAccum >= 1.0f && py <= groundY + 0.08f) { stepAccum = 0f; SoundFx.playFootstep(surface); }
                }
            }
            vy -= 19.5f * dt; py += vy * dt;
            if (py <= groundY) { py = groundY; vy = 0f; }

            float eyeY = py + (crouched ? 1.15f : 1.68f) + (float) Math.sin(walkBob) * 0.025f;
            float radP = (float) Math.toRadians(pitch);
            Matrix.setLookAtM(view, 0, px, eyeY, pz, px + (float) (-Math.sin(rad) * Math.cos(radP)), eyeY + (float) Math.sin(radP), pz + (float) (-Math.cos(rad) * Math.cos(radP)), 0, 1, 0);
            Matrix.multiplyMM(vp, 0, proj, 0, view, 0);

            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
            GLES20.glUseProgram(program);
            GLES20.glUniform3f(uLightDir, 0.45f, 0.85f, 0.35f);
            GLES20.glUniform1f(uUseTex, 1.0f);
            int skyC = mapDef.skyHex;
            GLES20.glUniform3f(uFogColor, Color.red(skyC) / 255f, Color.green(skyC) / 255f, Color.blue(skyC) / 255f);
            GLES20.glUniform1f(uFogStart, 36f);
            GLES20.glUniform1f(uFogEnd, 148f);

            // Render C++ world collision architecture textured with real biome BMP from cache!
            bindBuf(cubeBuf);
            int wallTex = texBiome != 0 ? texBiome : texWall;
            for (int i = 0; i < mapBoxes.length; i += 7) {
                int tag = (int) mapBoxes[i + 6];
                int tex = (tag == 0 || tag == 3) ? texFloor : (tag == 2 ? texCrate : (tag == 4 || tag == 6 ? texMetal : wallTex));
                float r = 1f, g = 1f, b = 1f;
                if (tag == 7) { tex = texCrate; r = 0.96f; g = 0.62f; b = 0.14f; }
                drawCube(mapBoxes[i], mapBoxes[i + 1], mapBoxes[i + 2], mapBoxes[i + 3], mapBoxes[i + 4], mapBoxes[i + 5], tex, r, g, b);
            }

            if (isTraining) {
                float tNow = nowNs / 1_000_000_000f;
                for (TargetDummy t : targets) {
                    if (t.moving) t.x = t.baseX + (float) Math.sin(tNow * 1.4f + t.phase) * 5.0f;
                    drawCube(t.x, t.y + 0.85f, t.z, 0.72f, 1.35f, 0.28f, texMetal, 0.25f, 0.30f, 0.38f);
                    drawCube(t.x, t.y + 1.74f, t.z, 0.44f, 0.44f, 0.32f, texTarget, 1.0f, 0.25f, 0.25f);
                    drawCube(t.x, t.y + 0.15f, t.z, 0.9f, 0.3f, 0.6f, texCrate, 0.5f, 0.4f, 0.3f);
                }
            }

            // Render REAL detailed .obj weapon viewmodel (with PBR skin texture!) when available
            if (!(scoped && currentWeapon == 2)) {
                GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT);
                float[] id = new float[16]; Matrix.setIdentityM(id, 0);
                Matrix.multiplyMM(vp, 0, proj, 0, id, 0);
                GLES20.glUniform1f(uFogStart, 1000f);
                GLES20.glUniform1f(uFogEnd, 2000f);

                float inspYaw = inspectTimer > 0f ? (float) Math.sin(inspectTimer * 3.9f) * 42f : 0f;
                float inspRoll = inspectTimer > 0f ? (float) Math.sin(inspectTimer * 3.9f) * 18f : 0f;

                ObjMesh obj = weaponObjMeshes[currentWeapon];
                if (obj != null) {
                    bindBuf(obj.buffer);
                    Matrix.setIdentityM(model, 0);
                    Matrix.translateM(model, 0, 0.26f, -0.22f + (float) Math.sin(walkBob * 2) * 0.008f, -0.58f + gunKick * 0.075f);
                    Matrix.rotateM(model, 0, gunKick * 7.5f, 1, 0, 0);
                    Matrix.rotateM(model, 0, 82f + inspYaw, 0, 1, 0);
                    Matrix.rotateM(model, 0, inspRoll, 0, 0, 1);
                    Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);
                    GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0);
                    GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0);
                    GLES20.glUniform3f(uColor, 1f, 1f, 1f);
                    GLES20.glUniform1f(uUseTex, 1.0f);
                    GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
                    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texSkin);
                    GLES20.glUniform1i(uTex, 0);
                    GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, obj.vertexCount);
                } else if (currentWeaponMesh.length > 0) {
                    bindBuf(cubeBuf);
                    for (int i = 0; i < currentWeaponMesh.length; i += 7) {
                        int mTag = (int) currentWeaponMesh[i + 6];
                        Matrix.setIdentityM(model, 0);
                        Matrix.translateM(model, 0, 0.25f, -0.22f, -0.52f + gunKick * 0.075f);
                        Matrix.rotateM(model, 0, gunKick * 7.5f, 1, 0, 0);
                        Matrix.rotateM(model, 0, -6f + inspYaw, 0, 1, 0);
                        Matrix.translateM(model, 0, currentWeaponMesh[i], currentWeaponMesh[i + 1], currentWeaponMesh[i + 2]);
                        Matrix.scaleM(model, 0, currentWeaponMesh[i + 3], currentWeaponMesh[i + 4], currentWeaponMesh[i + 5]);
                        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);
                        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0);
                        GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0);
                        float cr = mTag == 4 ? 0.96f : (mTag == 2 ? 0.68f : (mTag == 0 ? 1f : 0.22f));
                        float cg = mTag == 4 ? 0.70f : (mTag == 2 ? 0.70f : (mTag == 0 ? 1f : 0.24f));
                        float cb = mTag == 4 ? 0.18f : (mTag == 2 ? 0.74f : (mTag == 0 ? 1f : 0.28f));
                        GLES20.glUniform3f(uColor, cr, cg, cb);
                        GLES20.glUniform1f(uUseTex, mTag == 0 ? 1f : 0f);
                        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
                        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, mTag == 0 ? texSkin : texMetal);
                        GLES20.glUniform1i(uTex, 0);
                        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36);
                    }
                }
            }
        }

        private void bindBuf(FloatBuffer b) {
            b.position(0);
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 32, b);
            GLES20.glEnableVertexAttribArray(aPos);
            b.position(3);
            GLES20.glVertexAttribPointer(aNorm, 3, GLES20.GL_FLOAT, false, 32, b);
            GLES20.glEnableVertexAttribArray(aNorm);
            b.position(6);
            GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, 32, b);
            GLES20.glEnableVertexAttribArray(aUv);
        }

        private void drawCube(float cx, float cy, float cz, float sx, float sy, float sz, int tex, float r, float g, float b) {
            Matrix.setIdentityM(model, 0);
            Matrix.translateM(model, 0, cx, cy, cz);
            Matrix.scaleM(model, 0, sx, sy, sz);
            Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);
            GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0);
            GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0);
            GLES20.glUniform3f(uColor, r, g, b);
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex);
            GLES20.glUniform1i(uTex, 0);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36);
        }
    }
}
