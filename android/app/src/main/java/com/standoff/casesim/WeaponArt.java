package com.standoff.casesim;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

public final class WeaponArt {

    private WeaponArt() {}

    public static void draw(Canvas canvas, Models.SkinDef skin, RectF bounds) {
        float w = bounds.width();
        float h = bounds.height();
        float cx = bounds.centerX();
        float cy = bounds.centerY();

        canvas.save();
        canvas.translate(cx, cy);
        float scale = Math.min(w / 140f, h / 66f);
        canvas.scale(scale, scale);

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setStyle(Paint.Style.FILL);
        fill.setShader(new LinearGradient(-60, -20, 60, 20, skin.accentA, skin.accentB, Shader.TileMode.CLAMP));

        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(2.2f);
        stroke.setColor(Color.argb(190, 240, 245, 255));
        stroke.setStrokeJoin(Paint.Join.ROUND);

        Paint dark = new Paint(Paint.ANTI_ALIAS_FLAG);
        dark.setColor(0xFF1A222E);

        Path p = new Path();
        switch (skin.type) {
            case RIFLE:
                // Stock
                p.moveTo(-58, -4); p.lineTo(-34, -8); p.lineTo(-34, 8); p.lineTo(-56, 16); p.close();
                // Receiver + barrel
                p.moveTo(-34, -10); p.lineTo(24, -10); p.lineTo(24, -6); p.lineTo(58, -6); p.lineTo(58, -1);
                p.lineTo(24, -1); p.lineTo(24, 6); p.lineTo(-34, 6); p.close();
                // Handguard
                p.addRect(2, -11, 30, 5, Path.Direction.CW);
                // Magazine curved
                Path mag = new Path();
                mag.moveTo(-4, 5); mag.lineTo(8, 5); mag.lineTo(13, 25); mag.lineTo(1, 25); mag.close();
                canvas.drawPath(mag, dark);
                canvas.drawPath(p, fill);
                canvas.drawPath(p, stroke);
                canvas.drawRect(-18, 6, -10, 21, dark);
                break;

            case SNIPER:
                // Scope
                canvas.drawRect(-16, -21, 14, -13, dark);
                canvas.drawRect(-10, -14, -5, -8, dark);
                canvas.drawRect(5, -14, 10, -8, dark);
                // Long body
                p.moveTo(-62, -2); p.lineTo(-38, -7); p.lineTo(26, -7); p.lineTo(26, -4);
                p.lineTo(64, -4); p.lineTo(64, 0); p.lineTo(26, 0); p.lineTo(26, 7);
                p.lineTo(-38, 7); p.lineTo(-62, 13); p.close();
                canvas.drawPath(p, fill);
                canvas.drawPath(p, stroke);
                canvas.drawRect(-6, 7, 4, 19, dark);
                break;

            case PISTOL:
                p.moveTo(-28, -14); p.lineTo(30, -14); p.lineTo(30, 0); p.lineTo(-4, 0);
                p.lineTo(-10, 22); p.lineTo(-27, 22); p.lineTo(-22, 0); p.lineTo(-28, 0); p.close();
                canvas.drawPath(p, fill);
                canvas.drawPath(p, stroke);
                canvas.drawRect(-18, -10, 22, -4, dark);
                break;

            case SMG:
                p.moveTo(-36, -12); p.lineTo(24, -12); p.lineTo(24, -6); p.lineTo(44, -6);
                p.lineTo(44, 0); p.lineTo(24, 0); p.lineTo(24, 8); p.lineTo(-20, 8);
                p.lineTo(-26, 20); p.lineTo(-36, 20); p.close();
                canvas.drawRect(-4, 8, 6, 24, dark);
                canvas.drawPath(p, fill);
                canvas.drawPath(p, stroke);
                break;

            case SHOTGUN:
                p.moveTo(-58, 0); p.lineTo(-30, -9); p.lineTo(54, -9); p.lineTo(54, 0);
                p.lineTo(34, 0); p.lineTo(34, 5); p.lineTo(-30, 5); p.lineTo(-56, 15); p.close();
                canvas.drawPath(p, fill);
                canvas.drawPath(p, stroke);
                canvas.drawRect(8, 2, 28, 8, dark);
                break;

            case KNIFE_KARAMBIT:
                // Curved claw blade
                p.moveTo(-8, 6);
                p.quadTo(12, -26, 48, -10);
                p.quadTo(22, -10, 8, 12);
                p.close();
                canvas.drawPath(p, fill);
                canvas.drawPath(p, stroke);
                // Handle & finger ring
                Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
                ring.setColor(0xFF1F2937);
                ring.setStyle(Paint.Style.STROKE);
                ring.setStrokeWidth(7f);
                canvas.drawCircle(-32, 6, 10, ring);
                canvas.drawLine(-24, 6, 2, 8, ring);
                break;

            case KNIFE_BUTTERFLY:
                p.moveTo(0, -5); p.lineTo(52, -2); p.lineTo(42, 7); p.lineTo(0, 5); p.close();
                canvas.drawPath(p, fill);
                canvas.drawPath(p, stroke);
                canvas.drawRoundRect(new RectF(-46, -12, -2, -2), 4, 4, dark);
                canvas.drawRoundRect(new RectF(-46, 2, -2, 12), 4, 4, dark);
                break;

            case KNIFE_M9:
            case KNIFE_FLIP:
            default:
                p.moveTo(-2, -9); p.lineTo(44, -9); p.lineTo(58, -1); p.lineTo(42, 7); p.lineTo(-2, 7); p.close();
                canvas.drawPath(p, fill);
                canvas.drawPath(p, stroke);
                canvas.drawRoundRect(new RectF(-46, -6, -4, 6), 4, 4, dark);
                canvas.drawRect(-6, -12, -1, 10, fill);
                break;
        }
        canvas.restore();
    }
}
