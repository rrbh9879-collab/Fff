package com.standoff.casesim;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.PathInterpolator;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class RouletteView extends View {

    public interface Callback {
        void onTick();
        void onFinish(Models.SkinDef winner);
    }

    private final List<Models.SkinDef> strip = new ArrayList<>();
    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cardPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint needlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF cardRect = new RectF();
    private final RectF artRect = new RectF();

    private float scrollX = 0f;
    private float itemWidth;
    private float itemGap;
    private int lastTickIndex = -1;
    private boolean spinning = false;
    private ValueAnimator animator;
    private final Random rng = new Random();

    public RouletteView(Context ctx) {
        super(ctx);
        float d = ctx.getResources().getDisplayMetrics().density;
        itemWidth = 112f * d;
        itemGap = 8f * d;

        bgPaint.setColor(0xFF0A0E14);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(1.2f * d);
        borderPaint.setColor(0xFF232C3A);

        textPaint.setColor(0xFFF1F5F9);
        textPaint.setTextSize(11f * d);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        subTextPaint.setColor(0xFF94A3B8);
        subTextPaint.setTextSize(9.5f * d);

        needlePaint.setColor(0xFFF5A623);
        needlePaint.setStrokeWidth(3f * d);

        // Seed preview strip
        for (int i = 0; i < 20; i++) {
            strip.add(Models.SKINS.get(i % Models.SKINS.size()));
        }
    }

    public boolean isSpinning() {
        return spinning;
    }

    public void previewCase(Models.CaseDef caseDef) {
        if (spinning) return;
        strip.clear();
        List<Models.SkinDef> pool = Models.skinsInCollection(caseDef.collection);
        for (int i = 0; i < 24; i++) {
            strip.add(pool.get(i % pool.size()));
        }
        scrollX = 0;
        invalidate();
    }

    public void spin(Models.CaseDef caseDef, final Models.SkinDef winner, final Callback cb) {
        if (spinning) return;
        spinning = true;
        lastTickIndex = -1;

        strip.clear();
        final int winIndex = 36;
        for (int i = 0; i < 46; i++) {
            if (i == winIndex) {
                strip.add(winner);
            } else {
                strip.add(Models.rollFromCase(caseDef, rng));
            }
        }

        float w = getWidth() > 0 ? getWidth() : getResources().getDisplayMetrics().widthPixels;
        float stride = itemWidth + itemGap;
        float jitter = (rng.nextFloat() - 0.5f) * (itemWidth * 0.52f);
        float targetX = (winIndex * stride) + (itemWidth / 2f) - (w / 2f) + jitter;
        scrollX = 0f;

        if (animator != null) animator.cancel();
        animator = ValueAnimator.ofFloat(0f, targetX);
        animator.setDuration(4600);
        animator.setInterpolator(new PathInterpolator(0.12f, 0.90f, 0.18f, 1.0f));
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator va) {
                scrollX = (Float) va.getAnimatedValue();
                float centerWorld = scrollX + (getWidth() / 2f);
                int idx = (int) (centerWorld / stride);
                if (idx != lastTickIndex && idx >= 0 && idx < strip.size()) {
                    lastTickIndex = idx;
                    if (cb != null) cb.onTick();
                }
                invalidate();
            }
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                spinning = false;
                if (cb != null) cb.onFinish(winner);
            }
        });
        animator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float d = getResources().getDisplayMetrics().density;
        float r = 10f * d;

        canvas.drawRoundRect(0, 0, w, h, r, r, bgPaint);

        float stride = itemWidth + itemGap;
        float padV = 10f * d;
        float cardH = h - padV * 2f;

        canvas.save();
        for (int i = 0; i < strip.size(); i++) {
            float x = i * stride - scrollX;
            if (x + itemWidth < -10 || x > w + 10) continue;

            Models.SkinDef skin = strip.get(i);
            cardRect.set(x, padV, x + itemWidth, padV + cardH);

            cardPaint.setShader(new LinearGradient(
                x, padV, x, padV + cardH,
                0xFF151C27,
                Color.argb(180, Color.red(skin.rarity.bgTint), Color.green(skin.rarity.bgTint), Color.blue(skin.rarity.bgTint)),
                Shader.TileMode.CLAMP
            ));
            canvas.drawRoundRect(cardRect, 8f * d, 8f * d, cardPaint);
            canvas.drawRoundRect(cardRect, 8f * d, 8f * d, borderPaint);

            // Rarity bottom stripe
            barPaint.setColor(skin.rarity.color);
            canvas.drawRect(x + 2 * d, padV + cardH - 4.5f * d, x + itemWidth - 2 * d, padV + cardH - 1 * d, barPaint);

            // Weapon art
            artRect.set(x + 8 * d, padV + 10 * d, x + itemWidth - 8 * d, padV + cardH - 36 * d);
            WeaponArt.draw(canvas, skin, artRect);

            // Labels
            String wn = skin.weapon;
            if (wn.length() > 14) wn = wn.substring(0, 12) + "…";
            String sn = skin.name;
            if (sn.length() > 14) sn = sn.substring(0, 12) + "…";
            canvas.drawText(sn, x + 8 * d, padV + cardH - 22 * d, textPaint);
            canvas.drawText(wn, x + 8 * d, padV + cardH - 10 * d, subTextPaint);
        }
        canvas.restore();

        // Outer border
        borderPaint.setColor(0xFF2B3648);
        canvas.drawRoundRect(1, 1, w - 1, h - 1, r, r, borderPaint);

        // Edge fades
        Paint fade = new Paint();
        fade.setShader(new LinearGradient(0, 0, 38 * d, 0, 0xEE0A0E14, 0x000A0E14, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, 38 * d, h, fade);
        fade.setShader(new LinearGradient(w - 38 * d, 0, w, 0, 0x000A0E14, 0xEE0A0E14, Shader.TileMode.CLAMP));
        canvas.drawRect(w - 38 * d, 0, w, h, fade);

        // Center amber needle
        float cx = w / 2f;
        canvas.drawLine(cx, 0, cx, h, needlePaint);
    }
}
