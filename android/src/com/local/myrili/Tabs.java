package com.local.myrili;

/** 页面顺序与滑动换页规则，纯逻辑，可单测。 */
public final class Tabs {

    public static final int HOME = 0;
    public static final int SCHEDULE = 1;
    public static final int COUNTDOWN = 2;
    public static final int GOALS = 3;
    public static final int ALL = 4;
    public static final int SETTINGS = 5;

    /** 底部导航与左右滑动的顺序。 */
    private static final int[] ORDER = {HOME, SCHEDULE, COUNTDOWN, SETTINGS};

    private Tabs() {}

    /**
     * 滑动换页。
     * @param tab 当前页
     * @param dir -1 = 向左滑（往后翻一页），1 = 向右滑（往前翻一页）
     * @return 新的页；到边界或不允许切换时原样返回
     */
    public static int swipe(int tab, int dir) {
        if (tab == GOALS) return dir > 0 ? HOME : GOALS;
        if (tab == ALL) return SCHEDULE;
        int idx = -1;
        for (int i = 0; i < ORDER.length; i++) {
            if (ORDER[i] == tab) { idx = i; break; }
        }
        if (idx < 0) return tab;
        int next = idx - dir;
        if (next < 0 || next >= ORDER.length) return tab;
        return ORDER[next];
    }
}
