package com.local.myrili;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;

/** 纯数据模型与业务规则，不依赖 Android，可以直接在电脑上跑单测。 */
public final class Model {

    public static class Schedule {
        public String id = "";
        public String title = "";
        public String repeat = "once";   // once | weekly
        public String date = "";          // once 用：yyyy-MM-dd
        public String start = "09:00";
        public String end = "10:00";
        public boolean remind = true;
        public ArrayList<Integer> weekdays = new ArrayList<Integer>();
        public HashSet<String> done = new HashSet<String>();
        /** 最近一次打勾的日期（yyyy-MM-dd），用来判断「完成后第二天删除」。 */
        public String doneDay = "";

        public LocalTime startT() {
            LocalTime t = Calc.time(start);
            return t == null ? LocalTime.of(9, 0) : t;
        }

        public LocalTime endT() {
            LocalTime t = Calc.time(end);
            return t == null ? startT().plusHours(1) : t;
        }

        public LocalDate dateD() { return Calc.date(date); }

        public boolean occursOn(LocalDate d) {
            if ("weekly".equals(repeat)) return weekdays.contains(d.getDayOfWeek().getValue());
            LocalDate dd = dateD();
            return dd != null && dd.equals(d);
        }

        public boolean doneOn(LocalDate d) { return done.contains(d.toString()); }

        public void setDone(LocalDate d, boolean v) {
            if (v) {
                done.add(d.toString());
                doneDay = LocalDate.now().toString();
            } else {
                done.remove(d.toString());
                doneDay = "";
            }
        }
    }

    public static class Countdown {
        public String id = "";
        public String title = "";
        public String date = "";
        public boolean yearly = false;
        /** 是否按农历（生日、忌日这类多用农历）。 */
        public boolean lunar = false;
        public int lunarMonth = 1;
        public int lunarDay = 1;

        public LocalDate dateD() { return Calc.date(date); }
    }

    public static class Goal {
        public String id = "";
        public String title = "";
        public double target = 100;
        public double current = 0;
        public String unit = "";

        public int percent() {
            if (target <= 0) return 0;
            int p = (int) Math.round(current / target * 100);
            return Math.max(0, Math.min(100, p));
        }
    }

    private Model() {}

    /** 某一天要做的日程，按开始时间排序。 */
    public static ArrayList<Schedule> todays(Collection<Schedule> all, LocalDate day) {
        ArrayList<Schedule> out = new ArrayList<Schedule>();
        for (Schedule s : all) if (s.occursOn(day)) out.add(s);
        Collections.sort(out, new Comparator<Schedule>() {
            public int compare(Schedule a, Schedule b) { return a.startT().compareTo(b.startT()); }
        });
        return out;
    }

    /** 这个倒数日相对 today 的实际日期：每年重复的自动翻到最近一次。 */
    public static LocalDate effectiveDate(Countdown c, LocalDate today) {
        if (c == null) return null;
        if (c.lunar) return Lunar.nextOccurrence(c.lunarMonth, c.lunarDay, today);
        LocalDate d = c.dateD();
        if (d == null) return null;
        return c.yearly ? Calc.nextYearly(d, today) : d;
    }

    /** 剩余天数：正数是还没到，负数是已经过去，0 是今天。 */
    public static long daysFor(Countdown c, LocalDate today) {
        LocalDate eff = effectiveDate(c, today);
        if (eff == null) return Long.MAX_VALUE;
        return Calc.days(today, eff);
    }

    /** 首页显示的那一个：优先剩余天数最少的未来日子，没有就取最近过去的。 */
    public static Countdown nearestCountdown(Collection<Countdown> all, LocalDate today) {
        Countdown best = null;
        long bestDays = Long.MAX_VALUE;
        for (Countdown c : all) {
            long n = daysFor(c, today);
            if (n >= 0 && n < bestDays) { bestDays = n; best = c; }
        }
        if (best != null) return best;
        long bestPast = Long.MAX_VALUE;
        for (Countdown c : all) {
            long n = daysFor(c, today);
            if (n != Long.MAX_VALUE && n < 0 && -n < bestPast) { bestPast = -n; best = c; }
        }
        return best;
    }

    public static boolean isUpcoming(long days) { return days >= 0 && days != Long.MAX_VALUE; }

    /** 某条日程在界面上的一次「发生」。 */
    public static class Occurrence {
        public Schedule schedule;
        public LocalDate day;
        public LocalTime start;
        public LocalTime end;
    }

    /** 下一次发生的日期：每周重复取最近的一次，一次性取它自己的日期。 */
    public static LocalDate nextDate(Schedule s, LocalDate today) {
        if (s == null) return null;
        if ("weekly".equals(s.repeat)) {
            if (s.weekdays.isEmpty()) return null;
            for (int i = 0; i < 7; i++) {
                LocalDate d = today.plusDays(i);
                if (s.weekdays.contains(d.getDayOfWeek().getValue())) return d;
            }
            return null;
        }
        return s.dateD();
    }

    /** 从今天起 days 天内要做的所有日程，按日期、时间从近到远排。 */
    public static ArrayList<Occurrence> upcoming(Collection<Schedule> all, LocalDate today,
                                                LocalTime now, int days) {
        ArrayList<Occurrence> out = new ArrayList<Occurrence>();
        for (int i = 0; i < days; i++) {
            LocalDate d = today.plusDays(i);
            for (Schedule s : all) {
                if (!s.occursOn(d)) continue;
                Occurrence o = new Occurrence();
                o.schedule = s;
                o.day = d;
                o.start = s.startT();
                o.end = s.endT();
                out.add(o);
            }
        }
        Collections.sort(out, new Comparator<Occurrence>() {
            public int compare(Occurrence a, Occurrence b) {
                int c = a.day.compareTo(b.day);
                if (c != 0) return c;
                c = a.start.compareTo(b.start);
                if (c != 0) return c;
                return a.schedule.title.compareTo(b.schedule.title);
            }
        });
        return out;
    }

    /** 灵光一现：随手记下的一句话。 */
    public static class Flash {
        public String id = "";
        public String text = "";
        public long at = 0L;

        public Flash() {}

        public Flash(String id, String text, long at) {
            this.id = id;
            this.text = text;
            this.at = at;
        }
    }
}
