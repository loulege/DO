package com.local.myrili.tests;

import com.local.myrili.Calc;
import com.local.myrili.Model;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** 纯逻辑测试：不依赖 Android，直接在电脑上跑。 */
public class LogicTest {

    private static int passed = 0;
    private static final List<String> failures = new ArrayList<String>();

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else failures.add(name);
    }

    private static void eq(String name, long expect, long actual) {
        check(name + "（期望 " + expect + "，实际 " + actual + "）", expect == actual);
    }

    private static void eqS(String name, String expect, String actual) {
        check(name + "（期望 " + expect + "，实际 " + actual + "）",
                expect == null ? actual == null : expect.equals(actual));
    }

    public static void main(String[] args) {
        LocalDate today = LocalDate.of(2026, 12, 12); // 周六

        // ---------- 时间格式 ----------
        eqS("解析 19:00", "19:00", Calc.hm(Calc.time("19:00")));
        eqS("解析 7:05", "07:05", Calc.hm(Calc.time("7:05")));
        check("非法时间返回 null", Calc.time("abc") == null);
        check("空日期返回 null", Calc.date("") == null);

        // ---------- 日程命中规则 ----------
        Model.Schedule weekly = new Model.Schedule();
        weekly.title = "健身";
        weekly.repeat = "weekly";
        weekly.weekdays = new ArrayList<Integer>(Arrays.asList(1, 3, 5));
        weekly.start = "19:00";
        weekly.end = "20:00";

        check("每周一三五：周一命中", weekly.occursOn(LocalDate.of(2026, 12, 14)));
        check("每周一三五：周三命中", weekly.occursOn(LocalDate.of(2026, 12, 16)));
        check("每周一三五：周二不命中", !weekly.occursOn(LocalDate.of(2026, 12, 15)));
        check("每周一三五：周六不命中", !weekly.occursOn(today));

        Model.Schedule once = new Model.Schedule();
        once.title = "考试";
        once.repeat = "once";
        once.date = "2026-12-12";
        check("一次性日程：当天命中", once.occursOn(today));
        check("一次性日程：次日不命中", !once.occursOn(today.plusDays(1)));
        check("一次性日程：空日期不命中", !new Model.Schedule().occursOn(today));

        // ---------- 完成状态只影响当天 ----------
        once.setDone(today, true);
        check("今天已勾选", once.doneOn(today));
        check("明天没有勾选", !once.doneOn(today.plusDays(1)));
        once.setDone(today, false);
        check("取消勾选后恢复", !once.doneOn(today));

        Model.Schedule w2 = new Model.Schedule();
        w2.repeat = "weekly";
        w2.weekdays = new ArrayList<Integer>(Arrays.asList(3));
        LocalDate wed = LocalDate.of(2026, 12, 16);
        w2.setDone(wed, true);
        check("周三勾选后，下周三仍未完成", !w2.doneOn(wed.plusDays(7)));

        // ---------- 排序与筛选 ----------
        Model.Schedule s1 = sched("早", "07:30");
        Model.Schedule s2 = sched("中", "12:00");
        Model.Schedule s3 = sched("晚", "21:15");
        ArrayList<Model.Schedule> all = new ArrayList<Model.Schedule>(
                Arrays.asList(s3, s1, s2, weekly, once));
        ArrayList<Model.Schedule> todaysList = Model.todays(all, today);
        eq("今天应有 4 条（3 条周六重复 + 1 条一次性当天）", 4, todaysList.size());
        eqS("第一条是 07:30", "07:30", Calc.hm(todaysList.get(0).startT()));
        eqS("第二条是 09:00（一次性日程默认时间）", "09:00", Calc.hm(todaysList.get(1).startT()));
        eqS("最后一条是 21:15", "21:15", Calc.hm(todaysList.get(todaysList.size() - 1).startT()));

        // ---------- 倒数日 ----------
        Model.Countdown cd = cd("生日", "1998-03-08", true);
        eq("今年的生日已过→算到明年：2027-03-08 距 2026-12-12", 86,
                Calc.days(today, Calc.nextYearly(cd.dateD(), today)));
        check("每年重复的日子当年返回未来", !Calc.nextYearly(cd.dateD(), today).isBefore(today));

        Model.Countdown todayCd = cd("纪念日", "2020-12-12", true);
        eq("今天就是纪念日", 0, Calc.days(today, Calc.nextYearly(todayCd.dateD(), today)));

        Model.Countdown leap = cd("闰日", "2020-02-29", true);
        eqS("平年把 2/29 压到 2/28", "2027-02-28",
                Calc.nextYearly(leap.dateD(), LocalDate.of(2027, 1, 1)).toString());

        Model.Countdown fixed = cd("考试", "2027-01-11", false);
        eq("一次性倒数 30 天", 30, Calc.days(today, fixed.dateD()));
        Model.Countdown past = cd("去年的事", "2026-12-11", false);
        eq("昨天是 -1", -1, Calc.days(today, past.dateD()));

        // ---------- 首页挑哪一条 ----------
        ArrayList<Model.Countdown> cds = new ArrayList<Model.Countdown>(Arrays.asList(
                cd("远", "2027-06-01", false),
                cd("近", "2026-12-20", false),
                cd("最近过去", "2026-12-10", false)));
        eqS("挑剩余天数最少的", "近", Model.nearestCountdown(cds, today).title);

        ArrayList<Model.Countdown> onlyPast = new ArrayList<Model.Countdown>(Arrays.asList(
                cd("旧1", "2026-11-01", false),
                cd("旧2", "2026-12-11", false)));
        eqS("没有未来时挑最近过去的", "旧2", Model.nearestCountdown(onlyPast, today).title);
        check("一条都没有时返回 null", Model.nearestCountdown(new ArrayList<Model.Countdown>(), today) == null);

        // ---------- 每年重复的天数计算 ----------
        Model.Countdown yearlyLater = cd("明年生日", "2000-01-01", true);
        eq("每年 1/1 还剩 20 天", 20, Model.daysFor(yearlyLater, today));

        // ---------- 目标进度 ----------
        Model.Goal g = new Model.Goal();
        g.target = 5000;
        g.current = 1200;
        eq("1200/5000 = 24%", 24, g.percent());
        g.current = 0;
        eq("0/5000 = 0%", 0, g.percent());
        g.current = 6000;
        eq("超额封顶 100%", 100, g.percent());
        g.target = 0;
        eq("目标为 0 不出错", 0, g.percent());

        // ---------- 星期文字 ----------
        eqS("周六显示", "周六", Calc.wd(LocalDate.of(2026, 12, 12)));
        eqS("星期一字符", "一", Calc.wdChar(1));
        eqS("星期日字符", "日", Calc.wdChar(7));

        // ---------- 默认时间 ----------
        Model.Schedule empty = new Model.Schedule();
        empty.start = "";
        empty.end = "";
        eqS("空开始时间回落 09:00", "09:00", Calc.hm(empty.startT()));
        eqS("空结束时间回落开始+1h", "10:00", Calc.hm(empty.endT()));

        // ---------- 汇总 ----------
        System.out.println("通过 " + passed + " 项，失败 " + failures.size() + " 项");
        for (String f : failures) System.out.println("  ✗ " + f);
        if (!failures.isEmpty()) System.exit(1);
        System.out.println("全部通过");
    }

    private static Model.Schedule sched(String title, String start) {
        Model.Schedule s = new Model.Schedule();
        s.title = title;
        s.repeat = "weekly";
        s.weekdays = new ArrayList<Integer>(Arrays.asList(6)); // 2026-12-12 是周六
        s.start = start;
        s.end = Calc.hm(Calc.time(start).plusHours(1));
        return s;
    }

    private static Model.Countdown cd(String title, String date, boolean yearly) {
        Model.Countdown c = new Model.Countdown();
        c.title = title;
        c.date = date;
        c.yearly = yearly;
        return c;
    }
}
