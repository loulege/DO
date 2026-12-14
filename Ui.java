package com.local.myrili;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

public class Ui {

    public static final int BG = 0xFFF7F6F2;
    public static final int CARD = 0xFFFFFFFF;
    public static final int TEXT = 0xFF1D2125;
    public static final int MUTED = 0xFF7C8489;
    public static final int FAINT = 0xFFB2B7BB;
    /** 强调色：可以在设置里换。 */
    public static int ACCENT = 0xFF2F6355;
    public static int ACCENT_TINT = 0xFFE6F0EA;

    /** 换颜色时同时算出浅色调。 */
    public static void applyAccent(int base) {
        ACCENT = base;
        int r = (base >> 16) & 0xFF, g = (base >> 8) & 0xFF, b = base & 0xFF;
        int tr = (int) (r + (255 - r) * 0.86f);
        int tg = (int) (g + (255 - g) * 0.86f);
        int tb = (int) (b + (255 - b) * 0.86f);
        ACCENT_TINT = 0xFF000000 | (tr << 16) | (tg << 8) | tb;
    }

    /** 强调色的半透明版本（玻璃主题里做高亮）。 */
    public static int accentFaded(int alpha) {
        return (ACCENT & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }
    public static final int LINE = 0xFFEBE8E1;

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics()));
    }

    public static GradientDrawable rounded(int color, float radiusDp, Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    public static GradientDrawable stroke(int color, float radiusDp, int strokeColor, float sw, Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        g.setStroke(dp(c, sw), strokeColor);
        return g;
    }

    public static TextView tv(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setIncludeFontPadding(false);
        return t;
    }

    public static TextView body(Context c, String s) {
        return tv(c, s, 15, TEXT, false);
    }

    /** 当前是不是毛玻璃主题（由 MainActivity 启动时设置）。 */
    public static boolean glass = false;

    /** 页面背景：原生是纯色，毛玻璃是柔和渐变。 */
    public static android.graphics.drawable.Drawable pageBg(Context c) {
        if (!glass) return new android.graphics.drawable.ColorDrawable(BG);
        return new MeshBackground();
    }

    /** 卡片背景：毛玻璃用半透明白 + 细白描边。 */
    /** 当前卡片风格（0 玻璃 1 描边 2 柔白 3 宣纸 4 极简 5 浮影）。 */
    public static int cardStyle = 0;

    public static android.graphics.drawable.Drawable cardBg(Context c) {
        switch (cardStyle) {
            case 1: {   // 描边卡片
                GradientDrawable g = rounded(0x2EFFFFFF, 18, c);
                g.setStroke(dp(c, 1), accentFaded(0x66));
                return g;
            }
            case 2:     // 柔白卡片
                return rounded(0xF0FFFFFF, 18, c);
            case 3: {   // 宣纸
                GradientDrawable g = rounded(0xFFFDFAF3, 16, c);
                g.setStroke(dp(c, 1), 0xFFE7DFD0);
                return g;
            }
            case 4:     // 极简：几乎看不见的底
                return rounded(0x66FFFFFF, 14, c);
            case 5:     // 浮影
                return rounded(0xFFFFFFFF, 22, c);
        }
        // 0 液态玻璃
        if (!glass) return rounded(CARD, 20, c);
        return new GlassDrawable(dp(c, 26));
    }

    /** 页面背景：有自定义图片就用图片，否则按主题画渐变/纯色。 */
    public static android.graphics.drawable.Drawable background(Context c) {
        String path = Theme.getBg(c);
        if (path != null && path.length() > 0) {
            java.io.File f = new java.io.File(path);
            if (f.exists()) {
                android.graphics.Bitmap bm = decode(f);
                if (bm != null) {
                    return new BitmapBackground(bm, 0x59FFFFFF,
                            Theme.getBgZoom(c), Theme.getBgFocusX(c), Theme.getBgFocusY(c));
                }
            }
        }
        return pageBg(c);
    }

    public static android.graphics.Bitmap decode(java.io.File f) {
        try {
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            android.graphics.BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            int scale = 1;
            while (o.outWidth / (scale * 2) >= 1080) scale *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = scale;
            return android.graphics.BitmapFactory.decodeFile(f.getAbsolutePath(), o);
        } catch (Throwable t) {
            return null;
        }
    }

    public static LinearLayout card(Context c) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(cardBg(c));
        int p = dp(c, 16);
        box.setPadding(p, dp(c, 14), p, dp(c, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(c, 12);
        box.setLayoutParams(lp);
        if (cardStyle == 5) box.setElevation(dp(c, 3f));
        else if (glass) box.setElevation(dp(c, 1.5f));
        return box;
    }

    public static LinearLayout row(Context c) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return r;
    }

    public static View spacer(Context c) {
        View v = new View(c);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, 1, 1f);
        v.setLayoutParams(lp);
        return v;
    }

    public static View gap(Context c, float h) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, h)));
        return v;
    }

    public static View hline(Context c, float topBottomPad) {
        View v = new View(c);
        v.setBackgroundColor(LINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 0.8f)));
        lp.topMargin = dp(c, topBottomPad);
        lp.bottomMargin = dp(c, topBottomPad);
        v.setLayoutParams(lp);
        return v;
    }

    /** 打勾圆圈。 */
    public static TextView check(Context c, boolean done) {
        final TextView v = new TextView(c);
        v.setText(done ? "✓" : "");
        v.setTextSize(13);
        v.setGravity(Gravity.CENTER);
        v.setTextColor(Color.WHITE);
        int size = dp(c, 24);
        v.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        v.setBackground(done ? rounded(ACCENT, 12, c) : stroke(0x00000000, 12, 0xFFC9CDD1, 1.4f, c));
        return v;
    }

    public static ProgressBar progress(Context c, int percent) {
        ProgressBar pb = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        pb.setProgress(percent);
        pb.setProgressTintList(ColorStateList.valueOf(ACCENT));
        pb.setProgressBackgroundTintList(ColorStateList.valueOf(0xFFEDEAE3));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 6));
        lp.topMargin = dp(c, 8);
        pb.setLayoutParams(lp);
        return pb;
    }

    public static TextView tag(Context c, String s, int color, int bg) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(11);
        t.setTextColor(color);
        int ph = dp(c, 6), pv = dp(c, 2);
        t.setPadding(ph, pv, ph, pv);
        t.setBackground(rounded(bg, 6, c));
        return t;
    }

    public static View dots(Context c) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, 6)));
        return v;
    }
}
