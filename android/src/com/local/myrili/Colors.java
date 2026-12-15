package com.local.myrili;

/** 主题色方案 + 颜色计算（纯逻辑，可单测）。 */
public final class Colors {

    public static final String[] NAMES = {"松绿", "墨蓝", "樱粉", "紫罗兰", "琥珀", "石墨"};
    public static final int[] VALUES = {
            0xFF2F6355, 0xFF2B4C7E, 0xFF9E3D63, 0xFF5B4B8A, 0xFF8A5A2B, 0xFF3C4146};

    public static final int DEFAULT = VALUES[0];

    private Colors() {}

    /** 把主题色按 12% 混白，得到浅色底（用于选中态、标签底）。 */
    public static int tint(int base) {
        int r = (base >> 16) & 0xFF;
        int g = (base >> 8) & 0xFF;
        int b = base & 0xFF;
        int tr = (int) Math.round(r * 0.12 + 255 * 0.88);
        int tg = (int) Math.round(g * 0.12 + 255 * 0.88);
        int tb = (int) Math.round(b * 0.12 + 255 * 0.88);
        return 0xFF000000 | (tr << 16) | (tg << 8) | tb;
    }

    public static int indexOf(int color) {
        for (int i = 0; i < VALUES.length; i++) if (VALUES[i] == color) return i;
        return 0;
    }
}
