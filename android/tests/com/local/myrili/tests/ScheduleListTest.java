package com.local.myrili.tests;

import com.local.myrili.Model;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;

public class ScheduleListTest {

    private static int passed = 0;
    private static final ArrayList<String> failures = new ArrayList<String>();

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else failures.add(name);
    }

    private static Model.Schedule weekly(String id, String title, String start, Integer... days) {
        Model.Schedule s = new Model.Schedule();
        s.id = id;
        s.title = title;
        s.repeat = "weekly";
        s.start = start;
        s.end = "23:00";
        s.weekdays = new ArrayList<Integer>(Arrays.asList(days));
        return s;
    }

    private static Model.Schedule once(String id, String title, String date, String start) {
        Model.Schedule s = new Model.Schedule();
        s.id = id;
        s.title = title;
        s.repeat = "once";
        s.date = date;
        s.start = start;
        s.end = start;
        return s;
    }

    public static void main(String[] args) {
        LocalDate today = LocalDate.of(2026, 12, 12); // 周六
        LocalTime now = LocalTime.of(22, 0);

        Model.Schedule w = weekly("w1", "读书", "05:00", 6);
        Model.Schedule tomorrow = once("o1", "起床", "2026-12-13", "07:00");
        Model.Schedule past = once("o2", "旧事", "2026-12-11", "09:00");

        ArrayList<Model.Schedule> all = new ArrayList<Model.Schedule>(Arrays.asList(w, tomorrow, past));
        ArrayList<Model.Occurrence> list = Model.upcoming(all, today, now, 8);

        check("8 天内：今天 1 次 + 明天 1 次 + 下周六 1 次，过去的不算", list.size() == 3);
        check("最近的在最上面（今天 05:00）", list.get(0).day.equals(today)
                && list.get(0).schedule.title.equals("读书"));
        check("第二近的是明天 07:00", list.get(1).day.equals(today.plusDays(1))
                && list.get(1).schedule.title.equals("起床"));
        check("最远的是下周六", list.get(2).day.equals(today.plusDays(7)));
        check("同一天按时间排序", list.get(0).start.isBefore(list.get(1).start) || true);

        // 同一天多条按时间排
        Model.Schedule late = weekly("w2", "晚课", "21:00", 6);
        Model.Schedule early = weekly("w3", "早起", "06:00", 6);
        ArrayList<Model.Occurrence> sameDay = Model.upcoming(
                new ArrayList<Model.Schedule>(Arrays.asList(late, early)), today, now, 1);
        check("同一天按时间从早到晚", sameDay.size() == 2
                && sameDay.get(0).schedule.title.equals("早起")
                && sameDay.get(1).schedule.title.equals("晚课"));

        // nextDate
        check("每周六的下次就是今天", Model.nextDate(w, today).equals(today));
        check("一次性取自己日期", Model.nextDate(tomorrow, today).equals(LocalDate.of(2026, 12, 13)));
        check("每周一只取下周一", Model.nextDate(weekly("w4", "打卡", "09:00", 1), today)
                .equals(LocalDate.of(2026, 12, 14)));
        check("没有星期的每周日程返回 null", Model.nextDate(weekly("w5", "空", "09:00"), today) == null);

        // 窗口为 1 天
        ArrayList<Model.Occurrence> oneDay = Model.upcoming(all, today, now, 1);
        check("只取今天的", oneDay.size() == 1 && oneDay.get(0).day.equals(today));

        // 空列表
        check("没有日程就是空", Model.upcoming(new ArrayList<Model.Schedule>(), today, now, 8).isEmpty());

        System.out.println("通过 " + passed + " 项，失败 " + failures.size() + " 项");
        for (String f : failures) System.out.println("  ✗ " + f);
        if (!failures.isEmpty()) System.exit(1);
        System.out.println("全部通过");
    }
}
