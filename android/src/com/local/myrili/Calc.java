package com.local.myrili;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

/** 纯日期逻辑，不依赖 Android，方便在电脑上单测。 */
public final class Calc {

    public static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");

    private Calc() {}

    public static LocalDate date(String s) {
        if (s == null || s.length() == 0) return null;
        try { return LocalDate.parse(s); } catch (Exception e) { return null; }
    }

    public static LocalTime time(String s) {
        if (s == null) return null;
        s = s.trim();
        if (s.length() == 0) return null;
        if (s.length() == 4 && s.charAt(1) == ':') s = "0" + s;
        try { return LocalTime.parse(s); } catch (Exception e) { return null; }
    }

    public static String hm(LocalTime t) { return t == null ? "" : t.format(HM); }

    public static String wd(LocalDate d) {
        switch (d.getDayOfWeek().getValue()) {
            case 1: return "周一";
            case 2: return "周二";
            case 3: return "周三";
            case 4: return "周四";
            case 5: return "周五";
            case 6: return "周六";
            default: return "周日";
        }
    }

    public static String wdChar(int v) {
        return "一二三四五六日".substring(v - 1, v);
    }

    /** 2/29 这类日期在平年按当月最后一天处理。 */
    public static LocalDate clampMonth(int year, int month, int day) {
        int len = YearMonth.of(year, month).lengthOfMonth();
        if (day > len) day = len;
        return LocalDate.of(year, month, day);
    }

    /** 每年重复的日子：今天或今天之后最近的一次。 */
    public static LocalDate nextYearly(LocalDate orig, LocalDate today) {
        LocalDate c = clampMonth(today.getYear(), orig.getMonthValue(), orig.getDayOfMonth());
        if (c.isBefore(today)) c = clampMonth(today.getYear() + 1, orig.getMonthValue(), orig.getDayOfMonth());
        return c;
    }

    public static long days(LocalDate from, LocalDate to) {
        return ChronoUnit.DAYS.between(from, to);
    }

    public static String mdCn(LocalDate d) {
        return d.getMonthValue() + "月" + d.getDayOfMonth() + "日";
    }

    public static String ymdCn(LocalDate d) {
        return d.getYear() + "年" + d.getMonthValue() + "月" + d.getDayOfMonth() + "日";
    }
}
