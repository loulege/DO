package com.local.myrili;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * 液态玻璃面板：清透白（不是磨砂），靠亮边、左上镜面高光和底部接触阴影撑出厚度。
 * 圆角边缘比中心更“亮”，模拟边缘折射。
 */
public class GlassDrawable extends Drawable {

    private final Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mirror = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint contact = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final float radius;

    public GlassDrawable(float radiusPx) {
        this.radius = radiusPx;
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        if (b.width() <= 0 || b.height() <= 0) return;
        r.set(b.left + 0.5f, b.top + 0.5f, b.right - 0.5f, b.bottom - 0.5f);

        // 1) 玻璃本体：清透白，顶部略亮
        body.setShader(new LinearGradient(r.left, r.top, r.left, r.bottom,
                0x3DFFFFFF, 0x17FFFFFF, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, radius, radius, body);

        // 2) 左上角镜面高光
        mirror.setShader(new RadialGradient(
                r.left + r.width() * 0.22f, r.top + r.height() * 0.10f,
                Math.max(r.width() * 0.9f, 1f), 0x5CFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, radius, radius, mirror);

        // 3) 底部接触阴影与环境遮蔽
        contact.setShader(new LinearGradient(r.left, r.bottom - r.height() * 0.45f,
                r.left, r.bottom, 0x00000000, 0x1A000000, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, radius, radius, contact);

        // 4) 1px 亮边 + 内层细边（二次折射的感觉）
        edge.setStyle(Paint.Style.STROKE);
        edge.setShader(null);
        edge.setColor(0xC4FFFFFF);
        edge.setStrokeWidth(1.2f);
        c.drawRoundRect(r, radius, radius, edge);

        RectF inner = new RectF(r);
        inner.inset(1.6f, 1.6f);
        edge.setColor(0x40FFFFFF);
        edge.setStrokeWidth(0.8f);
        c.drawRoundRect(inner, Math.max(radius - 1.6f, 1f), Math.max(radius - 1.6f, 1f), edge);
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter cf) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
