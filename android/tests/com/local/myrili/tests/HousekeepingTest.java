package com.local.myrili.tests;

import com.local.myrili.Housekeeping;
import com.local.myrili.Model;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** 日程清理与逾期判断。 */
public class HousekeepingTest {

    private static int passed = 0;
    private static final List<String> failures = new ArrayList<String>();

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else failures.add(name);
    }

    private static Model.Schedule once(String id, String date, boolean done) {
        Model.Schedule s = new Model.Schedule();
        s.id = id;
        s.title = id;
        s.repeat = "once";
        s.date = date;
        if (done) s.done.add(date);
        return s;
    }

    public static void main(String[] args) {
        LocalDate today = LocalDate.of(2026, 12, 15);

        // 昨天完成的只这一次日程 → 删除
        ArrayList<Model.Schedule> list = new ArrayList<Model.Schedule>();
        list.add(once("done-yesterday", "2026-12-14", true));
        list.add(once("done-today", "2026-12-15", true));
        list.add(once("past-undone", "2026-12-13", false));
        list.add(once("future", "2026-12-18", false));
        boolean changed = Housekeeping.cleanup(list, today);
        check("清理有改动", changed);
        check("删除了昨天完成的", list.size() == 3);
        check("今天完成的保留", find(list, "done-today") != null);
        check("过期未完成保留", find(list, "past-undone") != null);
        check("未来保留", find(list, "future") != null);

        // 每周重复：只留今天的打勾记录
        Model.Schedule wk = new Model.Schedule();
        wk.id = "wk";
        wk.title = "wk";
        wk.repeat = "weekly";
        wk.weekdays.add(2);
        wk.done.add("2026-12-08");
        wk.done.add("2026-12-15");
        ArrayList<Model.Schedule> wl = new ArrayList<Model.Schedule>();
        wl.add(wk);
        check("每周旧打勾被清", Housekeeping.cleanup(wl, today));
        check("每周仍保留", wl.size() == 1);
        check("每周今天的打勾保留", wk.done.contains("2026-12-15"));
        check("每周旧打勾已清", !wk.done.contains("2026-12-08"));

        // 逾期列表：只有过去且未完成的只这一次
        ArrayList<Model.Schedule> all = new ArrayList<Model.Schedule>();
        all.add(once("a", "2026-12-14", false));
        all.add(once("b", "2026-12-13", false));
        all.add(once("c", "2026-12-13", true));
        all.add(once("d", "2026-12-15", false));
        all.add(once("e", "2026-12-20", false));
        ArrayList<Model.Schedule> od = Housekeeping.overdue(all, today);
        check("逾期只有 2 件", od.size() == 2);
        check("逾期按日期排", od.size() == 2 && "b".equals(od.get(0).id));

        // 顺延：开始时间还没到 → 今天；已过 → 明天
        Model.Schedule m = once("m", "2026-12-01", false);
        m.start = "18:00";
        check("未到点顺延到今天", Housekeeping.snoozeTo(m, today, LocalTime.of(9, 0)).equals(today));
        check("已过点顺延到明天", Housekeeping.snoozeTo(m, today, LocalTime.of(19, 0)).equals(today.plusDays(1)));

        // 空 done 不改动
        ArrayList<Model.Schedule> clean = new ArrayList<Model.Schedule>();
        clean.add(once("x", "2026-12-20", false));
        check("没有可清理的不报改动", !Housekeeping.cleanup(clean, today));

        System.out.println("通过 " + passed + " 项");
        if (!failures.isEmpty()) {
            for (String f : failures) System.out.println("  ✗ " + f);
            System.exit(1);
        }
    }

    private static Model.Schedule find(List<Model.Schedule> list, String id) {
        for (Model.Schedule s : list) if (s.id.equals(id)) return s;
        return null;
    }
}
