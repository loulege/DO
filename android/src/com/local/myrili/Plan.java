package com.local.myrili;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;

/** 提醒排期计算：纯逻辑，不碰 AlarmManager，单测能覆盖。 */
public final class Plan {

    public static class Reminder {
        public String scheduleId;
        public String date;
        public String title;
        public String label;
        public long atMillis;
        public int requestCode;
    }

    private Plan() {}

    public static int requestCode(String scheduleId, LocalDate day) {
        return Math.abs((scheduleId + "@" + day).hashCode()) % 1000000;
    }

    /** 已完成的「只这一次」日程是否该清理：完成后的第二天删除。 */
    public static boolean purgeable(Model.Schedule s, LocalDate today) {
        if ("weekly".equals(s.repeat)) return false;
        LocalDate d = s.dateD();
        if (d == null || !s.doneOn(d)) return false;
        LocalDate doneAt = Calc.date(s.doneDay);
        return doneAt != null ? doneAt.isBefore(today) : d.isBefore(today);
    }

    /** 从现在起 horizon 天内、还没到点、还没打勾、开着提醒的日程。 */
    public static ArrayList<Reminder> upcoming(Collection<Model.Schedule> all, LocalDateTime now, int horizonDays) {
        ArrayList<Reminder> out = new ArrayList<Reminder>();
        for (int d = 0; d < horizonDays; d++) {
            LocalDate day = now.toLocalDate().plusDays(d);
            for (Model.Schedule s : all) {
                if (!s.remind) continue;
                if (!s.occursOn(day)) continue;
                if (s.doneOn(day)) continue;
                LocalDateTime at = LocalDateTime.of(day, s.startT());
                if (!at.isAfter(now)) continue;
                Reminder r = new Reminder();
                r.scheduleId = s.id;
                r.date = day.toString();
                r.title = s.title;
                r.label = Calc.hm(s.startT())
                        + (s.endT().isAfter(s.startT()) ? "–" + Calc.hm(s.endT()) : "");
                r.atMillis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
                r.requestCode = requestCode(s.id, day);
                out.add(r);
            }
        }
        return out;
    }
}
