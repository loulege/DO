package com.local.myrili;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 把一句话解析成日程草稿：纯逻辑，不依赖 Android。 */
public final class TextParser {

    public static class Draft {
        public String title = "";
        public LocalDate date;
        public LocalTime start;
        public LocalTime end;
        public boolean weekly;
        public final ArrayList<Integer> weekdays = new ArrayList<Integer>();
        public boolean hasDate;
        public boolean hasTime;
        /** 原文里是否真的写了时间（hasTime 在补默认值后也会是 true，不能用它判断）。 */
        public boolean timeFromText;
        /** 「今晚」「明早」这类词隐含的时间段，留给「7点」这类不带修饰的时间用 */
        public String impliedPeriod;
    }

    /** 数字：阿拉伯或中文，最多三位（如「二十三」）。 */
    private static final String NUM = "[0-9一二三四五六七八九十两]{1,3}";

    private TextParser() {}

    /** 把「7」「七」「二十三」「两」这类数字转成整数，认不出来返回 -1。 */
    public static int num(String s) {
        if (s == null || s.length() == 0) return -1;
        boolean allDigits = true;
        for (int i = 0; i < s.length(); i++) {
            if (!Character.isDigit(s.charAt(i))) { allDigits = false; break; }
        }
        if (allDigits) return Integer.parseInt(s);

        int total = 0;
        int cur = 0;
        boolean hasTen = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '十') {
                if (cur == 0) cur = 1;
                total += cur * 10;
                cur = 0;
                hasTen = true;
            } else if (c == '两') {
                cur = 2;
            } else {
                int d = digit(c);
                if (d < 0) return -1;
                cur = d;
            }
        }
        return hasTen ? total + cur : cur;
    }

    private static int digit(char c) {
        switch (c) {
            case '零': case '〇': return 0;
            case '一': return 1;
            case '二': return 2;
            case '三': return 3;
            case '四': return 4;
            case '五': return 5;
            case '六': return 6;
            case '七': return 7;
            case '八': return 8;
            case '九': return 9;
            default: return -1;
        }
    }

    public static Draft parse(String raw, LocalDate today, LocalTime now) {
        if (raw == null) return null;
        String s = raw.replace('：', ':').replace('　', ' ').trim();
        if (s.length() == 0) return null;

        boolean[] used = new boolean[s.length()];
        Draft d = new Draft();

        parseWeekly(s, used, d, today);
        if (!d.hasDate) parseWeekday(s, used, d, today);
        if (!d.hasDate) parseBareNextWeek(s, used, d, today);
        if (!d.hasDate) parseRelativeDay(s, used, d, today);
        if (!d.hasDate) parseExplicitDate(s, used, d, today);
        int[] span = new int[2];
        LocalTime startT = findTime(s, used, 0, span, d.impliedPeriod);
        if (startT != null) {
            d.start = startT;
            d.hasTime = true;
            mark(used, span[0], span[1]);
            parseRangeEnd(s, used, span[1], d);
        }
        int extraMin = parseDuration(s, used);

        if (!d.hasDate && !d.hasTime) {
            // 只有「上午 / 下午 / 晚上 / 中午 / 傍晚 / 深夜」这种时段词：算今天该时段的默认时间。
            // 要求去掉时段词后还剩至少两个字，避免「早上好」这类误判。
            boolean[] snapshot = used.clone();
            int before = countUsed(used);
            LocalTime periodTime = defaultStartByWord(s, used);
            int after = countUsed(used);
            String rest = cleanTitle(s, used);
            boolean chatty = rest.matches(".*[吗呢嘛?？].*") || rest.contains("什么")
                    || rest.contains("怎么") || rest.contains("哪") || rest.contains("啥")
                    || rest.contains("咋") || rest.contains("是不是");
            if (after > before && s.length() - after >= 2 && !chatty) {
                d.date = today;
                d.start = periodTime;
                d.hasTime = true;
                d.impliedPeriod = null;
            } else {
                System.arraycopy(snapshot, 0, used, 0, used.length);
                d.title = cleanTitle(s, used);
                return d;
            }
        }

        boolean dateGiven = d.hasDate;
        boolean timeGiven = d.hasTime;
        d.timeFromText = timeGiven;

        if (!dateGiven) d.date = today;
        if (!timeGiven) {
            if ("晚上".equals(d.impliedPeriod)) d.start = LocalTime.of(19, 0);
            else if ("上午".equals(d.impliedPeriod)) d.start = LocalTime.of(8, 0);
            else d.start = defaultStartByWord(s, used);
        } else if (!dateGiven && !d.start.isAfter(now)) {
            // 只说了几点、这个点今天已经过了 → 顺延到明天
            d.date = today.plusDays(1);
        }
        if (d.date == null) d.date = today;
        d.end = d.start.plusMinutes(extraMin > 0 ? extraMin : 60);
        d.hasDate = true;
        d.hasTime = true;
        d.title = cleanTitle(s, used);
        return d;
    }

    // ---------------- 各类时间表达 ----------------

    private static void parseWeekly(String s, boolean[] used, Draft d, LocalDate today) {
        Matcher m = Pattern.compile("每(?:个|一)?(?:周|星期|礼拜)\\s*([一二三四五六日天1-7])?").matcher(s);
        int from = 0;
        while (m.find(from)) {
            if (!free(used, m.start(), m.end())) { from = m.start() + 1; continue; }
            mark(used, m.start(), m.end());
            d.weekly = true;
            d.hasDate = true;
            int wd = weekdayOf(m.group(1));
            d.weekdays.clear();
            d.weekdays.add(wd > 0 ? wd : today.getDayOfWeek().getValue());
            return;
        }
    }

    private static void parseWeekday(String s, boolean[] used, Draft d, LocalDate today) {
        Matcher m = Pattern.compile("(下下|下|这|本)?\\s*(?:周|星期|礼拜)\\s*([一二三四五六日天1-7])").matcher(s);
        int from = 0;
        while (m.find(from)) {
            if (!free(used, m.start(), m.end())) { from = m.start() + 1; continue; }
            int wd = weekdayOf(m.group(2));
            if (wd <= 0) continue;
            mark(used, m.start(), m.end());
            String pre = m.group(1);
            LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            if ("下".equals(pre)) d.date = monday.plusDays(7 + wd - 1);
            else if ("下下".equals(pre)) d.date = monday.plusDays(14 + wd - 1);
            else { // 这周 / 本周 / 不写：取最近的一个
                int delta = (wd - today.getDayOfWeek().getValue() + 7) % 7;
                d.date = today.plusDays(delta);
            }
            d.hasDate = true;
            return;
        }
    }

    /** 「下周开会」这种没写星期几的：按下一个周一算。 */
    private static void parseBareNextWeek(String s, boolean[] used, Draft d, LocalDate today) {
        Matcher m = Pattern.compile("(下下|下)\\s*(?:周|星期|礼拜)(?![一二三四五六日天1-7])").matcher(s);
        int from = 0;
        while (m.find(from)) {
            if (!free(used, m.start(), m.end())) { from = m.start() + 1; continue; }
            String pre = m.group(1);
            LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            d.date = monday.plusDays("下下".equals(pre) ? 14 : 7);
            mark(used, m.start(), m.end());
            d.hasDate = true;
            return;
        }
    }

    private static void parseRelativeDay(String s, boolean[] used, Draft d, LocalDate today) {
        String[][] table = {
                {"大后天", "3", null}, {"大后日", "3", null}, {"大后儿", "3", null},
                {"后天", "2", null}, {"后日", "2", null}, {"后儿", "2", null}, {"后天儿", "2", null},
                {"明天", "1", null}, {"明日", "1", null}, {"明儿", "1", null},
                {"明儿个", "1", null}, {"明天儿", "1", null},
                {"明早", "1", "上午"}, {"明早儿", "1", "上午"}, {"明儿早", "1", "上午"},
                {"明晨", "1", "上午"}, {"明早儿个", "1", "上午"},
                {"明晚", "1", "晚上"}, {"明晚儿", "1", "晚上"}, {"明儿晚", "1", "晚上"},
                {"明夜", "1", "晚上"},
                {"今晚", "0", "晚上"}, {"今晚儿", "0", "晚上"}, {"今夜", "0", "晚上"},
                {"今早", "0", "上午"}, {"今早儿", "0", "上午"}, {"今儿早", "0", "上午"},
                {"今晨", "0", "上午"},
                {"今天", "0", null}, {"今日", "0", null}, {"今儿", "0", null},
                {"今儿个", "0", null}};
        // 长词优先，避免「今晚儿」被「今晚」先匹配掉半个词
        java.util.Arrays.sort(table, new java.util.Comparator<String[]>() {
            public int compare(String[] a, String[] b) {
                return b[0].length() - a[0].length();
            }
        });
        for (String[] row : table) {
            Matcher m = Pattern.compile(row[0]).matcher(s);
            int from = 0;
            while (m.find(from)) {
                if (!free(used, m.start(), m.end())) { from = m.start() + 1; continue; }
                mark(used, m.start(), m.end());
                d.date = today.plusDays(Integer.parseInt(row[1]));
                d.hasDate = true;
                d.impliedPeriod = row[2];
                return;
            }
        }
    }

    private static void parseExplicitDate(String s, boolean[] used, Draft d, LocalDate today) {
        Matcher m = Pattern.compile("(?:(\\d{4})\\s*年)?\\s*(" + NUM + ")\\s*月\\s*(" + NUM + ")\\s*[日号]?").matcher(s);
        int from = 0;
        while (m.find(from)) {
            if (!free(used, m.start(), m.end())) { from = m.start() + 1; continue; }
            int month = num(m.group(2));
            int day = num(m.group(3));
            if (month < 1 || month > 12 || day < 1 || day > 31) continue;
            int year = m.group(1) != null ? Integer.parseInt(m.group(1)) : today.getYear();
            LocalDate date = safeDate(year, month, day);
            if (date == null) continue;
            if (m.group(1) == null && date.isBefore(today)) {
                LocalDate next = safeDate(year + 1, month, day);
                if (next != null) date = next;
            }
            mark(used, m.start(), m.end());
            d.date = date;
            d.hasDate = true;
            return;
        }
        Matcher m2 = Pattern.compile("(?<!\\d)(\\d{1,2})\\s*[-/]\\s*(\\d{1,2})(?!\\d)").matcher(s);
        from = 0;
        while (m2.find(from)) {
            if (!free(used, m2.start(), m2.end())) { from = m2.start() + 1; continue; }
            int month = Integer.parseInt(m2.group(1));
            int day = Integer.parseInt(m2.group(2));
            if (month < 1 || month > 12 || day < 1 || day > 31) continue;
            LocalDate date = safeDate(today.getYear(), month, day);
            if (date == null) continue;
            if (date.isBefore(today)) {
                LocalDate next = safeDate(today.getYear() + 1, month, day);
                if (next != null) date = next;
            }
            mark(used, m2.start(), m2.end());
            d.date = date;
            d.hasDate = true;
            return;
        }
    }

    /** 从 from 之后找第一个可用时间点，成功返回时间并写入 span[0..1]。 */
    private static LocalTime findTime(String s, boolean[] used, int from, int[] span, String implied) {
        Matcher m = Pattern.compile("(上午|早上|早晨|凌晨|中午|下午|午后|傍晚|晚上|夜里|夜|晚)?\\s*(" + NUM + ")\\s*[:]\\s*(\\d{1,2})").matcher(s);
        int f = from;
        while (m.find(f)) {
            if (!free(used, m.start(), m.end())) { f = m.start() + 1; continue; }
            int h = num(m.group(2));
            int mi = Integer.parseInt(m.group(3));
            if (h < 0 || h > 23 || mi > 59) { f = m.start() + 1; continue; }
            span[0] = m.start();
            span[1] = m.end();
            return applyPeriod(m.group(1) != null ? m.group(1) : implied, h, mi);
        }
        Matcher m2 = Pattern.compile("(上午|早上|早晨|凌晨|中午|下午|午后|傍晚|晚上|夜里|夜|晚)?\\s*(" + NUM + ")\\s*点(?:\\s*(半)|(一刻)|(三刻)|\\s*(" + NUM + ")\\s*分?)?").matcher(s);
        f = from;
        while (m2.find(f)) {
            if (!free(used, m2.start(), m2.end())) { f = m2.start() + 1; continue; }
            int h = num(m2.group(2));
            int mi = 0;
            if (m2.group(3) != null) mi = 30;
            else if (m2.group(4) != null) mi = 15;
            else if (m2.group(5) != null) mi = 45;
            else if (m2.group(6) != null) mi = num(m2.group(6));
            if (h < 0 || h > 23 || mi < 0 || mi > 59) { f = m2.start() + 1; continue; }
            span[0] = m2.start();
            span[1] = m2.end();
            return applyPeriod(m2.group(1) != null ? m2.group(1) : implied, h, mi);
        }
        return null;
    }

    /** 「十点到十一点」：把「到/至/~」后面的时间当结束时间。 */
    private static void parseRangeEnd(String s, boolean[] used, int afterIdx, Draft d) {
        int[] span = new int[2];
        LocalTime endT = findTime(s, used, afterIdx, span, d.impliedPeriod);
        if (endT == null) return;
        String between = s.substring(afterIdx, span[0]).trim();
        if (between.length() == 0) return;
        if (!between.matches("[到至~～—\\-]+")) return;
        mark(used, afterIdx, span[1]);
        if (endT.isAfter(d.start)) d.end = endT;
    }

    private static int parseDuration(String s, boolean[] used) {
        Matcher xHalf = Pattern.compile("(" + NUM + ")\\s*(?:个)?\\s*半\\s*(?:小时|钟头)").matcher(s);
        int from = 0;
        while (xHalf.find(from)) {
            if (!free(used, xHalf.start(), xHalf.end())) { from = xHalf.start() + 1; continue; }
            int n = num(xHalf.group(1));
            if (n < 0) return 0;
            int mins = n * 60 + 30;
            if (mins > 0 && mins <= 12 * 60) {
                mark(used, xHalf.start(), xHalf.end());
                return mins;
            }
        }
        Matcher half = Pattern.compile("半\\s*(?:个)?\\s*小时").matcher(s);
        from = 0;
        while (half.find(from)) {
            if (!free(used, half.start(), half.end())) { from = half.start() + 1; continue; }
            mark(used, half.start(), half.end());
            return 30;
        }
        Matcher h = Pattern.compile("(" + NUM + ")\\s*(?:个)?\\s*(?:小时|钟头)").matcher(s);
        from = 0;
        while (h.find(from)) {
            if (!free(used, h.start(), h.end())) { from = h.start() + 1; continue; }
            mark(used, h.start(), h.end());
            int hv = num(h.group(1));
            if (hv < 0) return 0;
            int mins = hv * 60;
            if (mins > 0 && mins <= 12 * 60) return mins;
        }
        Matcher mi = Pattern.compile("(" + NUM + ")\\s*分钟").matcher(s);
        from = 0;
        while (mi.find(from)) {
            if (!free(used, mi.start(), mi.end())) { from = mi.start() + 1; continue; }
            mark(used, mi.start(), mi.end());
            int v = num(mi.group(1));
            if (v > 0 && v <= 12 * 60) return v;
        }
        return 0;
    }

    // ---------------- 工具 ----------------

    /** 没写具体几点时，用句子里的时间段估一个默认时间；多字词会从标题里去掉。 */
    static LocalTime defaultStartByWord(String s, boolean[] used) {
        if (s == null) return LocalTime.of(9, 0);
        String[][] words = {{"清晨", "8"}, {"早上", "8"}, {"上午", "8"}, {"中午", "12"},
                {"午后", "14"}, {"下午", "14"}, {"傍晚", "18"}, {"晚上", "19"}, {"夜里", "19"}, {"晚", "19"}};
        for (String[] w : words) {
            int idx = s.indexOf(w[0]);
            while (idx >= 0) {
                if (free(used, idx, idx + w[0].length())) {
                    mark(used, idx, idx + w[0].length());
                    return LocalTime.of(Integer.parseInt(w[1]), 0);
                }
                idx = s.indexOf(w[0], idx + 1);
            }
        }
        // 单字「早」只用来推断时间，不从标题里删（「早自习」要保留）
        if (s.contains("早")) return LocalTime.of(8, 0);
        return LocalTime.of(9, 0);
    }

    private static LocalTime applyPeriod(String p, int h, int mi) {
        if (p == null) return LocalTime.of(h % 24, mi);
        if ("下午".equals(p) || "午后".equals(p) || "傍晚".equals(p) || "晚上".equals(p)
                || "夜里".equals(p) || "夜".equals(p) || "晚".equals(p)) {
            if (h < 12) h += 12;
        } else if ("中午".equals(p)) {
            if (h <= 10) h += 12;
        } else if ("凌晨".equals(p)) {
            if (h == 12) h = 0;
        } else {
            if (h == 12) h = 0;
        }
        return LocalTime.of(h % 24, mi);
    }

    private static int weekdayOf(String cn) {
        if (cn == null) return 0;
        if (cn.length() == 1 && cn.charAt(0) >= '1' && cn.charAt(0) <= '7') return cn.charAt(0) - '0';
        switch (cn) {
            case "一": return 1;
            case "二": return 2;
            case "三": return 3;
            case "四": return 4;
            case "五": return 5;
            case "六": return 6;
            case "日": return 7;
            case "天": return 7;
            default: return 0;
        }
    }

    private static LocalDate safeDate(int y, int m, int d) {
        try {
            return Calc.clampMonth(y, m, d);
        } catch (Exception e) {
            return null;
        }
    }

    private static String cleanTitle(String s, boolean[] used) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) if (!used[i]) sb.append(s.charAt(i));
        String t = sb.toString().replaceAll("\\s+", " ").trim();
        t = t.replaceAll("@[^\\s@]{1,24}", " ").replaceAll("\\s+", " ").trim();
        t = t.replaceAll("^[\\s,，.。、;；:：\\-—~～]+", "");
        t = t.replaceAll("[\\s,，.。、;；:：\\-—~～]+$", "");
        if (t.length() == 0) t = "日程";
        return t;
    }

    private static int countUsed(boolean[] used) {
        int n = 0;
        for (boolean b : used) if (b) n++;
        return n;
    }

    private static boolean free(boolean[] used, int a, int b) {
        for (int i = a; i < b && i < used.length; i++) if (used[i]) return false;
        return true;
    }

    private static void mark(boolean[] used, int a, int b) {
        for (int i = a; i < b && i < used.length; i++) used[i] = true;
    }
}
