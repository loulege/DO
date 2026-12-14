package com.local.myrili.tests;

import com.local.myrili.CountdownParser;

import java.time.LocalDate;
import java.util.ArrayList;

public class CountdownParseTest {

    private static int passed = 0;
    private static final ArrayList<String> failures = new ArrayList<String>();

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else failures.add(name);
    }

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 13);

    private static void expect(String input, String title, String date, boolean yearly) {
        CountdownParser.Draft d = CountdownParser.parse(input, TODAY);
        if (d == null) {
            check("「" + input + "」解析为空", false);
            return;
        }
        check("「" + input + "」标题=" + title + "，实际=" + d.title, title.equals(d.title));
        check("「" + input + "」日期=" + date + "，实际=" + d.date, date.equals(d.date.toString()));
        check("「" + input + "」每年=" + yearly + "，实际=" + d.yearly, yearly == d.yearly);
    }

    public static void main(String[] args) {
        expect("12月25日圣诞节", "圣诞节", "2026-12-25", false);
        expect("每年3月8日妇女节", "妇女节", "2027-03-08", true);
        expect("明天交房租", "交房租", "2026-12-14", false);
        expect("下周三考试", "考试", "2026-12-16", false);
        expect("每年5月1日", "纪念日", "2027-05-01", true);
        expect("2027年6月7日高考", "高考", "2027-06-07", false);

        // 农历说法
        CountdownParser.Draft lunarDraft = CountdownParser.parse("农历腊月初八", TODAY);
        check("识别为农历", lunarDraft != null && lunarDraft.lunar);
        check("农历月份正确", lunarDraft != null && lunarDraft.lunarMonth == 12);
        check("农历日期正确", lunarDraft != null && lunarDraft.lunarDay == 8);
        check("农历自动每年重复", lunarDraft != null && lunarDraft.yearly);

        CountdownParser.Draft mid = CountdownParser.parse("阴历八月十五 中秋", TODAY);
        check("阴历说法也认", mid != null && mid.lunar && mid.lunarMonth == 8 && mid.lunarDay == 15);
        check("农历标题去掉日期词", mid != null && mid.title.contains("中秋") && !mid.title.contains("月"));

        // 不带「农历」字样也要认
        CountdownParser.Draft bare = CountdownParser.parse("十月初四纪念日", TODAY);
        check("裸写农历可识别", bare != null && bare.lunar && bare.lunarMonth == 10 && bare.lunarDay == 4);
        check("裸写农历标题正确", bare != null && "纪念日".equals(bare.title));

        CountdownParser.Draft zheng = CountdownParser.parse("正月初一拜年", TODAY);
        check("正月初一可识别", zheng != null && zheng.lunar && zheng.lunarMonth == 1 && zheng.lunarDay == 1);

        CountdownParser.Draft la = CountdownParser.parse("腊月廿三 小年", TODAY);
        check("腊月廿三可识别", la != null && la.lunar && la.lunarMonth == 12 && la.lunarDay == 23);

        // 节日名
        CountdownParser.Draft midAutumn = CountdownParser.parse("中秋节", TODAY);
        check("中秋按农历八月十五", midAutumn != null && midAutumn.lunar
                && midAutumn.lunarMonth == 8 && midAutumn.lunarDay == 15);
        CountdownParser.Draft laba = CountdownParser.parse("腊八节", TODAY);
        check("腊八按农历腊月初八", laba != null && laba.lunar
                && laba.lunarMonth == 12 && laba.lunarDay == 8);
        CountdownParser.Draft dragon = CountdownParser.parse("端午节", TODAY);
        check("端午按农历五月初五", dragon != null && dragon.lunar
                && dragon.lunarMonth == 5 && dragon.lunarDay == 5);

        // 回归：十二月十六日 是公历，不能被当成农历二月十六
        CountdownParser.Draft dec = CountdownParser.parse("十二月十六日人工智能考核", TODAY);
        check("十二月十六日按公历", dec != null && !dec.lunar);
        check("公历日期正确", dec != null && dec.date != null
                && dec.date.getMonthValue() == 12 && dec.date.getDayOfMonth() == 16);
        check("公历标题正确", dec != null && "人工智能考核".equals(dec.title));

        CountdownParser.Draft decLunar = CountdownParser.parse("农历十二月十六人工智能考核", TODAY);
        check("明确写农历才按农历", decLunar != null && decLunar.lunar
                && decLunar.lunarMonth == 12 && decLunar.lunarDay == 16);

        CountdownParser.Draft la16 = CountdownParser.parse("腊月十六", TODAY);
        check("腊月十六按农历", la16 != null && la16.lunar && la16.lunarMonth == 12 && la16.lunarDay == 16);

        CountdownParser.Draft dec20 = CountdownParser.parse("十二月二十日考试", TODAY);
        check("十二月二十日按公历", dec20 != null && !dec20.lunar
                && dec20.date != null && dec20.date.getMonthValue() == 12 && dec20.date.getDayOfMonth() == 20);

        check("没日期返回 null", CountdownParser.parse("买牛奶", TODAY) == null);
        check("空串返回 null", CountdownParser.parse("", TODAY) == null);
        check("null 返回 null", CountdownParser.parse(null, TODAY) == null);

        CountdownParser.Draft birthday = CountdownParser.parse("我生日 每年4月2日", TODAY);
        check("生日自动算每年", birthday != null && birthday.yearly);
        check("生日标题不含「我生日」前缀以外的词", birthday != null && !birthday.title.contains("每年"));

        System.out.println("通过 " + passed + " 项，失败 " + failures.size() + " 项");
        for (String f : failures) System.out.println("  ✗ " + f);
        if (!failures.isEmpty()) System.exit(1);
        System.out.println("全部通过");
    }
}
