package com.local.myrili.tests;

import com.local.myrili.NotifyIngest;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;

public class NotifyIngestTest {

    private static int passed = 0;
    private static final ArrayList<String> failures = new ArrayList<String>();

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else failures.add(name);
    }

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 12);
    private static final LocalTime NOW = LocalTime.of(10, 0);

    public static void main(String[] args) {
        // 拼接
        check("标题正文长文都能拼上",
                NotifyIngest.combine("妈妈", "明天下午3点体检", null).equals("妈妈 明天下午3点体检"));
        check("全空拼出空串", NotifyIngest.combine(null, null, null).isEmpty());
        check("长文本优先补全", NotifyIngest.combine("张老师", "开会", "明天9点在302开会").contains("明天9点"));
        check("副标题也算进去", NotifyIngest.combineAll("妈妈", "记得", null, "明天下午三点体检", null)
                .contains("明天下午三点"));
        check("多行通知取得到内容", NotifyIngest.combineAll("群聊", "收到一条消息", null, null,
                new CharSequence[]{"明天七点集合", "别迟到"}).contains("明天七点"));
        check("多行里的日程能被识别", NotifyIngest.looksLikeSchedule(
                NotifyIngest.combineAll(null, "收到一条消息", null, null,
                        new CharSequence[]{"明天七点集合"}), TODAY, NOW));
        check("combineAll 全空不崩", NotifyIngest.combineAll(null, null, null, null, null).isEmpty());

        // 微信聚合前缀
        check("去掉「[2条]某人: 」前缀",
                NotifyIngest.stripPrefix("[2条]孙雪婷: 明天下午三点喝咖啡").equals("明天下午三点喝咖啡"));
        check("去掉「某人: 」前缀",
                NotifyIngest.stripPrefix("孙雪婷：明天下午三点喝咖啡").equals("明天下午三点喝咖啡"));
        check("普通消息原样保留",
                NotifyIngest.stripPrefix("明天下午三点喝咖啡").equals("明天下午三点喝咖啡"));
        check("不把 12:30 当名字前缀",
                NotifyIngest.stripPrefix("12:30 开会").equals("12:30 开会"));
        check("空串安全", NotifyIngest.stripPrefix("").isEmpty());
        check("null 安全", NotifyIngest.stripPrefix(null).isEmpty());
        check("只剩表情也不崩", NotifyIngest.stripPrefix("[3条]群聊: [动画表情]").equals("[动画表情]"));

        // 白名单
        check("微信打开时接受微信", NotifyIngest.allow("com.tencent.mm", true, "com.android.mms"));
        check("微信关掉时不接受", !NotifyIngest.allow("com.tencent.mm", false, "com.android.mms"));
        check("短信来源单独判断", NotifyIngest.allow("com.android.mms", false, "com.android.mms"));
        check("别的 App 不碰", !NotifyIngest.allow("com.other.app", true, "com.android.mms"));
        check("空包名不崩", !NotifyIngest.allow(null, true, "com.android.mms"));

        // 像不像日程
        check("有时间的接受", NotifyIngest.looksLikeSchedule("明天下午3点去体检", TODAY, NOW));
        check("只有日期也接受", NotifyIngest.looksLikeSchedule("12月20日交材料", TODAY, NOW));
        check("普通寒暄不接受", !NotifyIngest.looksLikeSchedule("在吗，晚上吃点啥", TODAY, NOW));
        check("模糊日期也认（明天一起吃饭）", NotifyIngest.looksLikeSchedule("明天一起吃饭吧", TODAY, NOW));
        check("「明天见」也认", NotifyIngest.looksLikeSchedule("明天见", TODAY, NOW));
        check("「明天早自习」也认", NotifyIngest.looksLikeSchedule("明天早自习", TODAY, NOW));
        check("有具体时间就认", NotifyIngest.looksLikeSchedule("下午三点喝咖啡", TODAY, NOW));
        check("没有日期和时间的闲聊不认", !NotifyIngest.looksLikeSchedule("再修复一下吧", TODAY, NOW));
        check("太短的忽略", !NotifyIngest.looksLikeSchedule("好", TODAY, NOW));
        check("空内容不崩", !NotifyIngest.looksLikeSchedule("", TODAY, NOW));
        check("null 不崩", !NotifyIngest.looksLikeSchedule(null, TODAY, NOW));

        // 去重
        String k1 = NotifyIngest.key("com.tencent.mm", "明天9点开会");
        String k2 = NotifyIngest.key("com.tencent.mm", "明天9点开会");
        String k3 = NotifyIngest.key("com.tencent.mm", "明天10点开会");
        check("同来源同内容键相同", k1.equals(k2));
        check("内容不同键不同", !k1.equals(k3));
        check("重复能被识别", NotifyIngest.isDuplicate(
                new ArrayList<String>(Arrays.asList(k1, "abc")), k2));
        check("没记过的不算重复", !NotifyIngest.isDuplicate(new ArrayList<String>(Arrays.asList("abc")), k1));
        check("空列表不崩", !NotifyIngest.isDuplicate(new ArrayList<String>(), k1));

        // 来源与完整消息
        check("私聊来源", "微信 · 张三".equals(
                NotifyIngest.sourceLabel("com.tencent.mm", "张三", "明天三点开会")));
        check("群聊来源带发送人", "微信 · 家庭群（张三）".equals(
                NotifyIngest.sourceLabel("com.tencent.mm", "家庭群", "张三: 明天三点开会")));
        check("群聊同一个人不重复", "微信 · 张三".equals(
                NotifyIngest.sourceLabel("com.tencent.mm", "张三", "张三: 明天三点开会")));
        check("短信来源", "短信 · 10086".equals(
                NotifyIngest.sourceLabel("com.android.mms", "10086", "明天三点开会")));
        check("没有标题时退回发送人", "微信 · 张三".equals(
                NotifyIngest.sourceLabel("com.tencent.mm", "", "张三: 明天三点开会")));
        check("都没有就只写微信", "微信".equals(
                NotifyIngest.sourceLabel("com.tencent.mm", "", "明天三点开会")));
        check("时间不是人名", "".equals(NotifyIngest.senderOf("12:30 开会")));
        check("完整消息去掉条数", "张三: 明天三点开会".equals(
                NotifyIngest.fullText("[2条]张三: 明天三点开会")));

        System.out.println("通过 " + passed + " 项，失败 " + failures.size() + " 项");
        for (String f : failures) System.out.println("  ✗ " + f);
        if (!failures.isEmpty()) System.exit(1);
        System.out.println("全部通过");
    }
}
