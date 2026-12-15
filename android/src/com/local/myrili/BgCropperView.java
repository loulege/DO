package com.local.myrili;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

/** 背景取景器：单指拖动选择画面位置，双指缩放。 */
public class BgCropperView extends View {

    private Bitmap bmp;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF dst = new RectF();
    private final ScaleGestureDetector pinch;

    private float zoom = 1f;
    private float fx = 0.5f, fy = 0.5f;   // 顶点落在画面中心的图片位置
    private float lastX, lastY;
    private boolean dragging;

    public BgCropperView(Context c) {
        super(c);
        pinch = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector d) {
                zoom = Math.min(3.5f, Math.max(1f, zoom * d.getScaleFactor()));
                clampFocus();
                invalidate();
                return true;
            }
        });
    }

    public void setBitmap(Bitmap b) {
        bmp = b;
        zoom = 1f;
        fx = 0.5f;
        fy = 0.5f;
        invalidate();
    }

    public void setInitial(float z, float x, float y) {
        zoom = Math.min(3.5f, Math.max(1f, z));
        fx = x;
        fy = y;
        post(new Runnable() {
            public void run() { clampFocus(); invalidate(); }
        });
    }

    public float getZoom() { return zoom; }
    public float getFocusX() { return fx; }
    public float getFocusY() { return fy; }

    private float drawnW() {
        if (bmp == null || getWidth() == 0) return 1;
        float cover = Math.max(getWidth() / (float) bmp.getWidth(), getHeight() / (float) bmp.getHeight());
        return bmp.getWidth() * cover * zoom;
    }

    private float drawnH() {
        if (bmp == null || getHeight() == 0) return 1;
        float cover = Math.max(getWidth() / (float) bmp.getWidth(), getHeight() / (float) bmp.getHeight());
        return bmp.getHeight() * cover * zoom;
    }

    private void clampFocus() {
        float dw = drawnW(), dh = drawnH();
        float minX = getWidth() / (2f * dw), minY = getHeight() / (2f * dh);
        fx = Math.min(1f - minX, Math.max(minX, fx));
        fy = Math.min(1f - minY, Math.max(minY, fy));
        if (dw <= getWidth()) fx = 0.5f;
        if (dh <= getHeight()) fy = 0.5f;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (bmp == null) return;
        float dw = drawnW(), dh = drawnH();
        float left = getWidth() / 2f - fx * dw;
        float top = getHeight() / 2f - fy * dh;
        dst.set(left, top, left + dw, top + dh);
        c.drawBitmap(bmp, null, dst, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        pinch.onTouchEvent(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastX = e.getX();
                lastY = e.getY();
                dragging = true;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging && e.getPointerCount() == 1) {
                    float dx = e.getX() - lastX;
                    float dy = e.getY() - lastY;
                    lastX = e.getX();
                    lastY = e.getY();
                    fx -= dx / drawnW();
                    fy -= dy / drawnH();
                    clampFocus();
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                return true;
        }
        return true;
    }
}
