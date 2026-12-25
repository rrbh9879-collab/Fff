package com.standoff.casesim;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * DRAVEN v3.0.0 — Classic Standoff 2 (Season 8–9) landscape menu.
 * - Real speed-calculated 0→100% launch loader on EVERY start.
 * - Real Firebase Auth REST (Email/Password) — ZERO fake Google dialog.
 * - Real Firestore REST friend lookup by ID — ZERO fake friends.
 * - Mandatory online guard ("Потеряно соединение с сервером" + "Выйти").
 * - Mandatory game cache download gate before playing.
 * - Dedicated Mode Picker behind "ИГРАТЬ" (16 modes, 48 distinct C++ maps with artwork).
 * - Standoff 2-style Profile (Level, XP, MMR, Rank, Medals, K/D, HS%, Winrate).
 * - Hard gold economy (NO free +100 gold button!).
 * - Interactive Phone Touch HUD Layout Editor inside Settings.
 */
public final class MainActivity extends Activity {
    private Storage storage;
    private OnlineGuard onlineGuard;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Random rng = new Random();

    private FrameLayout rootFrame;
    private FrameLayout contentArea;
    private TextView topGoldTv, topSilverTv, topPingTv, topNickTv, topRankTv;
    private int currentTab = 0; // 0=Home, 1=Profile, 2=Inventory, 3=Shop, 4=Friends, 5=Settings
    private final List<TextView> railBtns = new ArrayList<>();
    private String invFilter = "ALL"; // ALL, RIFLES, KNIVES, PISTOLS
    private boolean ctOperatorShown = true;
    private boolean cacheGateActive = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);

        storage = new Storage(this);
        SoundFx.muted = storage.muted;

        rootFrame = new FrameLayout(this);
        rootFrame.setBackgroundColor(0xFF0A0F16);
        setContentView(rootFrame);

        // Step 1: Real speed-measured 0→100% launch loader on EVERY start!
        showLaunchLoader();

        onlineGuard = new OnlineGuard(this, new OnlineGuard.StatusListener() {
            @Override
            public void onPingUpdated(boolean online, long rttMs) {
                if (topPingTv != null) {
                    topPingTv.setText(online ? (rttMs + " ms") : "OFFLINE");
                    topPingTv.setTextColor(online ? (rttMs < 140 ? 0xFF4ADE80 : 0xFFFBBF24) : 0xFFEF4444);
                }
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (onlineGuard != null) onlineGuard.start();
        refreshHeader();
    }

    @Override
    protected void onPause() {
        if (onlineGuard != null) onlineGuard.stop();
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        if (cacheGateActive) {
            Toast.makeText(this, "Без реального кэша запуск игры заблокирован.", Toast.LENGTH_SHORT).show();
            return;
        }
        super.onBackPressed();
    }

    // ========================== 1. REAL SPEED-MEASURED LOADER ==========================
    private void showLaunchLoader() {
        rootFrame.removeAllViews();
        ImageView bg = new ImageView(this);
        bg.setImageResource(R.drawable.splash_login);
        bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        rootFrame.addView(bg, match());

        View dim = new View(this);
        dim.setBackgroundColor(0xCC070B12);
        rootFrame.addView(dim, match());

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(dp(36), dp(24), dp(36), dp(24));

        TextView brand = new TextView(this);
        brand.setText("DRAVEN");
        brand.setTextColor(Color.WHITE);
        brand.setTextSize(TypedValue.COMPLEX_UNIT_SP, 44);
        brand.setTypeface(null, Typeface.BOLD);
        brand.setLetterSpacing(0.18f);
        col.addView(brand);

        TextView sub = new TextView(this);
        sub.setText("TACTICAL SHOOTER · SEASON 8-9 · v3.0.0 NDK");
        sub.setTextColor(0xFFF5A623);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        sub.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams sLp = wrap();
        sLp.bottomMargin = dp(26);
        col.addView(sub, sLp);

        final ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        pb.setProgress(0);
        col.addView(pb, new LinearLayout.LayoutParams(dp(420), dp(12)));

        final TextView pctTv = new TextView(this);
        pctTv.setText("0% · Подключение к серверу...");
        pctTv.setTextColor(0xFFE2E8F0);
        pctTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        pctTv.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams pLp = wrap();
        pLp.topMargin = dp(10);
        col.addView(pctTv, pLp);

        final TextView speedTv = new TextView(this);
        speedTv.setText("Измерение скорости соединения...");
        speedTv.setTextColor(0xFF94A3B8);
        speedTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        LinearLayout.LayoutParams spLp = wrap();
        spLp.topMargin = dp(4);
        col.addView(speedTv, spLp);

        rootFrame.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        // Real network/engine startup sequence whose step timing is calculated from real measured HTTP speed!
        new Thread(new Runnable() {
            @Override
            public void run() {
                // Stage 1: Real Firebase ping
                final FirebaseServer.PingResult ping = FirebaseServer.pingServer(MainActivity.this, 5000);
                if (!ping.online) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            pctTv.setText("0% · Нет соединения с сервером");
                            speedTv.setText(ping.error != null ? ping.error : "Проверь интернет");
                            if (onlineGuard != null) onlineGuard.runCheckNow();
                        }
                    });
                    return;
                }
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        pb.setProgress(22);
                        pctTv.setText("22% · Сервер ответил (" + ping.rttMs + " ms)");
                    }
                });

                // Stage 2: Measure real HTTPS throughput (bytes/sec)
                final double bps = FirebaseServer.measureThroughputBps();
                final double kbps = bps / 1024.0;
                // Compute real speed-driven step pacing (slower net = longer realistic load, fast net = brisk load)
                final long stepDelayMs = Math.max(45L, Math.min(480L, (long) (42_000.0 / Math.max(60.0, kbps))));
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        pb.setProgress(48);
                        pctTv.setText("48% · Проверка скорости канала...");
                        speedTv.setText(String.format(Locale.US, "Скорость: %.0f КБ/с · RTT %d ms", Math.max(12, kbps), ping.rttMs));
                    }
                });

                try { Thread.sleep(stepDelayMs); } catch (InterruptedException ignored) {}

                // Stage 3: Verify C++ NDK native engine
                final boolean ndkOk = NativeEngine.isLoaded();
                final String ndkVer = ndkOk ? NativeEngine.nativeGetVersion() : "unavailable";
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        pb.setProgress(74);
                        pctTv.setText(ndkOk ? "74% · Загружен C++ движок (" + ndkVer + ")" : "74% · C++ модуль не найден");
                    }
                });

                try { Thread.sleep(stepDelayMs); } catch (InterruptedException ignored) {}

                // Stage 4: Verify cached assets & audio bank
                final boolean cacheOk = CacheManager.isCacheReady(MainActivity.this);
                final int files = cacheOk ? CacheManager.getManifestFileCount(MainActivity.this) : 0;
                if (cacheOk) SoundFx.initFromCache(MainActivity.this);

                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        pb.setProgress(92);
                        pctTv.setText(cacheOk ? ("92% · Проверка кэша: " + files + " файлов") : "92% · Кэш не установлен (потребуется загрузка)");
                    }
                });

                try { Thread.sleep(Math.max(80L, stepDelayMs)); } catch (InterruptedException ignored) {}

                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        pb.setProgress(100);
                        pctTv.setText("100% · Готово!");
                        ui.postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                if (!CacheManager.isCacheReady(MainActivity.this)) {
                                    showCacheModal(true);
                                    return;
                                }
                                if (storage.signedIn) showMainMenu();
                                else showAuthScreen();
                            }
                        }, 240);
                    }
                });
            }
        }).start();
    }

    // ========================== 2. REAL FIREBASE AUTH (NO FAKE GOOGLE) ==========================
    private void showAuthScreen() {
        if (!CacheManager.isCacheReady(this)) {
            showCacheModal(true);
            return;
        }
        cacheGateActive = false;
        rootFrame.removeAllViews();
        ImageView bg = new ImageView(this);
        bg.setImageResource(R.drawable.splash_login);
        bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        rootFrame.addView(bg, match());

        View dim = new View(this);
        dim.setBackgroundColor(0xB8080C12);
        rootFrame.addView(dim, match());

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(26), dp(22), dp(26), dp(22));
        card.setBackground(box(0xF0121822, 10, 0xFFF5A623, 1.5f));

        TextView title = new TextView(this);
        title.setText("ВХОД В DRAVEN");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(null, Typeface.BOLD);
        card.addView(title);

        TextView note = new TextView(this);
        note.setText("Настоящий аккаунт Firebase (" + FirebaseServer.PROJECT_ID + "). Без имитации Google-входа.");
        note.setTextColor(0xFF94A3B8);
        note.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        LinearLayout.LayoutParams nLp = wrap();
        nLp.topMargin = dp(4);
        nLp.bottomMargin = dp(14);
        card.addView(note, nLp);

        final EditText emailEt = makeInput("Email (например name@mail.com)", InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        final EditText passEt = makeInput("Пароль (мин. 6 символов)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        final EditText nickEt = makeInput("Никнейм (для регистрации)", InputType.TYPE_CLASS_TEXT);
        nickEt.setText(storage.nickname);

        card.addView(emailEt, marginBottom(matchW(dp(42)), 8));
        card.addView(passEt, marginBottom(matchW(dp(42)), 8));
        card.addView(nickEt, marginBottom(matchW(dp(42)), 12));

        final TextView errTv = new TextView(this);
        errTv.setTextColor(0xFFF87171);
        errTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        errTv.setVisibility(View.GONE);
        card.addView(errTv, marginBottom(wrap(), 8));

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        final Button signInBtn = makeAccentBtn("ВОЙТИ", 0xFFF5A623, 0xFF0A0F16);
        final Button regBtn = makeAccentBtn("РЕГИСТРАЦИЯ", 0xFF1E293B, Color.WHITE);

        signInBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { doAuth(false, emailEt, passEt, nickEt, errTv, signInBtn, regBtn); }
        });
        regBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { doAuth(true, emailEt, passEt, nickEt, errTv, signInBtn, regBtn); }
        });

        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, dp(42), 1f);
        b1.rightMargin = dp(8);
        btnRow.addView(signInBtn, b1);
        btnRow.addView(regBtn, new LinearLayout.LayoutParams(0, dp(42), 1f));
        card.addView(btnRow);

        TextView gNote = new TextView(this);
        gNote.setText("Для Google Sign-In в APK нужен SHA-1 сертификат и Play Services; сейчас работает реальная Email/Password авторизация.");
        gNote.setTextColor(0xFF64748B);
        gNote.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        LinearLayout.LayoutParams gnLp = wrap();
        gnLp.topMargin = dp(10);
        card.addView(gNote, gnLp);

        rootFrame.addView(card, new FrameLayout.LayoutParams(dp(440), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
    }

    private void doAuth(final boolean register, EditText emailEt, EditText passEt, final EditText nickEt,
                        final TextView errTv, final Button b1, final Button b2) {
        final String em = emailEt.getText().toString().trim();
        final String pw = passEt.getText().toString();
        final String nk = nickEt.getText().toString().trim();
        if (em.isEmpty() || pw.length() < 6) {
            errTv.setText("Введи корректный email и пароль (минимум 6 символов).");
            errTv.setVisibility(View.VISIBLE);
            return;
        }
        errTv.setVisibility(View.GONE);
        b1.setEnabled(false); b2.setEnabled(false);
        new Thread(new Runnable() {
            @Override
            public void run() {
                final FirebaseServer.AuthResult res = register ? FirebaseServer.signUp(em, pw) : FirebaseServer.signIn(em, pw);
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        b1.setEnabled(true); b2.setEnabled(true);
                        if (!res.ok) {
                            errTv.setText(res.error);
                            errTv.setVisibility(View.VISIBLE);
                            return;
                        }
                        storage.signedIn = true;
                        storage.authProvider = "firebase";
                        storage.authUid = res.uid;
                        storage.authIdToken = res.idToken;
                        storage.email = res.email;
                        if (!nk.isEmpty()) storage.nickname = nk;
                        storage.save();
                        new Thread(new Runnable() {
                            @Override
                            public void run() { FirebaseServer.syncPlayerProfile(storage); }
                        }).start();
                        SoundFx.playClick();
                        showMainMenu();
                    }
                });
            }
        }).start();
    }

    // ========================== 3. STANDOFF 2 SEASON 8–9 MENU SHELL ==========================
    private void showMainMenu() {
        if (!CacheManager.isCacheReady(this)) {
            showCacheModal(true);
            return;
        }
        cacheGateActive = false;
        rootFrame.removeAllViews();

        // Background artwork
        ImageView bg = new ImageView(this);
        bg.setImageResource(R.drawable.map_sandstone);
        bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        rootFrame.addView(bg, match());

        View dim = new View(this);
        dim.setBackgroundColor(0xD80A0F16);
        rootFrame.addView(dim, match());

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);

        // Top Bar (classic Standoff 2: Nick/Rank/ID | Ping | Gold & Silver)
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(12), dp(6), dp(14), dp(6));
        top.setBackgroundColor(0xEE0D141F);

        ImageView av = new ImageView(this);
        av.setImageResource(R.drawable.app_avatar);
        av.setScaleType(ImageView.ScaleType.CENTER_CROP);
        av.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { switchTab(1); }
        });
        top.addView(av, new LinearLayout.LayoutParams(dp(36), dp(36)));

        LinearLayout idCol = new LinearLayout(this);
        idCol.setOrientation(LinearLayout.VERTICAL);
        idCol.setPadding(dp(10), 0, dp(12), 0);
        topNickTv = tv(storage.nickname, Color.WHITE, 13, true);
        topRankTv = tv(storage.rankName() + " · LVL " + storage.level + " · ID " + storage.playerId, storage.rankColor(), 10, true);
        idCol.addView(topNickTv);
        idCol.addView(topRankTv);
        idCol.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { switchTab(1); }
        });
        top.addView(idCol);

        View spacer = new View(this);
        top.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        topPingTv = tv("PING ...", 0xFF4ADE80, 11, true);
        topPingTv.setPadding(dp(8), dp(4), dp(8), dp(4));
        topPingTv.setBackground(box(0xFF16202E, 5, 0x33FFFFFF, 1));
        top.addView(topPingTv);

        // Hard economy display (NO free +100 gold button!)
        topGoldTv = tv(String.format(Locale.US, "%.2f G", storage.balance), 0xFFFBBF24, 13, true);
        topGoldTv.setPadding(dp(10), dp(4), dp(10), dp(4));
        topGoldTv.setBackground(box(0xFF1F1A10, 5, 0xFFF5A623, 1));
        LinearLayout.LayoutParams gLp = wrap(); gLp.leftMargin = dp(8);
        top.addView(topGoldTv, gLp);

        topSilverTv = tv(storage.silver + " S", 0xFFCBD5E1, 13, true);
        topSilverTv.setPadding(dp(10), dp(4), dp(10), dp(4));
        topSilverTv.setBackground(box(0xFF16202E, 5, 0xFF64748B, 1));
        LinearLayout.LayoutParams sLp = wrap(); sLp.leftMargin = dp(6);
        top.addView(topSilverTv, sLp);

        shell.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50)));

        // Body: Slim Left Navigation Rail + Content Frame
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout rail = new LinearLayout(this);
        rail.setOrientation(LinearLayout.VERTICAL);
        rail.setBackgroundColor(0xEE0B111A);
        rail.setPadding(dp(6), dp(10), dp(6), dp(10));
        railBtns.clear();
        String[] navLabels = {"ГЛАВНАЯ", "ПРОФИЛЬ", "ИНВЕНТАРЬ", "МАГАЗИН", "ДРУЗЬЯ", "НАСТРОЙКИ"};
        for (int i = 0; i < navLabels.length; i++) {
            final int idx = i;
            TextView b = tv(navLabels[i], 0xFFCBD5E1, 11, true);
            b.setGravity(Gravity.CENTER_VERTICAL);
            b.setPadding(dp(12), dp(12), dp(8), dp(12));
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    SoundFx.playClick();
                    switchTab(idx);
                }
            });
            railBtns.add(b);
            rail.addView(b, marginBottom(matchW(dp(42)), 5));
        }

        // Bottom C++ / Cache status pill on rail
        View rSp = new View(this);
        rail.addView(rSp, new LinearLayout.LayoutParams(1, 0, 1f));
        boolean cOk = CacheManager.isCacheReady(this);
        TextView cacheBadge = tv(cOk ? "КЭШ ГОТОВ" : "НУЖЕН КЭШ", cOk ? 0xFF4ADE80 : 0xFFEF4444, 10, true);
        cacheBadge.setGravity(Gravity.CENTER);
        cacheBadge.setPadding(dp(6), dp(7), dp(6), dp(7));
        cacheBadge.setBackground(box(cOk ? 0x1A4ADE80 : 0x1AEF4444, 5, cOk ? 0xFF4ADE80 : 0xFFEF4444, 1));
        cacheBadge.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showCacheModal(); }
        });
        rail.addView(cacheBadge, matchW(ViewGroup.LayoutParams.WRAP_CONTENT));

        body.addView(rail, new LinearLayout.LayoutParams(dp(124), ViewGroup.LayoutParams.MATCH_PARENT));

        contentArea = new FrameLayout(this);
        body.addView(contentArea, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        shell.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        rootFrame.addView(shell, match());

        switchTab(currentTab);
    }

    private void refreshHeader() {
        if (topGoldTv == null) return;
        topGoldTv.setText(String.format(Locale.US, "%.2f G", storage.balance));
        topSilverTv.setText(storage.silver + " S");
        topNickTv.setText(storage.nickname);
        topRankTv.setText(storage.rankName() + " · LVL " + storage.level + " · ID " + storage.playerId);
        topRankTv.setTextColor(storage.rankColor());
    }

    private void switchTab(int idx) {
        currentTab = idx;
        for (int i = 0; i < railBtns.size(); i++) {
            TextView b = railBtns.get(i);
            boolean active = (i == idx);
            b.setTextColor(active ? 0xFF0A0F16 : 0xFFCBD5E1);
            b.setBackground(active ? box(0xFFF5A623, 6, 0xFFF5A623, 0) : box(0x11FFFFFF, 6, 0x22FFFFFF, 1));
        }
        contentArea.removeAllViews();
        switch (idx) {
            case 0: buildHomeTab(); break;
            case 1: buildProfileTab(); break;
            case 2: buildInventoryTab(); break;
            case 3: buildShopTab(); break;
            case 4: buildFriendsTab(); break;
            case 5: buildSettingsTab(); break;
        }
    }

    // ========================== TAB 0: HOME (OPERATOR + PLAY) ==========================
    private void buildHomeTab() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(14));

        // Left: Large CT/T Operator Showcase (Real artwork image)
        FrameLayout opCard = new FrameLayout(this);
        opCard.setBackground(box(0xFF0F1622, 10, 0x33FFFFFF, 1));
        ImageView opImg = new ImageView(this);
        opImg.setImageResource(ctOperatorShown ? R.drawable.operator_ct : R.drawable.operator_t);
        opImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        opCard.addView(opImg, match());

        View grad = new View(this);
        grad.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, new int[]{0xEE080C12, 0x00080C12}));
        opCard.addView(grad, match());

        LinearLayout opOverlay = new LinearLayout(this);
        opOverlay.setOrientation(LinearLayout.HORIZONTAL);
        opOverlay.setGravity(Gravity.CENTER_VERTICAL);
        opOverlay.setPadding(dp(14), dp(12), dp(14), dp(12));
        TextView opName = tv("DRAVEN · Выбор стороны CT / T внутри матча", Color.WHITE, 13, true);
        opOverlay.addView(opName, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        opCard.addView(opOverlay, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));

        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.35f);
        leftLp.rightMargin = dp(14);
        row.addView(opCard, leftLp);

        // Right: Classic Standoff 2 PLAY panel
        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);

        GameCatalog.ModeDef selMode = GameCatalog.findMode(storage.selectedModeId);
        GameCatalog.MapDef selMap = GameCatalog.findMap(storage.selectedMapId);

        // Current selected map preview card
        FrameLayout mapCard = new FrameLayout(this);
        mapCard.setBackground(box(0xFF131B28, 10, 0xFFF5A623, 1.2f));
        ImageView mapImg = new ImageView(this);
        mapImg.setImageResource(selMap.bgRes);
        mapImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        mapCard.addView(mapImg, match());
        View mDim = new View(this);
        mDim.setBackgroundColor(0x88070B12);
        mapCard.addView(mDim, match());

        LinearLayout mInfo = new LinearLayout(this);
        mInfo.setOrientation(LinearLayout.VERTICAL);
        mInfo.setPadding(dp(14), dp(12), dp(14), dp(12));
        mInfo.addView(tv(selMode.title.toUpperCase() + " (" + selMode.format + ")", 0xFFF5A623, 12, true));
        mInfo.addView(tv(selMap.name, Color.WHITE, 20, true));
        mInfo.addView(tv(selMap.desc, 0xFFCBD5E1, 11, false));
        mapCard.addView(mInfo, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        mapCard.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openModePicker(); }
        });
        right.addView(mapCard, marginBottom(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f), 12));

        // Equipped C++ weapon skin preview
        Models.SkinDef eq = Models.findSkin(storage.equippedSkinId);
        LinearLayout eqRow = new LinearLayout(this);
        eqRow.setOrientation(LinearLayout.VERTICAL);
        eqRow.setPadding(dp(12), dp(8), dp(12), dp(8));
        eqRow.setBackground(box(0xFF131B28, 8, eq.rarity.color, 1));
        eqRow.addView(tv("АКТИВНЫЙ СКИН (C++ PBR)", 0xFF94A3B8, 9, true));
        eqRow.addView(tv(eq.fullName(), eq.rarity.color, 13, true));
        eqRow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { switchTab(2); }
        });
        right.addView(eqRow, marginBottom(matchW(ViewGroup.LayoutParams.WRAP_CONTENT), 12));

        // Big Standoff 2 PLAY Button -> Opens Mode Picker!
        Button playBtn = makeAccentBtn("ИГРАТЬ", 0xFFF5A623, 0xFF0A0F16);
        playBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        playBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                SoundFx.playClick();
                openModePicker();
            }
        });
        right.addView(playBtn, marginBottom(matchW(dp(54)), 8));

        Button armoryBtn = makeAccentBtn("3D ОРУЖЕЙНАЯ (37 МОДЕЛЕЙ)", 0xFF1E293B, Color.WHITE);
        armoryBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        armoryBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!requireCache()) return;
                startActivity(new Intent(MainActivity.this, ModelViewer3DActivity.class));
            }
        });
        right.addView(armoryBtn, matchW(dp(38)));

        row.addView(right, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        contentArea.addView(row, match());
    }

    // ========================== MODE PICKER (16 MODES + ARTWORK MAPS) ==========================
    private void openModePicker() {
        final FrameLayout modal = new FrameLayout(this);
        modal.setBackgroundColor(0xF5080C12);
        modal.setClickable(true);

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setPadding(dp(16), dp(12), dp(16), dp(12));

        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.addView(tv("ВЫБОР РЕЖИМА И КАРТЫ (16 РЕЖИМОВ · 48 C++ КАРТ)", Color.WHITE, 15, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button close = makeAccentBtn("ЗАКРЫТЬ", 0xFF1E293B, Color.WHITE);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { rootFrame.removeView(modal); }
        });
        hdr.addView(close, new LinearLayout.LayoutParams(dp(96), dp(34)));
        shell.addView(hdr, marginBottom(matchW(ViewGroup.LayoutParams.WRAP_CONTENT), 10));

        LinearLayout cols = new LinearLayout(this);
        cols.setOrientation(LinearLayout.HORIZONTAL);

        ScrollView modeScroll = new ScrollView(this);
        final LinearLayout modeList = new LinearLayout(this);
        modeList.setOrientation(LinearLayout.VERTICAL);
        modeScroll.addView(modeList);
        cols.addView(modeScroll, new LinearLayout.LayoutParams(dp(230), ViewGroup.LayoutParams.MATCH_PARENT));

        ScrollView mapScroll = new ScrollView(this);
        final LinearLayout mapGrid = new LinearLayout(this);
        mapGrid.setOrientation(LinearLayout.VERTICAL);
        mapGrid.setPadding(dp(12), 0, 0, 0);
        mapScroll.addView(mapGrid);
        cols.addView(mapScroll, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        final Runnable[] renderMaps = new Runnable[1];
        renderMaps[0] = new Runnable() {
            @Override
            public void run() {
                modeList.removeAllViews();
                for (final GameCatalog.ModeDef m : GameCatalog.MODES) {
                    boolean active = m.id.equals(storage.selectedModeId);
                    LinearLayout item = new LinearLayout(MainActivity.this);
                    item.setOrientation(LinearLayout.VERTICAL);
                    item.setPadding(dp(10), dp(8), dp(10), dp(8));
                    item.setBackground(box(active ? 0xFFF5A623 : 0xFF141C28, 6, active ? 0xFFF5A623 : 0x22FFFFFF, 1));
                    item.addView(tv(m.title + " · " + m.format, active ? 0xFF0A0F16 : Color.WHITE, 12, true));
                    item.addView(tv(m.mapIds.size() + " карт", active ? 0xFF292524 : 0xFF94A3B8, 10, false));
                    item.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            storage.selectedModeId = m.id;
                            if (!m.mapIds.contains(storage.selectedMapId)) storage.selectedMapId = m.mapIds.get(0);
                            storage.save();
                            SoundFx.playClick();
                            renderMaps[0].run();
                        }
                    });
                    modeList.addView(item, marginBottom(matchW(ViewGroup.LayoutParams.WRAP_CONTENT), 6));
                }

                mapGrid.removeAllViews();
                GameCatalog.ModeDef curMode = GameCatalog.findMode(storage.selectedModeId);
                mapGrid.addView(tv(curMode.title.toUpperCase() + " — " + curMode.desc, 0xFFF5A623, 12, true), marginBottom(wrap(), 8));

                List<GameCatalog.MapDef> maps = GameCatalog.mapsForMode(curMode.id);
                for (int i = 0; i < maps.size(); i += 2) {
                    LinearLayout r = new LinearLayout(MainActivity.this);
                    r.setOrientation(LinearLayout.HORIZONTAL);
                    for (int j = 0; j < 2; j++) {
                        if (i + j >= maps.size()) {
                            r.addView(new View(MainActivity.this), new LinearLayout.LayoutParams(0, 1, 1f));
                            continue;
                        }
                        final GameCatalog.MapDef md = maps.get(i + j);
                        boolean sel = md.id.equals(storage.selectedMapId);
                        FrameLayout card = new FrameLayout(MainActivity.this);
                        card.setBackground(box(0xFF131B28, 8, sel ? 0xFFF5A623 : 0x33FFFFFF, sel ? 2f : 1f));
                        ImageView iv = new ImageView(MainActivity.this);
                        iv.setImageResource(md.bgRes);
                        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                        card.addView(iv, match());
                        View shade = new View(MainActivity.this);
                        shade.setBackgroundColor(0x88070B12);
                        card.addView(shade, match());

                        LinearLayout txt = new LinearLayout(MainActivity.this);
                        txt.setOrientation(LinearLayout.VERTICAL);
                        txt.setPadding(dp(10), dp(8), dp(10), dp(8));
                        txt.addView(tv(md.name + " · " + md.biome, Color.WHITE, 13, true));
                        txt.addView(tv(md.desc, 0xFFCBD5E1, 10, false));
                        card.addView(txt, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));

                        card.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                storage.selectedMapId = md.id;
                                storage.save();
                                SoundFx.playClick();
                                renderMaps[0].run();
                            }
                        });
                        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, dp(104), 1f);
                        if (j == 0) clp.rightMargin = dp(8);
                        r.addView(card, clp);
                    }
                    mapGrid.addView(r, marginBottom(matchW(ViewGroup.LayoutParams.WRAP_CONTENT), 8));
                }
            }
        };
        renderMaps[0].run();

        shell.addView(cols, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        Button startBtn = makeAccentBtn("ЗАПУСТИТЬ ВЫБРАННУЮ КАРТУ (C++ NDK)", 0xFFF5A623, 0xFF0A0F16);
        startBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        startBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!requireCache()) return;
                rootFrame.removeView(modal);
                Intent it = new Intent(MainActivity.this, Play3DActivity.class);
                it.putExtra("modeId", storage.selectedModeId);
                it.putExtra("mapId", storage.selectedMapId);
                startActivity(it);
                switchTab(0);
            }
        });
        LinearLayout.LayoutParams sbLp = matchW(dp(46));
        sbLp.topMargin = dp(10);
        shell.addView(startBtn, sbLp);

        modal.addView(shell, match());
        rootFrame.addView(modal, match());
    }

    // ========================== TAB 1: STANDOFF 2 STYLE PROFILE ==========================
    private void buildProfileTab() {
        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(14), dp(16), dp(18));

        // Top Profile Card
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(16), dp(14), dp(16), dp(14));
        head.setBackground(box(0xFF131B28, 10, storage.rankColor(), 1.5f));

        ImageView av = new ImageView(this);
        av.setImageResource(R.drawable.app_avatar);
        av.setScaleType(ImageView.ScaleType.CENTER_CROP);
        head.addView(av, new LinearLayout.LayoutParams(dp(76), dp(76)));

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(14), 0, dp(12), 0);
        info.addView(tv(storage.nickname, Color.WHITE, 22, true));
        info.addView(tv("ID: " + storage.playerId + " · " + storage.email, 0xFF94A3B8, 11, false));
        info.addView(tv("Уровень " + storage.level + " · XP " + storage.xp + " / " + storage.xpToNextLevel(), 0xFFFBBF24, 12, true));
        ProgressBar xpBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        xpBar.setMax(storage.xpToNextLevel());
        xpBar.setProgress(storage.xp);
        info.addView(xpBar, new LinearLayout.LayoutParams(dp(260), dp(10)));
        head.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout rankBox = new LinearLayout(this);
        rankBox.setOrientation(LinearLayout.VERTICAL);
        rankBox.setGravity(Gravity.CENTER);
        rankBox.setPadding(dp(16), dp(10), dp(16), dp(10));
        rankBox.setBackground(box(0x22000000, 8, storage.rankColor(), 1.5f));
        rankBox.addView(tv("РАНГ", 0xFF94A3B8, 9, true));
        rankBox.addView(tv(storage.rankName(), storage.rankColor(), 16, true));
        rankBox.addView(tv(storage.mmr + " MMR", Color.WHITE, 12, true));
        head.addView(rankBox);

        col.addView(head, marginBottom(matchW(ViewGroup.LayoutParams.WRAP_CONTENT), 12));

        // Stats Row (K/D, HS%, Winrate, Matches, Kills)
        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        String[][] items = {
            {"K/D", storage.kdString()},
            {"HS%", storage.hsPercent()},
            {"ПОБЕДЫ", storage.winRatePercent()},
            {"МАТЧИ", String.valueOf(storage.matchesPlayed)},
            {"УБИЙСТВА", String.valueOf(storage.kills)}
        };
        for (String[] kv : items) {
            LinearLayout c = new LinearLayout(this);
            c.setOrientation(LinearLayout.VERTICAL);
            c.setGravity(Gravity.CENTER);
            c.setPadding(dp(8), dp(10), dp(8), dp(10));
            c.setBackground(box(0xFF131B28, 8, 0x22FFFFFF, 1));
            c.addView(tv(kv[0], 0xFF94A3B8, 10, true));
            c.addView(tv(kv[1], Color.WHITE, 18, true));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = dp(8);
            stats.addView(c, lp);
        }
        col.addView(stats, marginBottom(matchW(ViewGroup.LayoutParams.WRAP_CONTENT), 14));

        // Medals Grid (Standoff 2 style)
        col.addView(tv("МЕДАЛИ И ДОСТИЖЕНИЯ (" + storage.medals.size() + " / " + Storage.MEDALS.length + ")", 0xFFF5A623, 13, true), marginBottom(wrap(), 8));
        for (int i = 0; i < Storage.MEDALS.length; i += 2) {
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = 0; j < 2; j++) {
                if (i + j >= Storage.MEDALS.length) {
                    r.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
                    continue;
                }
                Storage.MedalDef md = Storage.MEDALS[i + j];
                boolean earned = storage.medals.contains(md.id);
                LinearLayout mc = new LinearLayout(this);
                mc.setOrientation(LinearLayout.VERTICAL);
                mc.setPadding(dp(12), dp(10), dp(12), dp(10));
                mc.setBackground(box(earned ? 0xFF1B2432 : 0xFF0F141D, 8, earned ? md.color : 0x22FFFFFF, earned ? 1.5f : 1f));
                mc.addView(tv((earned ? "★ " : "○ ") + md.title, earned ? md.color : 0xFF64748B, 13, true));
                mc.addView(tv(md.desc + " · +20 G", earned ? 0xFFE2E8F0 : 0xFF475569, 10, false));
                LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (j == 0) mlp.rightMargin = dp(8);
                r.addView(mc, mlp);
            }
            col.addView(r, marginBottom(matchW(ViewGroup.LayoutParams.WRAP_CONTENT), 8));
        }

        sv.addView(col);
        contentArea.addView(sv, match());
    }

    // ========================== TAB 2: INVENTORY / SKINS ==========================
    private void buildInventoryTab() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(12), dp(16), dp(12));

        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.addView(tv("ИНВЕНТАРЬ (" + storage.inventory.size() + " предметов · " + storage.inventoryTotalValue() + " G)", Color.WHITE, 14, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        String[] filters = {"ALL", "RIFLES", "KNIVES", "PISTOLS"};
        String[] labels = {"ВСЁ", "ВИНТОВКИ", "НОЖИ", "ПИСТОЛЕТЫ"};
        for (int i = 0; i < filters.length; i++) {
            final String f = filters[i];
            boolean act = f.equals(invFilter);
            Button fb = makeAccentBtn(labels[i], act ? 0xFFF5A623 : 0xFF1E293B, act ? 0xFF0A0F16 : Color.WHITE);
            fb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            fb.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { invFilter = f; buildInventoryTab(); }
            });
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(30));
            flp.leftMargin = dp(6);
            hdr.addView(fb, flp);
        }
        col.addView(hdr, marginBottom(matchW(ViewGroup.LayoutParams.WRAP_CONTENT), 10));

        ScrollView sv = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        if (storage.inventory.isEmpty()) {
            list.addView(tv("Инвентарь пока пуст. Зарабатывай голду/серебро в матчах, уровнях и медалиях, чтобы открывать кейсы в Магазине!", 0xFF94A3B8, 13, false));
        } else {
            for (final Models.InvItem it : new ArrayList<>(storage.inventory)) {
                final Models.SkinDef sd = it.def();
                if ("KNIVES".equals(invFilter) && !sd.type.name().startsWith("KNIFE")) continue;
                if ("RIFLES".equals(invFilter) && sd.type != Models.WeaponType.RIFLE && sd.type != Models.WeaponType.SNIPER) continue;
                if ("PISTOLS".equals(invFilter) && sd.type != Models.WeaponType.PISTOL) continue;

                boolean eq = sd.id.equals(storage.equippedSkinId);
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(12), dp(10), dp(12), dp(10));
                row.setBackground(box(0xFF131B28, 8, eq ? 0xFFF5A623 : sd.rarity.color, eq ? 2f : 1f));

                View sw = new View(this);
                sw.setBackgroundColor(sd.accentA);
                row.addView(sw, new LinearLayout.LayoutParams(dp(10), dp(38)));

                LinearLayout inf = new LinearLayout(this);
                inf.setOrientation(LinearLayout.VERTICAL);
                inf.setPadding(dp(10), 0, dp(8), 0);
                inf.addView(tv((it.statTrack ? "[ST] " : "") + sd.fullName() + (eq ? " · ЭКИПИРОВАН" : ""), sd.rarity.color, 13, true));
                inf.addView(tv(sd.collection + " · " + sd.rarity.ruName + " · " + String.format(Locale.US, "%.2f G", it.price()), 0xFFCBD5E1, 11, false));
                row.addView(inf, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                Button eqBtn = makeAccentBtn(eq ? "НАДЕТО" : "НАДЕТЬ", eq ? 0xFF10B981 : 0xFF3B82F6, Color.WHITE);
                eqBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
                eqBtn.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        storage.equippedSkinId = sd.id;
                        storage.save();
                        SoundFx.playClick();
                        Toast.makeText(MainActivity.this, "Скин " + sd.fullName() + " применён в C++ 3D-движке!", Toast.LENGTH_SHORT).show();
                        buildInventoryTab();
                    }
                });
                row.addView(eqBtn, new LinearLayout.LayoutParams(dp(78), dp(32)));

                Button sellBtn = makeAccentBtn("ПРОДАТЬ", 0xFF7F1D1D, Color.WHITE);
                sellBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
                sellBtn.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        storage.inventory.remove(it);
                        storage.balance = Math.round((storage.balance + it.price()) * 100.0) / 100.0;
                        storage.save();
                        SoundFx.playCoin();
                        refreshHeader();
                        buildInventoryTab();
                    }
                });
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(dp(78), dp(32));
                slp.leftMargin = dp(6);
                row.addView(sellBtn, slp);

                list.addView(row, marginBottom(matchW(ViewGroup.LayoutParams.WRAP_CONTENT), 8));
            }
        }
        sv.addView(list);
        col.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        contentArea.addView(col, match());
    }

    // ========================== TAB 3: SHOP / CASES (NO FREE GOLD!) ==========================
    private void buildShopTab() {
        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(12), dp(16), dp(16));

        col.addView(tv("МАГАЗИН КЕЙСОВ И БОКСОВ (голда только за матчи, уровни, медали и ранги!)", 0xFFF5A623, 12, true), marginBottom(wrap(), 10));

        List<Models.CaseDef> cases = Models.getCases();
        for (int i = 0; i < cases.size(); i += 3) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = 0; j < 3; j++) {
                if (i + j >= cases.size()) {
                    row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
                    continue;
                }
                final Models.CaseDef cd = cases.get(i + j);
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setBackground(box(0xFF131B28, 8, cd.accent, 1f));
                card.setPadding(dp(8), dp(8), dp(8), dp(8));

                ImageView iv = new ImageView(this);
                iv.setImageResource(cd.drawableRes);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                card.addView(iv, marginBottom(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(76)), 6));
                card.addView(tv(cd.title, Color.WHITE, 12, true));
                card.addView(tv(cd.subtitle, 0xFF94A3B8, 9, false));

                String priceTxt = cd.isBox ? ((int) (cd.price * 10) + " S") : (String.format(Locale.US, "%.0f G", cd.price));
                Button buy = makeAccentBtn("ОТКРЫТЬ · " + priceTxt, cd.isBox ? 0xFF334155 : 0xFFF5A623, cd.isBox ? Color.WHITE : 0xFF0A0F16);
                buy.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
                buy.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { openCase(cd); }
                });
                LinearLayout.LayoutParams bLp = matchW(dp(32));
                bLp.topMargin = dp(6);
                card.addView(buy, bLp);

                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (j < 2) clp.rightMargin = dp(8);
                row.addView(card, clp);
            }
            col.addView(row, marginBottom(matchW(ViewGroup.LayoutParams.WRAP_CONTENT), 8));
        }

        sv.addView(col);
        contentArea.addView(sv, match());
    }

    private void openCase(Models.CaseDef cd) {
        if (cd.isBox) {
            int cost = (int) (cd.price * 10);
            if (storage.silver < cost) {
                Toast.makeText(this, "Недостаточно серебра! Играй матчи, чтобы заработать.", Toast.LENGTH_SHORT).show();
                return;
            }
            storage.silver -= cost;
        } else {
            if (storage.balance < cd.price) {
                Toast.makeText(this, "Недостаточно голды! Повышай уровень, ранг и открывай медали.", Toast.LENGTH_SHORT).show();
                return;
            }
            storage.balance = Math.round((storage.balance - cd.price) * 100.0) / 100.0;
        }

        Models.SkinDef won = Models.rollFromCase(cd, rng);
        Models.InvItem item = Models.createItem(won, false, rng);
        storage.inventory.add(0, item);
        storage.openedCases++;
        if (won.rarity.tier >= 5) storage.arcaneDrops++;
        if (item.price() > storage.bestDropValue) {
            storage.bestDropValue = item.price();
            storage.bestDropName = won.fullName();
        }
        storage.checkMedals();
        storage.save();
        refreshHeader();
        SoundFx.playWin(won.rarity.tier);

        new AlertDialog.Builder(this)
            .setTitle("ВЫПАЛО: " + won.fullName())
            .setMessage(won.rarity.ruName + " · " + won.collection + "\nЦена: " + String.format(Locale.US, "%.2f G", item.price()))
            .setPositiveButton("В ИНВЕНТАРЬ", null)
            .setNeutralButton("ЭКИПИРОВАТЬ", new android.content.DialogInterface.OnClickListener() {
                @Override
                public void onClick(android.content.DialogInterface d, int w) {
                    storage.equippedSkinId = won.id;
                    storage.save();
                    Toast.makeText(MainActivity.this, "Надето в C++ 3D-движок!", Toast.LENGTH_SHORT).show();
                }
            }).show();
    }

    // ========================== TAB 4: REAL FRIENDS (ZERO FAKE FRIENDS!) ==========================
    private void buildFriendsTab() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(14), dp(16), dp(14));

        col.addView(tv("ДРУЗЬЯ (РЕАЛЬНЫЙ ПОИСК В FIRESTORE ПО ID)", Color.WHITE, 14, true), marginBottom(wrap(), 8));

        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        final EditText idEt = makeInput("Введи настоящий ID игрока", InputType.TYPE_CLASS_NUMBER);
        searchRow.addView(idEt, new LinearLayout.LayoutParams(0, dp(42), 1f));
        Button findBtn = makeAccentBtn("НАЙТИ", 0xFFF5A623, 0xFF0A0F16);
        findBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final String pid = idEt.getText().toString().trim();
                if (pid.isEmpty()) return;
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        final FirebaseServer.FriendProfile fp = FirebaseServer.lookupPlayerById(pid, storage.authIdToken);
                        ui.post(new Runnable() {
                            @Override
                            public void run() {
                                if (fp == null) {
                                    Toast.makeText(MainActivity.this, "Игрок с ID " + pid + " не найден на сервере.", Toast.LENGTH_SHORT).show();
                                    return;
                                }
                                String entry = fp.playerId + " · " + fp.nickname + " (" + fp.rank + ", LVL " + fp.level + ")";
                                if (!storage.friends.contains(entry)) {
                                    storage.friends.add(entry);
                                    storage.save();
                                    SoundFx.playClick();
                                    buildFriendsTab();
                                }
                            }
                        });
                    }
                }).start();
            }
        });
        LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(dp(110), dp(42));
        fLp.leftMargin = dp(8);
        searchRow.addView(findBtn, fLp);
        col.addView(searchRow, marginBottom(matchW(ViewGroup.LayoutParams.WRAP_CONTENT), 14));

        if (storage.friends.isEmpty()) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(20), dp(36), dp(20), dp(36));
            empty.setBackground(box(0xFF131B28, 10, 0x22FFFFFF, 1));
            empty.addView(tv("Список друзей пуст", Color.WHITE, 16, true));
            empty.addView(tv("Здесь нет фейковых ботов. Поделись своим ID (" + storage.playerId + ") с другом или найди его по ID выше.", 0xFF94A3B8, 12, false));
            col.addView(empty, matchW(ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            for (final String f : new ArrayList<>(storage.friends)) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(12), dp(10), dp(12), dp(10));
                row.setBackground(box(0xFF131B28, 8, 0x33FFFFFF, 1));
                row.addView(tv(f, Color.WHITE, 13, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                Button rm = makeAccentBtn("УДАЛИТЬ", 0xFF7F1D1D, Color.WHITE);
                rm.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
                rm.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { storage.friends.remove(f); storage.save(); buildFriendsTab(); }
                });
                row.addView(rm, new LinearLayout.LayoutParams(dp(84), dp(30)));
                col.addView(row, marginBottom(matchW(ViewGroup.LayoutParams.WRAP_CONTENT), 8));
            }
        }
        contentArea.addView(col, match());
    }

    // ========================== TAB 5: SETTINGS + PHONE TOUCH HUD EDITOR ==========================
    private void buildSettingsTab() {
        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(12), dp(16), dp(20));

        col.addView(tv("НАСТРОЙКИ ИГРЫ И УПРАВЛЕНИЯ", Color.WHITE, 15, true), marginBottom(wrap(), 10));

        // Sensitivity
        final TextView sensTv = tv(String.format(Locale.US, "Чувствительность прицела: %.2f", storage.sensitivity), 0xFFE2E8F0, 12, true);
        col.addView(sensTv);
        SeekBar sensSb = new SeekBar(this);
        sensSb.setMax(250);
        sensSb.setProgress(Math.round(storage.sensitivity * 100));
        sensSb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                storage.sensitivity = Math.max(0.2f, p / 100f);
                sensTv.setText(String.format(Locale.US, "Чувствительность прицела: %.2f", storage.sensitivity));
                storage.save();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        col.addView(sensSb, marginBottom(matchW(ViewGroup.LayoutParams.WRAP_CONTENT), 10));

        // FOV
        final TextView fovTv = tv("Поле зрения (FOV): " + storage.fov + "°", 0xFFE2E8F0, 12, true);
        col.addView(fovTv);
        SeekBar fovSb = new SeekBar(this);
        fovSb.setMax(35);
        fovSb.setProgress(storage.fov - 60);
        fovSb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                storage.fov = 60 + p;
                fovTv.setText("Поле зрения (FOV): " + storage.fov + "°");
                storage.save();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        col.addView(fovSb, marginBottom(matchW(ViewGroup.LayoutParams.WRAP_CONTENT), 12));

        // HUD scale & opacity
        final TextView scTv = tv(String.format(Locale.US, "Размер кнопок управления: %d%%", Math.round(storage.hudScale * 100)), 0xFFE2E8F0, 12, true);
        col.addView(scTv);
        SeekBar scSb = new SeekBar(this);
        scSb.setMax(75);
        scSb.setProgress(Math.round((storage.hudScale - 0.65f) * 100));
        scSb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                storage.hudScale = 0.65f + p / 100f;
                scTv.setText(String.format(Locale.US, "Размер кнопок управления: %d%%", Math.round(storage.hudScale * 100)));
                storage.save();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        col.addView(scSb, marginBottom(matchW(ViewGroup.LayoutParams.WRAP_CONTENT), 10));

        final TextView alTv = tv(String.format(Locale.US, "Прозрачность кнопок: %d%%", Math.round(storage.hudAlpha * 100)), 0xFFE2E8F0, 12, true);
        col.addView(alTv);
        SeekBar alSb = new SeekBar(this);
        alSb.setMax(65);
        alSb.setProgress(Math.round((storage.hudAlpha - 0.35f) * 100));
        alSb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                storage.hudAlpha = 0.35f + p / 100f;
                alTv.setText(String.format(Locale.US, "Прозрачность кнопок: %d%%", Math.round(storage.hudAlpha * 100)));
                storage.save();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        col.addView(alSb, marginBottom(matchW(ViewGroup.LayoutParams.WRAP_CONTENT), 14));

        // Buttons row: HUD Editor, Audio Mute, Cache Manager, Sign Out
        LinearLayout br = new LinearLayout(this);
        br.setOrientation(LinearLayout.HORIZONTAL);
        Button hudBtn = makeAccentBtn("КАСТОМ УПРАВЛЕНИЕ", 0xFFF5A623, 0xFF0A0F16);
        hudBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openHudLayoutEditor(); }
        });
        br.addView(hudBtn, new LinearLayout.LayoutParams(0, dp(42), 1f));

        final Button muteBtn = makeAccentBtn(storage.muted ? "ЗВУК: ВЫКЛ" : "ЗВУК: ВКЛ", storage.muted ? 0xFF7F1D1D : 0xFF10B981, Color.WHITE);
        muteBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                storage.muted = !storage.muted;
                SoundFx.muted = storage.muted;
                storage.save();
                muteBtn.setText(storage.muted ? "ЗВУК: ВЫКЛ" : "ЗВУК: ВКЛ");
                muteBtn.setBackground(box(storage.muted ? 0xFF7F1D1D : 0xFF10B981, 6, 0x00000000, 0));
            }
        });
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(0, dp(42), 1f); ml.leftMargin = dp(8);
        br.addView(muteBtn, ml);
        col.addView(br, marginBottom(matchW(ViewGroup.LayoutParams.WRAP_CONTENT), 10));

        LinearLayout br2 = new LinearLayout(this);
        br2.setOrientation(LinearLayout.HORIZONTAL);
        Button cacheBtn = makeAccentBtn("УПРАВЛЕНИЕ КЭШЕМ", 0xFF1E293B, Color.WHITE);
        cacheBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showCacheModal(); }
        });
        br2.addView(cacheBtn, new LinearLayout.LayoutParams(0, dp(40), 1f));

        Button signOutBtn = makeAccentBtn("ВЫЙТИ ИЗ АККАУНТА", 0xFF7F1D1D, Color.WHITE);
        signOutBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                storage.signedIn = false;
                storage.authIdToken = "";
                storage.save();
                showAuthScreen();
            }
        });
        LinearLayout.LayoutParams so = new LinearLayout.LayoutParams(0, dp(40), 1f); so.leftMargin = dp(8);
        br2.addView(signOutBtn, so);
        col.addView(br2, matchW(ViewGroup.LayoutParams.WRAP_CONTENT));

        sv.addView(col);
        contentArea.addView(sv, match());
    }

    // Interactive Phone Touch HUD Drag Editor!
    private void openHudLayoutEditor() {
        final FrameLayout ed = new FrameLayout(this);
        ed.setBackgroundColor(0xEE080C12);
        ed.setClickable(true);

        final int sw = getResources().getDisplayMetrics().widthPixels;
        final int sh = getResources().getDisplayMetrics().heightPixels;
        final float sc = storage.hudScale;

        TextView tip = tv("Перетащи кнопки в удобные места для телефона и нажми СОХРАНИТЬ", 0xFFFBBF24, 13, true);
        FrameLayout.LayoutParams tipLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        tipLp.topMargin = dp(12);
        ed.addView(tip, tipLp);

        addDraggable(ed, "ДЖОЙ", storage.joyX, storage.joyY, dp(104 * sc), sw, sh, new PosCB() { @Override public void onMove(float nx, float ny) { storage.joyX = nx; storage.joyY = ny; } });
        addDraggable(ed, "ШАГ", storage.walkX, storage.walkY, dp(50 * sc), sw, sh, new PosCB() { @Override public void onMove(float nx, float ny) { storage.walkX = nx; storage.walkY = ny; } });
        addDraggable(ed, "ГРН", storage.nadeX, storage.nadeY, dp(50 * sc), sw, sh, new PosCB() { @Override public void onMove(float nx, float ny) { storage.nadeX = nx; storage.nadeY = ny; } });
        addDraggable(ed, "ОГОНЬ", storage.fireX, storage.fireY, dp(78 * sc), sw, sh, new PosCB() { @Override public void onMove(float nx, float ny) { storage.fireX = nx; storage.fireY = ny; } });
        addDraggable(ed, "ПРЫЖ", storage.jumpX, storage.jumpY, dp(54 * sc), sw, sh, new PosCB() { @Override public void onMove(float nx, float ny) { storage.jumpX = nx; storage.jumpY = ny; } });
        addDraggable(ed, "ПРИС", storage.crouchX, storage.crouchY, dp(54 * sc), sw, sh, new PosCB() { @Override public void onMove(float nx, float ny) { storage.crouchX = nx; storage.crouchY = ny; } });
        addDraggable(ed, "R", storage.reloadX, storage.reloadY, dp(54 * sc), sw, sh, new PosCB() { @Override public void onMove(float nx, float ny) { storage.reloadX = nx; storage.reloadY = ny; } });
        addDraggable(ed, "ПРЦ", storage.scopeX, storage.scopeY, dp(50 * sc), sw, sh, new PosCB() { @Override public void onMove(float nx, float ny) { storage.scopeX = nx; storage.scopeY = ny; } });
        addDraggable(ed, "ОСМ", storage.inspectX, storage.inspectY, dp(48 * sc), sw, sh, new PosCB() { @Override public void onMove(float nx, float ny) { storage.inspectX = nx; storage.inspectY = ny; } });

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        Button reset = makeAccentBtn("СБРОС", 0xFF334155, Color.WHITE);
        reset.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { storage.resetHudLayout(); rootFrame.removeView(ed); openHudLayoutEditor(); }
        });
        Button save = makeAccentBtn("СОХРАНИТЬ", 0xFFF5A623, 0xFF0A0F16);
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { storage.save(); rootFrame.removeView(ed); Toast.makeText(MainActivity.this, "Раскладка сохранена!", Toast.LENGTH_SHORT).show(); }
        });
        bar.addView(reset, new LinearLayout.LayoutParams(dp(110), dp(40)));
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(dp(140), dp(40)); sLp.leftMargin = dp(10);
        bar.addView(save, sLp);
        FrameLayout.LayoutParams barLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        barLp.bottomMargin = dp(14);
        ed.addView(bar, barLp);

        rootFrame.addView(ed, match());
    }

    private interface PosCB { void onMove(float nx, float ny); }
    private void addDraggable(FrameLayout parent, String label, float rx, float ry, final int sz, final int sw, final int sh, final PosCB cb) {
        final Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        b.setTypeface(null, Typeface.BOLD);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0xAAF5A623);
        g.setStroke(dp(2), Color.WHITE);
        b.setBackground(g);
        final FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(sz, sz);
        lp.leftMargin = Math.round(rx * sw - sz * 0.5f);
        lp.topMargin = Math.round(ry * sh - sz * 0.5f);
        b.setOnTouchListener(new View.OnTouchListener() {
            float dx, dy;
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    dx = e.getRawX() - lp.leftMargin;
                    dy = e.getRawY() - lp.topMargin;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    int nx = Math.max(0, Math.min(sw - sz, Math.round(e.getRawX() - dx)));
                    int ny = Math.max(0, Math.min(sh - sz, Math.round(e.getRawY() - dy)));
                    lp.leftMargin = nx;
                    lp.topMargin = ny;
                    v.setLayoutParams(lp);
                    cb.onMove((nx + sz * 0.5f) / sw, (ny + sz * 0.5f) / sh);
                }
                return true;
            }
        });
        parent.addView(b, lp);
    }

    // ========================== MANDATORY CACHE GATE ==========================
    private boolean requireCache() {
        if (CacheManager.isCacheReady(this)) return true;
        Toast.makeText(this, "Для игры сначала загрузи обязательный кэш!", Toast.LENGTH_SHORT).show();
        showCacheModal(true);
        return false;
    }

    private void showCacheModal() {
        showCacheModal(!CacheManager.isCacheReady(this));
    }

    private void showCacheModal(final boolean mandatory) {
        if (mandatory) {
            cacheGateActive = true;
            rootFrame.removeAllViews();
            ImageView bg = new ImageView(this);
            bg.setImageResource(R.drawable.splash_login);
            bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
            rootFrame.addView(bg, match());
        }

        final FrameLayout modal = new FrameLayout(this);
        modal.setBackgroundColor(mandatory ? 0xD8080C12 : 0xEE080C12);
        modal.setClickable(true);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(22), dp(18), dp(22), dp(18));
        card.setBackground(box(0xFF141C28, 10, 0xFFF5A623, 1.5f));

        boolean ready = CacheManager.isCacheReady(this);
        card.addView(tv(mandatory ? "БЕЗ КЭША ИГРА НЕ ЗАПУСКАЕТСЯ" : "УПРАВЛЕНИЕ КЭШЕМ DRAVEN", Color.WHITE, 16, true));
        card.addView(tv(ready
            ? ("Кэш установлен (" + CacheManager.getManifestFileCount(this) + " файлов, " + String.format(Locale.US, "%.1f МБ", CacheManager.getCacheSizeBytes(this) / (1024.0 * 1024.0)) + ").")
            : "Для запуска DRAVEN обязателен настоящий проверенный кэш (DRAVEN_Cache_HD_1.4GB.zip или SO2CaseSim_Cache.zip с Google Drive). Без него вход в меню и матчи заблокирован.",
            0xFFCBD5E1, 12, false), marginBottom(wrap(), 10));

        final EditText urlEt = makeInput("https://drive.google.com/file/d/...", InputType.TYPE_TEXT_VARIATION_URI);
        urlEt.setText(storage.cacheUrl);
        card.addView(urlEt, marginBottom(matchW(dp(42)), 10));

        final ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        card.addView(pb, marginBottom(matchW(dp(12)), 6));

        final TextView statusTv = tv(mandatory ? "Ожидание ссылки на архив кэша..." : "Можно обновить или переустановить кэш.", 0xFF94A3B8, 11, false);
        card.addView(statusTv, marginBottom(wrap(), 12));

        LinearLayout br = new LinearLayout(this);
        br.setOrientation(LinearLayout.HORIZONTAL);
        final Button dlBtn = makeAccentBtn("СКАЧАТЬ И ПРОВЕРИТЬ", 0xFFF5A623, 0xFF0A0F16);
        dlBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String url = urlEt.getText().toString().trim();
                storage.cacheUrl = url;
                storage.save();
                dlBtn.setEnabled(false);
                CacheManager.downloadAndInstall(MainActivity.this, url, new CacheManager.Listener() {
                    @Override public void onStatus(final String m, final int p) {
                        ui.post(new Runnable() { @Override public void run() { pb.setProgress(p); statusTv.setText(m); } });
                    }
                    @Override public void onSuccess(final int cnt, final long bytes) {
                        ui.post(new Runnable() {
                            @Override public void run() {
                                SoundFx.initFromCache(MainActivity.this);
                                pb.setProgress(100);
                                statusTv.setText("Готово! Проверено " + cnt + " файлов.");
                                dlBtn.setEnabled(true);
                                cacheGateActive = false;
                                Toast.makeText(MainActivity.this, "Кэш проверен и установлен!", Toast.LENGTH_LONG).show();
                                if (storage.signedIn) showMainMenu();
                                else showAuthScreen();
                            }
                        });
                    }
                    @Override public void onError(final String m) {
                        ui.post(new Runnable() { @Override public void run() { statusTv.setText(m); dlBtn.setEnabled(true); } });
                    }
                });
            }
        });
        br.addView(dlBtn, new LinearLayout.LayoutParams(0, dp(40), 1f));
        Button secondaryBtn = makeAccentBtn(mandatory ? "ВЫЙТИ" : "ЗАКРЫТЬ", mandatory ? 0xFF991B1B : 0xFF334155, Color.WHITE);
        secondaryBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (mandatory) {
                    finishAffinity();
                } else {
                    rootFrame.removeView(modal);
                }
            }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(110), dp(40)); clp.leftMargin = dp(8);
        br.addView(secondaryBtn, clp);
        card.addView(br, matchW(ViewGroup.LayoutParams.WRAP_CONTENT));

        modal.addView(card, new FrameLayout.LayoutParams(dp(500), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        rootFrame.addView(modal, match());
    }

    // ========================== UI HELPERS ==========================
    private TextView tv(String t, int col, float sp, boolean bold) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextColor(col);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) v.setTypeface(null, Typeface.BOLD);
        return v;
    }

    private EditText makeInput(String hint, int type) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setHintTextColor(0xFF64748B);
        et.setTextColor(Color.WHITE);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        et.setInputType(type);
        et.setSingleLine(true);
        et.setPadding(dp(12), dp(8), dp(12), dp(8));
        et.setBackground(box(0xFF0A0F16, 6, 0xFF334155, 1));
        return et;
    }

    private Button makeAccentBtn(String label, int bg, int fg) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(fg);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setTypeface(null, Typeface.BOLD);
        b.setAllCaps(false);
        b.setBackground(box(bg, 6, 0x00000000, 0));
        return b;
    }

    private GradientDrawable box(int fill, float rad, int stroke, float sw) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(rad));
        if (sw > 0) g.setStroke(dp(sw), stroke);
        return g;
    }

    private FrameLayout.LayoutParams match() {
        return new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams matchW(int h) {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h);
    }

    private LinearLayout.LayoutParams marginBottom(LinearLayout.LayoutParams lp, float mbDp) {
        lp.bottomMargin = dp(mbDp);
        return lp;
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }
}
