package com.local.myrili.tests;

import com.local.myrili.NotifyInbox;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;

public class NotifyInboxTest {

    private static int passed = 0;
    private static final ArrayList<String> failures = new ArrayList<String>();

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else failures.add(name);
    }

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 13);
    private static final LocalTime NOW = LocalTime.of(13, 0);

    private static ArrayList<String> lines(String... s) {
        return new ArrayList<String>(Arrays.asList(s));
    }

    public static void main(String[] args) {
        // 带微信前缀能剥掉并解析
        ArrayList<NotifyInbox.Candidate> c1 = NotifyInbox.extract(
                lines("[2条]孙雪婷: 后天早上八点上课"), TODAY, NOW);
        check("剥前缀后得到一条候选", c1.size() == 1);
        check("正文干净", c1.size() == 1 && c1.get(0).content.equals("后天早上八点上课"));
        check("时间解析正确", c1.size() == 1 && c1.get(0).draft.start.getHour() == 8);
        check("日期是后天", c1.size() == 1 && c1.get(0).draft.date.equals(LocalDate.of(2026, 12, 15)));

        // 只写日期也认（模糊时间）
        ArrayList<NotifyInbox.Candidate> c2 = NotifyInbox.extract(lines("明天见"), TODAY, NOW);
        check("「明天见」是候选", c2.size() == 1);
        check("「明天见」默认上午九点", c2.size() == 1 && c2.get(0).draft.start.getHour() == 9);

        // 一条通知里多行，各自成候选
        ArrayList<NotifyInbox.Candidate> c3 = NotifyInbox.extract(
                lines("张三: 明天七点集合", "李四: 后天下午三点开会"), TODAY, NOW);
        check("多行各自解析", c3.size() == 2);

        // 同一条通知里重复的行只算一次
        ArrayList<NotifyInbox.Candidate> c4 = NotifyInbox.extract(
                lines("明天七点集合", "明天七点集合"), TODAY, NOW);
        check("重复行合并", c4.size() == 1);

        // 没有日期时间的不算
        check("闲聊不产生候选", NotifyInbox.extract(lines("哈哈哈", "再修复一下吧"), TODAY, NOW).isEmpty());
        check("空列表安全", NotifyInbox.extract(new ArrayList<String>(), TODAY, NOW).isEmpty());
        check("null 安全", NotifyInbox.extract(null, TODAY, NOW).isEmpty());
        check("纯名字不产生候选", NotifyInbox.extract(lines("孙雪婷"), TODAY, NOW).isEmpty());

        System.out.println("通过 " + passed + " 项，失败 " + failures.size() + " 项");
        for (String f : failures) System.out.println("  ✗ " + f);
        if (!failures.isEmpty()) System.exit(1);
        System.out.println("全部通过");
    }
}
