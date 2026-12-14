package com.local.myrili.tests;

import com.local.myrili.Duplicates;
import com.local.myrili.Model;

import java.util.ArrayList;
import java.util.Arrays;

public class DuplicatesTest {

    private static int passed = 0;
    private static final ArrayList<String> failures = new ArrayList<String>();

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else failures.add(name);
    }

    private static Model.Schedule s(String title, String date, String start, String end) {
        Model.Schedule x = new Model.Schedule();
        x.id = "id-" + title + start;
        x.title = title;
        x.repeat = "once";
        x.date = date;
        x.start = start;
        x.end = end;
        return x;
    }

    private static Model.Schedule w(String title, String start, String end, Integer... days) {
        Model.Schedule x = new Model.Schedule();
        x.id = "w-" + title + start;
        x.title = title;
        x.repeat = "weekly";
        x.start = start;
        x.end = end;
        x.weekdays = new ArrayList<Integer>(Arrays.asList(days));
        return x;
    }

    public static void main(String[] args) {
        Model.Schedule a = s("喝咖啡", "2026-12-13", "15:00", "16:00");
        Model.Schedule b = s("喝咖啡", "2026-12-13", "15:00", "16:00");
        Model.Schedule c = s("喝咖啡", "2026-12-13", "16:00", "17:00");
        Model.Schedule d = s("喝咖啡", "2026-12-14", "15:00", "16:00");
        Model.Schedule e = s("喝茶", "2026-12-13", "15:00", "16:00");

        check("内容时间日期都一样 = 重复", Duplicates.same(a, b));
        check("时间不同 = 不算", !Duplicates.same(a, c));
        check("日期不同 = 不算", !Duplicates.same(a, d));
        check("内容不同 = 不算", !Duplicates.same(a, e));

        ArrayList<Model.Schedule> all = new ArrayList<Model.Schedule>(Arrays.asList(a, c, d, e));
        check("能在列表里找到重复", Duplicates.find(all, b, null) == a);
        check("能找到时才返回", Duplicates.find(all, s("全新", "2026-12-20", "10:00", "11:00"), null) == null);
        check("编辑自己时跳过自己",
                Duplicates.find(all, a, a.id) == null || !Duplicates.find(all, a, a.id).id.equals(a.id));

        // 每周重复
        Model.Schedule w1 = w("健身", "19:00", "20:00", 1, 3, 5);
        Model.Schedule w2 = w("健身", "19:00", "20:00", 5, 1, 3);
        Model.Schedule w3 = w("健身", "19:00", "20:00", 1, 3);
        check("星期顺序不同仍算重复", Duplicates.same(w1, w2));
        check("星期不同不算重复", !Duplicates.same(w1, w3));

        // 一次性 vs 每周
        check("重复方式不同不算重复", !Duplicates.same(a, w1));

        // 边界
        check("null 不崩", !Duplicates.same(null, a) && !Duplicates.same(a, null));
        check("空列表找不到", Duplicates.find(new ArrayList<Model.Schedule>(), a, null) == null);

        System.out.println("通过 " + passed + " 项，失败 " + failures.size() + " 项");
        for (String f : failures) System.out.println("  ✗ " + f);
        if (!failures.isEmpty()) System.exit(1);
        System.out.println("全部通过");
    }
}
