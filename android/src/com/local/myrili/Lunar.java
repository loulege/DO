package com.local.myrili;

import java.time.LocalDate;

/** 农历换算：公历 ⇄ 农历，以及「每年农历同一天」的下一次。 */
public final class Lunar {

    private static final long EPOCH_1901 = LocalDate.of(1901, 1, 1).toEpochDay();
    private static final String[] MONTH_NAMES = {"正", "二", "三", "四", "五", "六", "七", "八", "九", "十", "冬", "腊"};
    private static final int[][] CACHE = new int[LunarData.LENS.length][];

    private Lunar() {}

    private static int[] lengths(int idx) {
        if (CACHE[idx] == null) {
            String[] parts = LunarData.LENS[idx].split(",");
            int[] out = new int[parts.length];
            for (int i = 0; i < parts.length; i++) out[i] = Integer.parseInt(parts[i].trim());
            CACHE[idx] = out;
        }
        return CACHE[idx];
    }

    /** 公历 → 农历，返回 {年, 月, 日, 是否闰月}；超范围返回 null。 */
    public static int[] toLunar(LocalDate d) {
        if (d == null) return null;
        long e = d.toEpochDay() - EPOCH_1901;
        if (e < LunarData.CNY[0]) return null;
        int idx = 0;
        for (int i = 1; i < LunarData.CNY.length; i++) {
            if (LunarData.CNY[i] <= e) idx = i;
            else break;
        }
        long offset = e - LunarData.CNY[idx];
        int[] lens = lengths(idx);
        int leapMonth = LunarData.LEAP[idx];
        int m = 1;
        boolean isLeap = false;
        for (int i = 0; i < lens.length; i++) {
            if (offset < lens[i]) {
                return new int[]{LunarData.BASE_YEAR + idx, m, (int) offset + 1, isLeap ? 1 : 0};
            }
            offset -= lens[i];
            if (!isLeap && leapMonth > 0 && m == leapMonth) {
                isLeap = true;
            } else if (isLeap) {
                isLeap = false;
                m++;
            } else {
                m++;
            }
        }
        return null;
    }

    /** 农历 → 公历；日子超出该月天数时按当月最后一天算。 */
    public static LocalDate toSolar(int lunarYear, int month, int day, boolean leap) {
        if (lunarYear < LunarData.BASE_YEAR || lunarYear > LunarData.LAST_YEAR) return null;
        if (month < 1 || month > 12 || day < 1 || day > 30) return null;
        int idx = lunarYear - LunarData.BASE_YEAR;
        int leapMonth = LunarData.LEAP[idx];
        if (leap && leapMonth != month) return null;

        int[] lens = lengths(idx);
        long acc = LunarData.CNY[idx];
        int m = 1;
        boolean isLeap = false;
        for (int i = 0; i < lens.length; i++) {
            if (m == month && isLeap == leap) {
                int dd = Math.min(day, lens[i]);
                return LocalDate.ofEpochDay(EPOCH_1901 + acc + dd - 1);
            }
            acc += lens[i];
            if (!isLeap && leapMonth > 0 && m == leapMonth) {
                isLeap = true;
            } else if (isLeap) {
                isLeap = false;
                m++;
            } else {
                m++;
            }
        }
        return null;
    }

    /** 下一次「农历某月某日」（今天往后，含今天）。 */
    public static LocalDate nextOccurrence(int month, int day, LocalDate today) {
        int[] cur = toLunar(today);
        int startYear = cur == null ? today.getYear() : cur[0];
        for (int y = startYear; y <= startYear + 3; y++) {
            LocalDate d = toSolar(y, month, day, false);
            if (d == null) continue;
            if (!d.isBefore(today)) return d;
        }
        return null;
    }

    public static String monthName(int m) {
        return m >= 1 && m <= 12 ? MONTH_NAMES[m - 1] + "月" : "?月";
    }

    public static String dayName(int d) {
        if (d < 1 || d > 30) return "?";
        if (d == 10) return "初十";
        if (d == 20) return "二十";
        if (d == 30) return "三十";
        String[] tens = {"初", "十", "廿"};
        String[] units = {"一", "二", "三", "四", "五", "六", "七", "八", "九", "十"};
        return tens[(d - 1) / 10] + units[(d - 1) % 10];
    }

    /** 例如「农历冬月初五」。 */
    public static String format(LocalDate solar) {
        int[] l = toLunar(solar);
        if (l == null) return "";
        return "农历" + (l[3] == 1 ? "闰" : "") + monthName(l[1]) + dayName(l[2]);
    }

    public static String formatMonthDay(int month, int day) {
        return monthName(month) + dayName(day);
    }
}
