package com.local.myrili;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * 液态玻璃主题的背景：米白打底，只叠几处很淡的暖砂、灰绿、雾蓝，
 * 低饱和、没有明显色块边界，翻页时不会出现色差。
 */
public class MeshBackground extends Drawable {

    private final Paint base = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint wash = new Paint(Paint.ANTI_ALIAS_FLAG);

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        int w = b.width(), h = b.height();
        if (w <= 0 || h <= 0) return;

        base.setShader(new LinearGradient(b.left, b.top, b.left, b.bottom,
                new int[]{0xFFFCFBF8, 0xFFF8F6F1, 0xFFF4F5F2},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(b, base);

        // 暖砂（左上）
        wash(c, b.left + w * 0.15f, b.top + h * 0.10f, w * 1.05f, 0x2EEBE0CE);
        // 雾蓝（右上）
        wash(c, b.left + w * 0.92f, b.top + h * 0.22f, w * 0.95f, 0x26DCE6EE);
        // 灰绿（左下）
        wash(c, b.left + w * 0.12f, b.top + h * 0.78f, w * 1.0f, 0x28DDE6DA);
        // 极淡的暖光（下方中间）
        wash(c, b.left + w * 0.6f, b.top + h * 0.98f, w * 1.1f, 0x1FF0E6D6);
    }

    private void wash(Canvas c, float cx, float cy, float radius, int color) {
        wash.setShader(new RadialGradient(cx, cy, radius, color, 0x00FFFFFF,
                Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, radius, wash);
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter cf) {}
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
