package com.local.myrili;

import android.content.Context;
import android.content.SharedPreferences;

/** 外观主题：native 原生 / glass 毛玻璃。 */
public final class Theme {

    public static final String NATIVE = "native";
    public static final String GLASS = "glass";
    private static final String PREF = "app";

    private Theme() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static String get(Context c) {
        return sp(c).getString("theme", NATIVE);
    }

    public static void set(Context c, String v) {
        sp(c).edit().putString("theme", v).apply();
    }

    public static boolean isGlass(Context c) {
        return GLASS.equals(get(c));
    }

    /** 可选强调色：名字 + 色值。 */
    public static final String[] ACCENT_NAMES = {"松绿", "靛蓝", "玫瑰", "赭石", "紫檀", "石墨"};
    public static final int[] ACCENT_COLORS = {
            0xFF2F6355, 0xFF35506B, 0xFFA84A5E, 0xFF9A6B3F, 0xFF6B4E8E, 0xFF3C4046};

    public static int getAccent(Context c) {
        return sp(c).getInt("accent", ACCENT_COLORS[0]);
    }

    public static void setAccent(Context c, int color) {
        sp(c).edit().putInt("accent", color).apply();
    }

    /** 自定义背景图路径（空字符串表示用默认渐变）。 */
    public static String getBg(Context c) {
        return sp(c).getString("bg", "");
    }

    public static void setBg(Context c, String path) {
        sp(c).edit().putString("bg", path == null ? "" : path).apply();
    }

    /** 背景取景：缩放倍数和焦点（图片上的相对位置 0–1）。 */
    public static float getBgZoom(Context c) { return sp(c).getFloat("bgZoom", 1f); }
    public static float getBgFocusX(Context c) { return sp(c).getFloat("bgFx", 0.5f); }
    public static float getBgFocusY(Context c) { return sp(c).getFloat("bgFy", 0.5f); }

    public static void setBgFraming(Context c, float zoom, float fx, float fy) {
        sp(c).edit()
                .putFloat("bgZoom", zoom)
                .putFloat("bgFx", fx)
                .putFloat("bgFy", fy)
                .apply();
    }

    /** 卡片（气泡）风格。 */
    public static final String[] CARD_NAMES = {"液态玻璃", "描边卡片", "柔白卡片", "宣纸", "极简", "浮影"};

    public static int getCard(Context c) {
        int v = sp(c).getInt("card", 0);
        return v < 0 || v >= CARD_NAMES.length ? 0 : v;
    }

    public static void setCard(Context c, int v) {
        sp(c).edit().putInt("card", v).apply();
    }

    public static int accentIndex(Context c) {
        int cur = getAccent(c);
        for (int i = 0; i < ACCENT_COLORS.length; i++) if (ACCENT_COLORS[i] == cur) return i;
        return 0;
    }
}
