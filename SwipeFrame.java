package com.local.myrili;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;

/**
 * 左右滑动切页：滑动时下一屏会跟着手指一起露出来（有点像网页版的横向翻页），
 * 阈值 8% 宽度或 700px/s 的轻扫就翻页。
 */
public class SwipeFrame extends FrameLayout {

    public interface Listener {
        /** dir: -1 向左滑（下一页），1 向右滑（上一页） */
        void onSwiped(int dir);
    }

    public interface Preview {
        /** 拿到相邻页的视图；到边界返回 null。dir: -1 下一页，1 上一页 */
        View viewFor(int dir);
        /** 动画结束后真正切页 */
        void commit(int dir);
    }

    private static final float THRESHOLD_RATIO = 0.08f;
    private static final float FLING_VELOCITY = 700f;
    private static final float SLIDE_RATIO = 0.5f;

    private Listener listener;
    private Preview preview;

    private float downX, downY;
    private boolean horizontal, decided, animating;
    private final int slop;
    private VelocityTracker tracker;

    private View neighbor;
    private int neighborDir;

    public SwipeFrame(Context c) {
        super(c);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
    }

    public void setListener(Listener l) { listener = l; }
    public void setPreview(Preview p) { preview = p; }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (animating) return false;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = ev.getX();
                downY = ev.getY();
                decided = false;
                horizontal = false;
                if (tracker == null) tracker = VelocityTracker.obtain();
                tracker.clear();
                tracker.addMovement(ev);
                return false;
            case MotionEvent.ACTION_MOVE: {
                if (tracker != null) tracker.addMovement(ev);
                float dx = Math.abs(ev.getX() - downX);
                float dy = Math.abs(ev.getY() - downY);
                if (!decided && Math.max(dx, dy) > slop) {
                    decided = true;
                    horizontal = dx >= dy;
                }
                return horizontal;
            }
            default:
                return false;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (getChildCount() == 0 || animating) return false;
        View child = getChildAt(0);
        float dx = ev.getX() - downX;
        float w = Math.max(getWidth(), 1);

        if (tracker != null) tracker.addMovement(ev);

        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_MOVE: {
                if (Math.abs(dx) > slop && neighbor == null) buildNeighbor(dx);
                child.setTranslationX(dx);
                if (neighbor != null) {
                    neighbor.setTranslationX(dx + (neighborDir < 0 ? w : -w));
                } else {
                    child.setAlpha(1f - Math.min(0.35f, Math.abs(dx) / w * 0.7f));
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                float vx = 0f;
                if (tracker != null) {
                    tracker.computeCurrentVelocity(1000);
                    vx = tracker.getXVelocity();
                    tracker.recycle();
                    tracker = null;
                }
                boolean far = Math.abs(dx) > w * THRESHOLD_RATIO;
                boolean fling = Math.abs(vx) > FLING_VELOCITY && Math.abs(dx) > 12f;
                if (far || fling) {
                    if (neighbor != null) {
                        commitSlide();
                    } else if (listener != null) {
                        slideOut(dx < 0 ? -1 : 1);
                    } else {
                        settleBack();
                    }
                } else {
                    settleBack();
                }
                return true;
            }
            default:
                return true;
        }
    }

    private void buildNeighbor(float dx) {
        if (preview == null || neighbor != null) return;
        int dir = dx < 0 ? -1 : 1;
        View v = preview.viewFor(dir);
        if (v == null) return;
        neighborDir = dir;
        neighbor = v;
        addView(v, new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        v.setTranslationX(dir < 0 ? getWidth() : -getWidth());
    }

    /** 相邻页已经跟着手指走了一段：直接把两页一起滑到底。 */
    private void commitSlide() {
        animating = true;
        final View child = getChildAt(0);
        final View n = neighbor;
        final int dir = neighborDir;
        float w = Math.max(getWidth(), 1);
        child.animate()
                .translationX(dir < 0 ? -w : w)
                .setDuration(180)
                .setInterpolator(new DecelerateInterpolator(1.5f))
                .start();
        n.animate()
                .translationX(0)
                .setDuration(180)
                .setInterpolator(new DecelerateInterpolator(1.5f))
                .withEndAction(new Runnable() {
                    public void run() {
                        removeView(n);
                        neighbor = null;
                        child.setTranslationX(0);
                        animating = false;
                        if (preview != null) preview.commit(dir);
                    }
                })
                .start();
    }

    /** 没翻过去：两页各自归位。 */
    private void settleBack() {
        float w = Math.max(getWidth(), 1);
        if (getChildCount() > 0) {
            View child = getChildAt(0);
            child.animate().translationX(0).alpha(1f).setDuration(160)
                    .setInterpolator(new DecelerateInterpolator(1.5f)).start();
        }
        if (neighbor != null) {
            final View n = neighbor;
            neighbor = null;
            n.animate().translationX(n.getTranslationX() > 0 ? w : -w).setDuration(140)
                    .setInterpolator(new DecelerateInterpolator(1.4f))
                    .withEndAction(new Runnable() {
                        public void run() { removeView(n); }
                    })
                    .start();
        }
    }

    /** 到边界、没有相邻页可预览时，用位移 + 淡出表示「划不过去」。 */
    private void slideOut(final int dir) {
        final View child = getChildAt(0);
        animating = true;
        float w = Math.max(getWidth(), 1);
        child.animate()
                .translationX(dir < 0 ? -w * SLIDE_RATIO : w * SLIDE_RATIO)
                .alpha(0.45f)
                .setDuration(130)
                .setInterpolator(new DecelerateInterpolator(1.8f))
                .withEndAction(new Runnable() {
                    public void run() {
                        animating = false;
                        if (listener != null) listener.onSwiped(dir);
                    }
                })
                .start();
    }

    public void bounce() {
        settleBack();
    }

    public void enterFrom(int side) {
        if (getChildCount() == 0) return;
        final View v = getChildAt(0);
        float w = Math.max(getWidth(), 1);
        v.setTranslationX(side < 0 ? w * SLIDE_RATIO : -w * SLIDE_RATIO);
        v.setAlpha(0.45f);
        v.animate().translationX(0).alpha(1f).setDuration(220)
                .setInterpolator(new DecelerateInterpolator(1.5f)).start();
    }
}
