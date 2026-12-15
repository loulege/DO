package com.local.myrili;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/** 判断是不是同一条日程：内容、时间、重复规则都一样就算重复。 */
public final class Duplicates {

    private Duplicates() {}

    public static boolean same(Model.Schedule a, Model.Schedule b) {
        if (a == null || b == null) return false;
        if (!safe(a.title).equals(safe(b.title))) return false;
        if (!safe(a.start).equals(safe(b.start))) return false;
        if (!safe(a.end).equals(safe(b.end))) return false;
        if (!safe(a.repeat).equals(safe(b.repeat))) return false;
        if ("weekly".equals(a.repeat)) return sameWeekdays(a.weekdays, b.weekdays);
        return safe(a.date).equals(safe(b.date));
    }

    /** 在已有列表里找重复项；excludeId 用来在编辑自己时跳过自己。 */
    public static Model.Schedule find(Collection<Model.Schedule> all, Model.Schedule cand, String excludeId) {
        if (all == null || cand == null) return null;
        for (Model.Schedule s : all) {
            if (excludeId != null && excludeId.equals(s.id)) continue;
            if (same(s, cand)) return s;
        }
        return null;
    }

    private static boolean sameWeekdays(List<Integer> a, List<Integer> b) {
        ArrayList<Integer> x = new ArrayList<Integer>(a);
        ArrayList<Integer> y = new ArrayList<Integer>(b);
        Collections.sort(x);
        Collections.sort(y);
        return x.equals(y);
    }

    private static String safe(String s) { return s == null ? "" : s; }
}
