package com.local.myrili.tests;

import com.local.myrili.RecentWindow;

import java.util.ArrayList;

public class RecentWindowTest {

    private static int passed = 0;
    private static final ArrayList<String> failures = new ArrayList<String>();

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else failures.add(name);
    }

    public static void main(String[] args) {
        RecentWindow w = new RecentWindow();
        long t = 1000000L;
        long win = 90000L;

        check("第一次接受", w.accept("a", t, win));
        check("窗口内同一键拒绝", !w.accept("a", t + 1000, win));
        check("窗口外同一键接受", w.accept("a", t + win + 1, win));
        check("不同键互不影响", w.accept("b", t + 2000, win));
        check("null 键不拦", w.accept(null, t, win));

        RecentWindow cap = new RecentWindow();
        for (int i = 0; i < 80; i++) cap.accept("k" + i, t + i, win);
        check("容量有上限", cap.size() <= 50);

        RecentWindow reset = new RecentWindow();
        reset.accept("a", t, win);
        reset.clear();
        check("清空后可再次接受", reset.accept("a", t + 1, win));

        System.out.println("通过 " + passed + " 项，失败 " + failures.size() + " 项");
        for (String f : failures) System.out.println("  ✗ " + f);
        if (!failures.isEmpty()) System.exit(1);
        System.out.println("全部通过");
    }
}
