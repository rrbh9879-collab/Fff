package com.standoff.casesim;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Enforces mandatory real online connectivity in BOTH menu and 3D gameplay.
 * Pings the real Firebase server every 4s; if offline, overlays a blocking panel:
 * "Потеряно соединение с сервером" with bottom "Выйти" button.
 */
public final class OnlineGuard {
    private final Activity activity;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private FrameLayout overlay;
    private TextView statusSub;
    private volatile boolean active = false;
    private volatile boolean checking = false;
    private volatile long lastRttMs = 0;

    public interface StatusListener {
        void onPingUpdated(boolean online, long rttMs);
    }
    private StatusListener listener;

    private final Runnable checkTask = new Runnable() {
        @Override
        public void run() {
            if (!active) return;
            runCheckNow();
            handler.postDelayed(this, 4000);
        }
    };

    public OnlineGuard(Activity activity, StatusListener listener) {
        this.activity = activity;
        this.listener = listener;
        buildOverlay();
    }

    public long getLastRttMs() { return lastRttMs; }

    public void start() {
        if (active) return;
        active = true;
        handler.post(checkTask);
    }

    public void stop() {
        active = false;
        handler.removeCallbacks(checkTask);
    }

    public void runCheckNow() {
        if (checking) return;
        checking = true;
        new Thread(new Runnable() {
            @Override
            public void run() {
                final FirebaseServer.PingResult res = FirebaseServer.pingServer(activity, 3500);
                lastRttMs = res.rttMs;
                checking = false;
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!active) return;
                        if (listener != null) listener.onPingUpdated(res.online, res.rttMs);
                        if (res.online) {
                            overlay.setVisibility(View.GONE);
                        } else {
                            statusSub.setText(res.error != null ? res.error : "Проверь интернет-подключение и попробуй снова.");
                            overlay.setVisibility(View.VISIBLE);
                            overlay.bringToFront();
                        }
                    }
                });
            }
        }).start();
    }

    private void buildOverlay() {
        overlay = new FrameLayout(activity);
        overlay.setBackgroundColor(0xEE080C12);
        overlay.setClickable(true);
        overlay.setFocusable(true);
        overlay.setVisibility(View.GONE);

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(28), dp(24), dp(28), dp(22));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF141B26);
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1.5f), 0xFFEF4444);
        card.setBackground(bg);

        TextView icon = new TextView(activity);
        icon.setText("!");
        icon.setTextColor(0xFFEF4444);
        icon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        icon.setTypeface(null, Typeface.BOLD);
        icon.setGravity(Gravity.CENTER);
        GradientDrawable icBg = new GradientDrawable();
        icBg.setShape(GradientDrawable.OVAL);
        icBg.setColor(0x28EF4444);
        icBg.setStroke(dp(2), 0xFFEF4444);
        icon.setBackground(icBg);
        LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(dp(54), dp(54));
        icLp.bottomMargin = dp(14);
        card.addView(icon, icLp);

        TextView title = new TextView(activity);
        title.setText("Потеряно соединение с сервером");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(null, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        card.addView(title);

        statusSub = new TextView(activity);
        statusSub.setText("Игра требует активного интернет-соединения.");
        statusSub.setTextColor(0xFFCBD5E1);
        statusSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        statusSub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(8);
        subLp.bottomMargin = dp(18);
        card.addView(statusSub, subLp);

        Button retryBtn = new Button(activity);
        retryBtn.setText("ПОВТОРИТЬ ПОДКЛЮЧЕНИЕ");
        retryBtn.setTextColor(0xFF0A0F16);
        retryBtn.setTypeface(null, Typeface.BOLD);
        GradientDrawable rBg = new GradientDrawable();
        rBg.setColor(0xFFF5A623);
        rBg.setCornerRadius(dp(6));
        retryBtn.setBackground(rBg);
        retryBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                statusSub.setText("Проверка соединения...");
                runCheckNow();
            }
        });
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(dp(280), dp(42));
        rLp.bottomMargin = dp(10);
        card.addView(retryBtn, rLp);

        Button exitBtn = new Button(activity);
        exitBtn.setText("ВЫЙТИ");
        exitBtn.setTextColor(Color.WHITE);
        exitBtn.setTypeface(null, Typeface.BOLD);
        GradientDrawable eBg = new GradientDrawable();
        eBg.setColor(0xFFDC2626);
        eBg.setCornerRadius(dp(6));
        exitBtn.setBackground(eBg);
        exitBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                activity.finishAffinity();
            }
        });
        card.addView(exitBtn, new LinearLayout.LayoutParams(dp(280), dp(42)));

        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(dp(420), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        overlay.addView(card, clp);

        activity.addContentView(overlay, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, activity.getResources().getDisplayMetrics()));
    }
}
