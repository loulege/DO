package com.local.myrili.tests;

import com.local.myrili.Tabs;

import java.util.ArrayList;

public class TabsTest {

    private static int passed = 0;
    private static final ArrayList<String> failures = new ArrayList<String>();

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else failures.add(name);
    }

    public static void main(String[] args) {
        // 向左滑（dir=-1）= 往后翻
        check("首页向左滑到日程", Tabs.swipe(Tabs.HOME, -1) == Tabs.SCHEDULE);
        check("日程向左滑到倒数日", Tabs.swipe(Tabs.SCHEDULE, -1) == Tabs.COUNTDOWN);
        check("倒数日向左滑到设置", Tabs.swipe(Tabs.COUNTDOWN, -1) == Tabs.SETTINGS);
        check("设置向左滑到头，停在原地", Tabs.swipe(Tabs.SETTINGS, -1) == Tabs.SETTINGS);
        check("设置向右滑回倒数日", Tabs.swipe(Tabs.SETTINGS, 1) == Tabs.COUNTDOWN);
        check("首页向左滑不会跳过头", Tabs.swipe(Tabs.HOME, -1) != Tabs.COUNTDOWN);

        // 向右滑（dir=1）= 往前翻
        check("日程向右滑回首页", Tabs.swipe(Tabs.SCHEDULE, 1) == Tabs.HOME);
        check("倒数日向右滑回日程", Tabs.swipe(Tabs.COUNTDOWN, 1) == Tabs.SCHEDULE);
        check("首页向右滑到头，停在原地", Tabs.swipe(Tabs.HOME, 1) == Tabs.HOME);

        // 目标页不在导航条里
        check("目标页向右滑回首页", Tabs.swipe(Tabs.GOALS, 1) == Tabs.HOME);
        check("目标页向左滑不换页", Tabs.swipe(Tabs.GOALS, -1) == Tabs.GOALS);

        // 全部日程页
        check("全部日程页滑回日程", Tabs.swipe(Tabs.ALL, 1) == Tabs.SCHEDULE);
        check("全部日程页向左滑也回日程", Tabs.swipe(Tabs.ALL, -1) == Tabs.SCHEDULE);

        // 连续滑三次回到末尾
        int t = Tabs.HOME;
        t = Tabs.swipe(t, -1);
        t = Tabs.swipe(t, -1);
        check("连滑两次到倒数日", t == Tabs.COUNTDOWN);
        check("第三次到设置", Tabs.swipe(t, -1) == Tabs.SETTINGS);

        // 来回不丢状态
        int back = Tabs.swipe(Tabs.swipe(Tabs.HOME, -1), 1);
        check("滑过去再滑回来回到首页", back == Tabs.HOME);

        System.out.println("通过 " + passed + " 项，失败 " + failures.size() + " 项");
        for (String f : failures) System.out.println("  ✗ " + f);
        if (!failures.isEmpty()) System.exit(1);
        System.out.println("全部通过");
    }
}
