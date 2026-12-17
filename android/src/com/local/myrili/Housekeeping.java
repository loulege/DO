package com.local.myrili;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

/** 日程的日常清理：已完成的过期就删；已逾期未完成的单独挑出来提醒。 */
public final class Housekeeping {

    private Housekeeping() {}

    /**
     * 只这一次的日程：
     *   - 已完成且当天已过 → 从列表删除
     *   - 其它历史打勾记录也清掉
     * 每周重复的日程：只清掉今天以前的打勾记录
     *
     * @return 是否有改动（有改动才需要落盘）
     */
    public static boolean cleanup(List<Model.Schedule> list, LocalDate today) {
        boolean changed = false;
        for (int i = list.size() - 1; i >= 0; i--) {
            Model.Schedule s = list.get(i);
            if (purgeable(s, today)) {
                list.remove(i);
                changed = true;
                continue;
            }
            if (pruneDone(s, today)) changed = true;
        }
        return changed;
    }

    /** 已完成的「只这一次」日程是否该清理：完成后的第二天删除。 */
    public static boolean purgeable(Model.Schedule s, LocalDate today) {
        if ("weekly".equals(s.repeat)) return false;
        LocalDate d = s.dateD();
        if (d == null || !s.doneOn(d)) return false;
        LocalDate doneAt = Calc.date(s.doneDay);
        return doneAt != null ? doneAt.isBefore(today) : d.isBefore(today);
    }

    private static boolean pruneDone(Model.Schedule s, LocalDate keepFrom) {
        boolean changed = false;
        Iterator<String> it = s.done.iterator();
        while (it.hasNext()) {
            LocalDate d = Calc.date(it.next());
            if (d == null || d.isBefore(keepFrom)) {
                it.remove();
                changed = true;
            }
        }
        return changed;
    }

    /** 已逾期、还没完成的「只这一次」日程，按日期从旧到新。 */
    public static ArrayList<Model.Schedule> overdue(List<Model.Schedule> list, LocalDate today) {
        ArrayList<Model.Schedule> out = new ArrayList<Model.Schedule>();
        for (Model.Schedule s : list) {
            if ("weekly".equals(s.repeat)) continue;
            LocalDate d = s.dateD();
            if (d == null) continue;
            if (d.isBefore(today) && !s.doneOn(d)) out.add(s);
        }
        Collections.sort(out, new Comparator<Model.Schedule>() {
            public int compare(Model.Schedule a, Model.Schedule b) {
                return a.dateD().compareTo(b.dateD());
            }
        });
        return out;
    }

    /** 逾期后的「顺延」：今天还没到开始时间就放今天，否则放明天。 */
    public static LocalDate snoozeTo(Model.Schedule s, LocalDate today, LocalTime now) {
        if (s.startT().isAfter(now)) return today;
        return today.plusDays(1);
    }
}
