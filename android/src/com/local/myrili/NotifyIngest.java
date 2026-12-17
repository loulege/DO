package com.local.myrili;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;

/** 通知内容的筛选规则：纯逻辑，可单测。 */
public final class NotifyIngest {

    public static final String PKG_WECHAT = "com.tencent.mm";

    private NotifyIngest() {}

    /** 把通知里的标题、正文、长文本拼成一段可解析的文字。 */
    public static String combine(CharSequence title, CharSequence text, CharSequence bigText) {
        return combineAll(title, text, bigText, null, null);
    }

    /** 更全的取文本方式：正文、长文、副标题、多行都算上。 */
    public static String combineAll(CharSequence title, CharSequence text, CharSequence bigText,
                                    CharSequence subText, CharSequence[] lines) {
        StringBuilder sb = new StringBuilder();
        if (title != null) sb.append(title).append(" ");
        if (text != null) sb.append(text).append(" ");
        if (bigText != null) sb.append(bigText).append(" ");
        if (subText != null) sb.append(subText).append(" ");
        if (lines != null) {
            for (CharSequence l : lines) {
                if (l != null) sb.append(l).append(" ");
            }
        }
        return sb.toString().replaceAll("\\s+", " ").trim();
    }

    /** 去掉微信聚合通知的前缀，例如「[2条]孙雪婷: 明天三点喝咖啡」→「明天三点喝咖啡」。 */
    public static String stripPrefix(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        s = s.replaceAll("^\\[?\\d+条\\]?\\s*", "");
        // 只去掉「名字: 」这种前缀，别把「12:30 开会」的时间去掉
        s = s.replaceAll("^(?=[^:：]*[^\\d\\s:：])[^:：]{1,24}[:：]\\s*", "");
        return s.trim();
    }


    /** 展示用的完整消息：去掉「[2条]」，保留「发送者: 」前缀。 */
    public static String fullText(String raw) {
        if (raw == null) return "";
        return raw.trim().replaceAll("^\\[?\\d+条\\]?\\s*", "").trim();
    }

    /** 从「张三: 明天开会」里取出张三；不是人名就返回空串。 */
    public static String senderOf(String raw) {
        if (raw == null) return "";
        String s = raw.trim().replaceAll("^\\[?\\d+条\\]?\\s*", "");
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("^([^:：]{1,24})[:：]\\s*\\S.*$").matcher(s);
        if (!m.matches()) return "";
        String who = m.group(1).trim();
        if (who.matches("^[\\d\\s:：]+$")) return "";
        return who;
    }

    /** 来源说明：微信 · 张三 / 微信 · 家庭群（张三）/ 短信 · 10086。 */
    public static String sourceLabel(String pkg, String title, String raw) {
        boolean wechat = PKG_WECHAT.equals(pkg);
        String base = wechat ? "微信" : "短信";
        String t = title == null ? "" : title.trim();
        String sender = senderOf(raw);
        String who;
        if (wechat) {
            if (t.length() == 0) who = sender;
            else if (sender.length() > 0 && !sender.equals(t)) who = t + "（" + sender + "）";
            else who = t;
        } else {
            who = t.length() > 0 ? t : sender;
        }
        if (who.length() == 0) return base;
        return base + " · " + who;
    }

    /** 这个来源要不要处理。 */
    public static boolean allow(String pkg, boolean wechatOn, String smsPkg) {
        if (pkg == null) return false;
        if (wechatOn && PKG_WECHAT.equals(pkg)) return true;
        return smsPkg != null && smsPkg.length() > 0 && smsPkg.equals(pkg);
    }

    /**
     * 通知里算不算一条日程：只要出现了日期或具体时间就认。
     * 「明天见」「明天早自习」这类模糊说法也认，时间由 TextParser 按「早/中午/下午/晚上」给默认值，
     * 最终是否入库由用户点「添加」决定。
     */
    public static boolean looksLikeSchedule(String content, LocalDate today, LocalTime now) {
        if (content == null) return false;
        String s = content.trim();
        if (s.length() < 3) return false;
        TextParser.Draft d = TextParser.parse(s, today, now);
        return d != null && (d.hasDate || d.timeFromText);
    }

    /** 去重键：同一来源、同一句话，短时间内只记一次。 */
    public static String key(String pkg, String content) {
        String s = (pkg == null ? "" : pkg) + "|" + (content == null ? "" : content);
        return Integer.toHexString(s.hashCode());
    }

    /** 在一个去重列表里判断是否重复（列表按时间先后保存，最多 30 条）。 */
    public static boolean isDuplicate(ArrayList<String> recent, String key) {
        return recent != null && recent.contains(key);
    }
}
