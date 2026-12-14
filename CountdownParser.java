package com.local.myrili;

import java.time.LocalDate;
import java.time.LocalTime;

/** 从一句话里拆出「什么时候 + 什么事」，用于倒数日。 */
public final class CountdownParser {

    public static class Draft {
        public String title = "";
        public LocalDate date;
        public boolean yearly;
        public boolean lunar = false;
        public int lunarMonth = 0;
        public int lunarDay = 0;
    }

    private static final String MONTHS = "十一|十二|冬|腊|正|[一二三四五六七八九十]";
    private static final String DAYS_ANY = "初[一二三四五六七八九十]|十[一二三四五六七八九]|二十|廿[一二三四五六七八九]|三十";
    /** 初X、廿X、三十这类写法只出现在农历里。 */
    private static final String DAYS_LUNAR = "初[一二三四五六七八九十]|廿[一二三四五六七八九]|三十";

    /** 明确写了「农历」的，月日按农历算。 */
    private static final java.util.regex.Pattern LUNAR_EXPLICIT = java.util.regex.Pattern.compile(
            "(?:农历|阴历|老历)\\s*(" + MONTHS + ")\\s*月\\s*(" + DAYS_ANY + ")");

    /** 没写「农历」，但用了「初五 / 廿三 / 三十」这种只有农历才用的日。 */
    private static final java.util.regex.Pattern LUNAR_BARE_DAY = java.util.regex.Pattern.compile(
            "(" + MONTHS + ")\\s*月\\s*(" + DAYS_LUNAR + ")");

    /** 月份本身就是农历叫法（冬月 / 腊月 / 正月），日子写 十六 这种也按农历。 */
    private static final java.util.regex.Pattern LUNAR_BARE_MONTH = java.util.regex.Pattern.compile(
            "(冬|腊|正)\\s*月\\s*(" + DAYS_ANY + ")");

    /** 常见农历节日，直接按名字认出来。 */
    private static final String[][] FESTIVALS = {
            {"腊八", "12", "8"}, {"除夕", "12", "30"}, {"小年", "12", "23"},
            {"春节", "1", "1"}, {"元宵", "1", "15"}, {"龙抬头", "2", "2"},
            {"端午", "5", "5"}, {"七夕", "7", "7"}, {"中元", "7", "15"},
            {"中秋", "8", "15"}, {"重阳", "9", "9"}};

    private static int[] festivalOf(String text) {
        for (String[] f : FESTIVALS) {
            if (text.contains(f[0])) return new int[]{Integer.parseInt(f[1]), Integer.parseInt(f[2])};
        }
        return null;
    }

    private static int monthOf(String s) {
        if (s == null) return 0;
        if ("十一".equals(s)) return 11;
        if ("十二".equals(s)) return 12;
        String[] names = {"正", "二", "三", "四", "五", "六", "七", "八", "九", "十", "冬", "腊"};
        for (int i = 0; i < names.length; i++) if (names[i].equals(s)) return i + 1;
        return 0;
    }

    private static int dayOf(String s) {
        if (s == null) return 0;
        for (int d = 1; d <= 30; d++) if (Lunar.dayName(d).equals(s)) return d;
        // 十六 这类在农历/公历里都用的写法
        return 0;
    }

    private CountdownParser() {}

    public static Draft parse(String raw, LocalDate today) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.length() == 0) return null;

        // 先看节日名（中秋、腊八这类本身就是农历）
        int[] fest = festivalOf(s);
        if (fest != null) {
            Draft fd = new Draft();
            fd.lunar = true;
            fd.lunarMonth = fest[0];
            fd.lunarDay = fest[1];
            fd.yearly = true;
            LocalDate nextFest = Lunar.nextOccurrence(fest[0], fest[1], today);
            fd.date = nextFest == null ? today : nextFest;
            String name = "纪念日";
            String rest = s;
            for (String[] f : FESTIVALS) {
                if (s.contains(f[0])) {
                    name = f[0];
                    rest = s.replace(f[0], "");
                    break;
                }
            }
            rest = LUNAR_EXPLICIT.matcher(rest).replaceAll("").trim();
            rest = rest.replace("农历", "").replace("阴历", "").replace("老历", "");
            rest = LUNAR_BARE_DAY.matcher(rest).replaceAll("").trim();
            rest = LUNAR_BARE_MONTH.matcher(rest).replaceAll("").trim();
            rest = rest.replaceAll("^[\\s,，.。、;；:：\\-—~～]+", "")
                    .replaceAll("[\\s,，.。、;；:：\\-—~～]+$", "");
            fd.title = rest.length() == 0 ? name : rest;
            return fd;
        }

        // 农历的三种说法，按严格程度依次尝试
        java.util.regex.Matcher[] tries = {
                LUNAR_EXPLICIT.matcher(s), LUNAR_BARE_DAY.matcher(s), LUNAR_BARE_MONTH.matcher(s)
        };
        boolean[] allowPlainDay = {true, false, true};
        for (int k = 0; k < tries.length; k++) {
            if (!tries[k].find()) continue;
            int m = monthOf(tries[k].group(1));
            int d = dayOf(tries[k].group(2));
            if (m <= 0 || d <= 0) continue;
            Draft ld = new Draft();
            ld.lunar = true;
            ld.lunarMonth = m;
            ld.lunarDay = d;
            ld.yearly = true;
            LocalDate next = Lunar.nextOccurrence(m, d, today);
            ld.date = next == null ? today : next;
            String title = s.replace(tries[k].group(0), "").replace("农历", "")
                    .replace("阴历", "").replace("老历", "").trim();
            title = title.replaceAll("^[\\s,，.。、;；:：\\-—~～]+", "")
                    .replaceAll("[\\s,，.。、;；:：\\-—~～]+$", "");
            if (title.length() == 0) title = "纪念日";
            ld.title = title;
            return ld;
        }

        TextParser.Draft t = TextParser.parse(s, today, LocalTime.NOON);
        if (t == null || !t.hasDate || t.date == null) return null;

        Draft d = new Draft();
        d.date = t.date;
        d.yearly = s.contains("每年") || s.contains("周年") || s.contains("生日") || s.contains("纪念日");
        String title = t.title;
        title = title.replace("每年", "").replace("重复", "").trim();
        if (title.length() == 0) title = "纪念日";
        d.title = title;
        return d;
    }
}
