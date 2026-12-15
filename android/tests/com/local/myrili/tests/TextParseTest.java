package com.local.myrili.tests;

import com.local.myrili.Calc;
import com.local.myrili.TextParser;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;

public class TextParseTest {

    private static int passed = 0;
    private static final ArrayList<String> failures = new ArrayList<String>();

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else failures.add(name);
    }

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 12); // 周六
    private static final LocalTime NOW = LocalTime.of(10, 0);

    private static TextParser.Draft p(String s) {
        return TextParser.parse(s, TODAY, NOW);
    }

    private static void expect(String input, String title, String date, String start, String end) {
        TextParser.Draft d = p(input);
        if (d == null) {
            check("「" + input + "」解析为空", false);
            return;
        }
        check("「" + input + "」标题=" + title + "，实际=" + d.title, title.equals(d.title));
        if (date != null) {
            check("「" + input + "」日期=" + date + "，实际=" + d.date,
                    d.date != null && date.equals(d.date.toString()));
        }
        check("「" + input + "」开始=" + start + "，实际=" + Calc.hm(d.start), start.equals(Calc.hm(d.start)));
        check("「" + input + "」结束=" + end + "，实际=" + Calc.hm(d.end), end.equals(Calc.hm(d.end)));
    }

    public static void main(String[] args) {
        expect("明天下午3点开会", "开会", "2026-12-13", "15:00", "16:00");
        expect("今晚7点半健身", "健身", "2026-12-12", "19:30", "20:30");
        expect("12月20日上午10点面试", "面试", "2026-12-20", "10:00", "11:00");
        expect("2027年1月11日考试3小时", "考试", "2027-01-11", "09:00", "12:00");
        expect("12-20 15:30 交材料", "交材料", "2026-12-20", "15:30", "16:30");
        expect("中午12点吃饭", "吃饭", "2026-12-12", "12:00", "13:00");
        expect("周五开会", "开会", "2026-12-18", "09:00", "10:00");
        expect("明天30分钟开会", "开会", "2026-12-13", "09:00", "09:30");
        expect("后天下午2点体检1个半小时", "体检", "2026-12-14", "14:00", "15:30");
        expect("下周一9:00交周报", "交周报", "2026-12-14", "09:00", "10:00");
        expect("下周三15:00见客户", "见客户", "2026-12-16", "15:00", "16:00");
        expect("大后天上午11点取快递", "取快递", "2026-12-15", "11:00", "12:00");

        // 模糊时间：按时间段给默认值
        expect("明天早自习", "早自习", "2026-12-13", "08:00", "09:00");
        expect("明天中午吃饭", "吃饭", "2026-12-13", "12:00", "13:00");
        expect("明晚开会", "开会", "2026-12-13", "19:00", "20:00");
        expect("明天下午见", "见", "2026-12-13", "14:00", "15:00");

        // 只有时段词（不带日期）也算模糊时间
        expect("上午开会", "开会", "2026-12-13", "08:00", "09:00");  // 现在已过 8 点，顺延到明天
        expect("下午开会", "开会", "2026-12-12", "14:00", "15:00");
        expect("晚上开会", "开会", "2026-12-12", "19:00", "20:00");
        expect("中午吃饭", "吃饭", "2026-12-12", "12:00", "13:00");
        // 新增的相对日词
        expect("明晨出发", "出发", "2026-12-13", "08:00", "09:00");
        expect("今晨出发", "出发", "2026-12-12", "08:00", "09:00");
        expect("后儿体检", "体检", "2026-12-14", "09:00", "10:00");
        expect("大后儿考试", "考试", "2026-12-15", "09:00", "10:00");
        expect("今晚儿开会", "开会", "2026-12-12", "19:00", "20:00");
        // 没写星期几的下周
        expect("下周开会", "开会", "2026-12-14", "09:00", "10:00");
        // 群聊 @ 提及不进标题
        expect("@所有人 今晚晚自习在桃东609", "晚自习在桃东609", "2026-12-12", "19:00", "20:00");

        // 寒暄 / 问句不当日程
        check("问候不认", p("早上好") == null || !p("早上好").hasDate);
        check("问句不认", p("晚上吃点什么") == null || !p("晚上吃点什么").hasDate);
        expect("后天上课", "上课", "2026-12-14", "09:00", "10:00");
        expect("明天见", "见", "2026-12-13", "09:00", "10:00");

        // 中文数字（用户实际输入的就是这种）
        expect("明天七点起床", "起床", "2026-12-13", "07:00", "08:00");
        expect("晚上十点半睡觉", "睡觉", "2026-12-12", "22:30", "23:30");
        expect("下午两点开会", "开会", "2026-12-12", "14:00", "15:00");
        expect("七点一刻出门", "出门", "2026-12-13", "07:15", "08:15"); // 早上 7:15 已过，顺延明天
        expect("十二点吃饭", "吃饭", "2026-12-12", "12:00", "13:00");
        expect("十二月二十日交材料", "交材料", "2026-12-20", "09:00", "10:00");
        expect("下午三点健身两个小时", "健身", "2026-12-12", "15:00", "17:00");
        expect("明天上午十点到十一点", "日程", "2026-12-13", "10:00", "11:00");

        check("num 解析「七」", TextParser.num("七") == 7);
        check("num 解析「十」", TextParser.num("十") == 10);
        check("num 解析「十二」", TextParser.num("十二") == 12);
        check("num 解析「二十三」", TextParser.num("二十三") == 23);
        check("num 解析「两」", TextParser.num("两") == 2);
        check("num 解析阿拉伯", TextParser.num("19") == 19);

        // 只给时间、已经过了 → 顺延到明天
        TextParser.Draft morning = p("早上8点跑步");
        check("过点顺延到明天", morning.date.toString().equals("2026-12-13") && Calc.hm(morning.start).equals("08:00"));

        // 每周重复
        TextParser.Draft weekly = p("每周三晚上7点健身");
        check("每周三识别为重复", weekly.weekly);
        check("每周三的星期正确", weekly.weekdays.size() == 1 && weekly.weekdays.get(0) == 3);
        check("每周三时间正确", Calc.hm(weekly.start).equals("19:00"));
        check("每周三标题正确", "健身".equals(weekly.title));

        TextParser.Draft everyMon = p("每周一早上9点打卡");
        check("每周一识别", everyMon.weekly && everyMon.weekdays.get(0) == 1);

        // 什么都没有 → 不猜，交给用户
        TextParser.Draft plain = p("买牛奶");
        check("没时间信息的句子不硬编", plain != null && !plain.hasDate && !plain.hasTime);
        check("没时间信息时保留原句作标题", "买牛奶".equals(plain.title));

        // 边界：空串
        check("空串返回 null", TextParser.parse("", TODAY, NOW) == null);
        check("null 返回 null", TextParser.parse(null, TODAY, NOW) == null);

        // 时间修饰词
        check("晚上7点=19:00", Calc.hm(p("晚上7点睡觉").start).equals("19:00"));
        check("凌晨12点=00:00", Calc.hm(p("凌晨12点出发").start).equals("00:00"));
        check("中午1点=13:00", Calc.hm(p("中午1点吃饭").start).equals("13:00"));
        check("上午12点=00:00", Calc.hm(p("上午12点上线").start).equals("00:00"));

        // 标题清理
        check("标点被清掉", "开会".equals(p("明天下午3点，开会。").title));
        check("标题为空时兜底", "日程".equals(p("明天下午3点").title));

        // 今年已过的日期自动算明年
        TextParser.Draft past = p("3月8日交材料");
        check("已过的月日算到明年", past.date.toString().equals("2027-03-08"));

        System.out.println("通过 " + passed + " 项，失败 " + failures.size() + " 项");
        for (String f : failures) System.out.println("  ✗ " + f);
        if (!failures.isEmpty()) System.exit(1);
        System.out.println("全部通过");
    }
}
