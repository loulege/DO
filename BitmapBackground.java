package com.local.myrili;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** 用户导入的背景图：按设定的缩放和焦点铺满，上面加一层淡白蒙版保证文字清楚。 */
public class BitmapBackground extends Drawable {

    private final Bitmap bmp;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint scrim = new Paint();
    private final RectF dst = new RectF();
    private final float zoom, fx, fy;

    public BitmapBackground(Bitmap b, int scrimColor, float zoom, float fx, float fy) {
        bmp = b;
        this.zoom = Math.max(1f, zoom);
        this.fx = Math.min(1f, Math.max(0f, fx));
        this.fy = Math.min(1f, Math.max(0f, fy));
        scrim.setColor(scrimColor);
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        if (bmp == null || bmp.isRecycled() || b.width() <= 0) return;

        float cover = Math.max(b.width() / (float) bmp.getWidth(), b.height() / (float) bmp.getHeight());
        float scale = cover * zoom;
        float dw = bmp.getWidth() * scale, dh = bmp.getHeight() * scale;

        // 让图片上的焦点落在视图中心，再夹住不留空边
        float left = b.left + b.width() / 2f - fx * dw;
        float top = b.top + b.height() / 2f - fy * dh;
        left = Math.min(b.left, Math.max(b.left + b.width() - dw, left));
        top = Math.min(b.top, Math.max(b.top + b.height() - dh, top));

        dst.set(left, top, left + dw, top + dh);
        c.drawBitmap(bmp, null, dst, paint);
        if (scrim.getAlpha() > 0) c.drawRect(b, scrim);
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter cf) {}
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
