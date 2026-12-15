package com.local.myrili.tests;

import com.local.myrili.Lunar;

import java.time.LocalDate;
import java.util.ArrayList;

public class LunarTest {

    private static int passed = 0;
    private static final ArrayList<String> failures = new ArrayList<String>();

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else failures.add(name);
    }

    private static void expect(String solar, int y, int m, int d, int leap) {
        LocalDate dt = LocalDate.parse(solar);
        int[] l = Lunar.toLunar(dt);
        if (l == null) { check(solar + " 换算失败", false); return; }
        check(solar + " → " + y + "-" + m + "-" + d + "，实际 " + l[0] + "-" + l[1] + "-" + l[2],
                l[0] == y && l[1] == m && l[2] == d && l[3] == leap);
    }

    public static void main(String[] args) {
        // 春节锚点（权威数据）
        expect("2024-02-10", 2024, 1, 1, 0);
        expect("2025-01-29", 2025, 1, 1, 0);
        expect("2026-02-17", 2026, 1, 1, 0);
        expect("2027-02-06", 2027, 1, 1, 0);

        // 常见节日
        expect("2026-09-25", 2026, 8, 15, 0);   // 中秋
        expect("2026-12-13", 2026, 11, 5, 0);   // 十一月初五

        // 闰月（2023 闰二月、2033 闰十一月）
        expect("2023-03-22", 2023, 2, 1, 1);
        expect("2033-12-22", 2033, 11, 1, 1);

        // 往返一致
        LocalDate[] samples = {LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31),
                LocalDate.of(2000, 5, 20), LocalDate.of(2030, 8, 8)};
        for (LocalDate d : samples) {
            int[] l = Lunar.toLunar(d);
            LocalDate back = Lunar.toSolar(l[0], l[1], l[2], l[3] == 1);
            check("往返一致 " + d, d.equals(back));
        }

        // 名称
        check("十一月叫冬月", "冬月".equals(Lunar.monthName(11)));
        check("十二月叫腊月", "腊月".equals(Lunar.monthName(12)));
        check("初一", "初一".equals(Lunar.dayName(1)));
        check("初十", "初十".equals(Lunar.dayName(10)));
        check("十五", "十五".equals(Lunar.dayName(15)));
        check("二十", "二十".equals(Lunar.dayName(20)));
        check("廿一", "廿一".equals(Lunar.dayName(21)));
        check("三十", "三十".equals(Lunar.dayName(30)));
        check("格式化成农历文字", "农历八月十五".equals(Lunar.format(LocalDate.of(2026, 9, 25))));

        // 下一次农历中秋
        LocalDate next = Lunar.nextOccurrence(8, 15, LocalDate.of(2026, 12, 13));
        check("下一次中秋是 2027-09-15，实际 " + next, LocalDate.of(2027, 9, 15).equals(next));

        // 今天正好是那天：应返回今天
        LocalDate today = Lunar.nextOccurrence(8, 15, LocalDate.of(2026, 9, 25));
        check("当天返回当天", LocalDate.of(2026, 9, 25).equals(today));

        // 三十遇到小月按当月最后一天
        LocalDate clamped = Lunar.toSolar(2026, 1, 30, false);
        check("月末自动收敛", clamped != null);

        // 超范围安全
        check("超范围返回 null", Lunar.toLunar(LocalDate.of(1800, 1, 1)) == null);
        check("非法农历日期返回 null", Lunar.toSolar(2026, 13, 1, false) == null);

        System.out.println("通过 " + passed + " 项，失败 " + failures.size() + " 项");
        for (String f : failures) System.out.println("  ✗ " + f);
        if (!failures.isEmpty()) System.exit(1);
        System.out.println("全部通过");
    }
}
