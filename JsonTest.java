package com.local.myrili.tests;

import com.local.myrili.JsonIO;
import com.local.myrili.Model;

import java.util.ArrayList;
import java.util.Arrays;

public class JsonTest {

    private static int passed = 0;
    private static final ArrayList<String> failures = new ArrayList<String>();

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else failures.add(name);
    }

    private static void eqS(String name, String expect, String actual) {
        check(name + "（期望 " + expect + "，实际 " + actual + "）",
                expect == null ? actual == null : expect.equals(actual));
    }

    public static void main(String[] args) throws Exception {
        ArrayList<Model.Schedule> schedules = new ArrayList<Model.Schedule>();
        Model.Schedule s = new Model.Schedule();
        s.id = "abc123";
        s.title = "每周健身";
        s.repeat = "weekly";
        s.weekdays = new ArrayList<Integer>(Arrays.asList(1, 3, 5));
        s.start = "19:00";
        s.end = "20:30";
        s.remind = true;
        s.done.add("2026-12-16");
        schedules.add(s);

        Model.Schedule once = new Model.Schedule();
        once.id = "once1";
        once.title = "考试";
        once.repeat = "once";
        once.date = "2027-01-11";
        once.start = "09:00";
        once.end = "11:00";
        once.remind = false;
        schedules.add(once);

        ArrayList<Model.Countdown> cds = new ArrayList<Model.Countdown>();
        Model.Countdown cd = new Model.Countdown();
        cd.lunar = true;
        cd.lunarMonth = 12;
        cd.lunarDay = 8;
        cd.id = "cd1";
        cd.title = "生日";
        cd.date = "1998-03-08";
        cd.yearly = true;
        cds.add(cd);

        ArrayList<Model.Goal> goals = new ArrayList<Model.Goal>();
        Model.Goal g = new Model.Goal();
        g.id = "g1";
        g.title = "存钱";
        g.target = 5000;
        g.current = 1234.5;
        g.unit = "元";
        goals.add(g);

        String json = JsonIO.toJson(schedules, cds, goals);
        check("序列化非空", json.length() > 50);
        check("能被识别为备份", JsonIO.looksLikeBackup(json));
        check("乱文本不是备份", !JsonIO.looksLikeBackup("hello world"));
        check("坏 JSON 不是备份", !JsonIO.looksLikeBackup("{\"a\":"));

        JsonIO.Snapshot back = JsonIO.parse(json);
        check("日程条数还原", back.schedules.size() == 2);
        check("倒数日条数还原", back.countdowns.size() == 1);
        check("目标条数还原", back.goals.size() == 1);

        Model.Schedule b0 = back.schedules.get(0);
        eqS("标题还原", "每周健身", b0.title);
        eqS("重复方式还原", "weekly", b0.repeat);
        check("星期还原", b0.weekdays.size() == 3 && b0.weekdays.contains(3));
        check("完成记录还原", b0.doneOn(java.time.LocalDate.of(2026, 12, 16)));
        eqS("开始时间还原", "19:00", b0.start);
        eqS("结束时间还原", "20:30", b0.end);

        Model.Schedule b1 = back.schedules.get(1);
        eqS("一次性日期还原", "2027-01-11", b1.date);
        check("提醒开关还原", !b1.remind);
        check("空完成记录还原", b1.done.isEmpty());

        Model.Countdown bcd = back.countdowns.get(0);
        eqS("倒数日标题还原", "生日", bcd.title);
        check("每年重复还原", bcd.yearly);
        check("农历标记还原", bcd.lunar);
        check("农历月份还原", bcd.lunarMonth == 12 && bcd.lunarDay == 8);

        Model.Goal bg = back.goals.get(0);
        eqS("目标标题还原", "存钱", bg.title);
        check("小数进度还原", Math.abs(bg.current - 1234.5) < 0.0001);
        check("单位还原", "元".equals(bg.unit));
        check("百分比计算正确", bg.percent() == 25);

        // 灵光一现：带进备份、也能读回
        java.util.ArrayList<Model.Flash> flashes = new java.util.ArrayList<Model.Flash>();
        flashes.add(new Model.Flash("f1", "记得问老师问题", 1700000000000L));
        flashes.add(new Model.Flash("f2", "周末去图书馆", 1700000100000L));
        String withFlash = JsonIO.toJson(schedules, cds, goals, flashes);
        JsonIO.Snapshot backFlash = JsonIO.parse(withFlash);
        check("灵光条数还原", backFlash.flashes.size() == 2);
        eqS("灵光文字还原", "记得问老师问题", backFlash.flashes.get(0).text);
        check("灵光时间还原", backFlash.flashes.get(0).at == 1700000000000L);
        check("含灵光的备份可识别", JsonIO.looksLikeBackup(withFlash));

        // 缺字段的老数据要能读，不许崩
        JsonIO.Snapshot old = JsonIO.parse("{\"schedules\":[{\"title\":\"只有标题\"}]}");
        check("缺 id 也能解析", old.schedules.size() == 1);
        eqS("缺结束时间给默认值", "10:00", old.schedules.get(0).end);
        check("缺时间提醒默认开", old.schedules.get(0).remind);
        check("空备份可解析", JsonIO.parse("{}").goals.isEmpty());

        System.out.println("通过 " + passed + " 项，失败 " + failures.size() + " 项");
        for (String f : failures) System.out.println("  ✗ " + f);
        if (!failures.isEmpty()) System.exit(1);
        System.out.println("全部通过");
    }
}
