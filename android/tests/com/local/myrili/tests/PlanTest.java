package com.local.myrili.tests;

import com.local.myrili.Model;
import com.local.myrili.Plan;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;

public class PlanTest {

    private static int passed = 0;
    private static final ArrayList<String> failures = new ArrayList<String>();

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else failures.add(name);
    }

    private static Model.Schedule weeklySat(String id) {
        Model.Schedule s = new Model.Schedule();
        s.id = id;
        s.title = "健身";
        s.repeat = "weekly";
        s.weekdays = new ArrayList<Integer>(Arrays.asList(6));
        s.start = "19:00";
        s.end = "20:00";
        s.remind = true;
        return s;
    }

    public static void main(String[] args) {
        LocalDateTime now = LocalDateTime.of(2026, 12, 12, 10, 0); // 周六上午

        ArrayList<Model.Schedule> list = new ArrayList<Model.Schedule>(Arrays.asList(weeklySat("s1")));
        ArrayList<Plan.Reminder> plan = Plan.upcoming(list, now, 8);
        check("8 天内两个周六都排上", plan.size() == 2);
        check("第一次是今天", plan.size() > 0 && plan.get(0).date.equals("2026-12-12"));
        check("次数是下周六", plan.size() > 1 && plan.get(1).date.equals("2026-12-19"));
        check("标题带过去", plan.size() > 0 && "健身".equals(plan.get(0).title));
        check("时间标签正确", plan.size() > 0 && plan.get(0).label.equals("19:00\u201320:00"));

        // 已经过了今天的时间点 → 今天不再排
        ArrayList<Plan.Reminder> afterStart = Plan.upcoming(list, LocalDateTime.of(2026, 12, 12, 20, 0), 8);
        check("过点后今天不排", afterStart.size() == 1 && afterStart.get(0).date.equals("2026-12-19"));

        // 打勾后当天不排，下周照排
        Model.Schedule done = weeklySat("s2");
        done.done.add("2026-12-12");
        ArrayList<Plan.Reminder> donePlan = Plan.upcoming(
                new ArrayList<Model.Schedule>(Arrays.asList(done)), now, 8);
        check("已打勾的当天不提醒", donePlan.size() == 1 && donePlan.get(0).date.equals("2026-12-19"));

        // 关掉提醒
        Model.Schedule silent = weeklySat("s3");
        silent.remind = false;
        check("关掉提醒就不排", Plan.upcoming(
                new ArrayList<Model.Schedule>(Arrays.asList(silent)), now, 8).isEmpty());

        // 一次性日程
        Model.Schedule once = new Model.Schedule();
        once.id = "once1";
        once.title = "考试";
        once.repeat = "once";
        once.date = "2026-12-13";
        once.start = "09:00";
        once.end = "11:00";
        ArrayList<Plan.Reminder> oncePlan = Plan.upcoming(
                new ArrayList<Model.Schedule>(Arrays.asList(once)), now, 8);
        check("一次性日程只排一次", oncePlan.size() == 1);
        check("一次性日程日期正确", oncePlan.size() == 1 && oncePlan.get(0).date.equals("2026-12-13"));

        // 超出天数窗口的不排
        Model.Schedule far = new Model.Schedule();
        far.id = "far";
        far.repeat = "once";
        far.date = "2026-12-25";
        far.start = "09:00";
        far.end = "10:00";
        check("窗口外的日程不排", Plan.upcoming(
                new ArrayList<Model.Schedule>(Arrays.asList(far)), now, 8).isEmpty());

        // 请求码：稳定且不同日期不同
        int rc1 = Plan.requestCode("s1", LocalDate.of(2026, 12, 12));
        int rc2 = Plan.requestCode("s1", LocalDate.of(2026, 12, 12));
        int rc3 = Plan.requestCode("s1", LocalDate.of(2026, 12, 19));
        check("请求码稳定", rc1 == rc2);
        check("不同日期请求码不同", rc1 != rc3);
        check("请求码非负", rc1 >= 0 && rc3 >= 0);

        // 空数据
        check("没有日程就没有提醒", Plan.upcoming(new ArrayList<Model.Schedule>(), now, 8).isEmpty());

        // 已完成的一次性日程：完成后的第二天清理
        LocalDate dToday = LocalDate.of(2026, 12, 15);
        Model.Schedule doneYest = new Model.Schedule();
        doneYest.repeat = "once";
        doneYest.date = "2026-12-14";
        doneYest.done.add("2026-12-14");
        doneYest.doneDay = "2026-12-14";
        check("昨天完成的第二天清掉", Plan.purgeable(doneYest, dToday));
        Model.Schedule doneToday = new Model.Schedule();
        doneToday.repeat = "once";
        doneToday.date = "2026-12-15";
        doneToday.done.add("2026-12-15");
        doneToday.doneDay = "2026-12-15";
        check("今天完成的今天保留", !Plan.purgeable(doneToday, dToday));
        Model.Schedule undone = new Model.Schedule();
        undone.repeat = "once";
        undone.date = "2026-12-14";
        check("没完成的逾期不清", !Plan.purgeable(undone, dToday));
        Model.Schedule weeklyDone = weeklySat("w1");
        weeklyDone.done.add("2026-12-12");
        weeklyDone.doneDay = "2026-12-12";
        check("每周重复的永远不清", !Plan.purgeable(weeklyDone, dToday));
        Model.Schedule legacy = new Model.Schedule();
        legacy.repeat = "once";
        legacy.date = "2026-12-14";
        legacy.done.add("2026-12-14");
        check("旧数据没记完成日也按日期清理", Plan.purgeable(legacy, dToday));
        Model.Schedule overdueDoneLater = new Model.Schedule();
        overdueDoneLater.repeat = "once";
        overdueDoneLater.date = "2026-12-10";
        overdueDoneLater.done.add("2026-12-10");
        overdueDoneLater.doneDay = "2026-12-15";
        check("逾期但今天才完成，今天保留", !Plan.purgeable(overdueDoneLater, dToday));

        System.out.println("通过 " + passed + " 项，失败 " + failures.size() + " 项");
        for (String f : failures) System.out.println("  ✗ " + f);
        if (!failures.isEmpty()) System.exit(1);
        System.out.println("全部通过");
    }
}
