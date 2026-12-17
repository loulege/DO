package com.local.myrili;

import android.app.Notification;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;

/**
 * 通知识别：只负责「把通知里的文字取出来」，具体判断交给 NotifyInbox / Duplicates / Pending。
 * 每一步都会写进「最近识别记录」，方便定位问题。
 */
public class NotifyListener extends NotificationListenerService {

    /** 系统对同一条消息的重复推送，90 秒内只处理一次。 */
    private static final RecentWindow WINDOW = new RecentWindow();

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        try {
            NotifyConfig.setConnected(this, "已连接 · " + Calc.hm(LocalTime.now()));
            NotifyConfig.setConnectedAt(this, System.currentTimeMillis());
            NotifyLog.add(this, "监听已连接", "");
        } catch (Throwable ignored) {}
    }

    @Override
    public void onListenerDisconnected() {
        super.onListenerDisconnected();
        try {
            NotifyConfig.setConnected(this, "");
            NotifyConfig.setConnectedAt(this, 0);
        } catch (Throwable ignored) {}
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        try {
            handle(sbn);
        } catch (Throwable t) {
            try { NotifyLog.add(this, "处理出错：" + t.getClass().getSimpleName(), ""); } catch (Throwable ignored) {}
        }
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn, RankingMap rankingMap) {
        try {
            handle(sbn);
        } catch (Throwable ignored) {}
    }

    private void handle(StatusBarNotification sbn) {
        if (sbn == null || !NotifyConfig.enabled(this)) return;

        String pkg = sbn.getPackageName();
        String smsPkg = NotifyConfig.smsPkg(this);

        // 先记「这个 App 到底有没有给过通知」，微信和别的分开记，方便判断是谁没发
        try {
            if (NotifyIngest.PKG_WECHAT.equals(pkg)) {
                NotifyConfig.setWechatSeen(this, Calc.hm(LocalTime.now()));
            } else if (!NotifyIngest.allow(pkg, true, smsPkg)) {
                NotifyConfig.setOtherSeen(this, shortPkg(pkg) + " · " + Calc.hm(LocalTime.now()));
            }
        } catch (Throwable ignored) {}

        if (!NotifyIngest.allow(pkg, NotifyConfig.wechat(this),
                NotifyConfig.sms(this) ? smsPkg : null)) return;

        Notification n = sbn.getNotification();
        if (n == null || n.extras == null) return;

        ArrayList<String> raw = collectText(n);
        if (raw.isEmpty()) {
            NotifyLog.add(this, "这条通知没有可读文字", "");
            return;
        }

        String source = NotifyIngest.PKG_WECHAT.equals(pkg) ? "微信" : "短信";
        String firstRaw = NotifyIngest.stripPrefix(raw.get(0));
        try {
            NotifyConfig.setLastAny(this, source + " · " + Calc.hm(LocalTime.now())
                    + "（" + (firstRaw.length() > 16 ? firstRaw.substring(0, 16) + "…" : firstRaw) + "）");
        } catch (Throwable ignored) {}

        String chatTitle = "";
        {
            CharSequence tv = n.extras.getCharSequence(Notification.EXTRA_TITLE);
            if (tv != null) chatTitle = tv.toString();
        }

        LocalDate today = LocalDate.now();
        LocalTime now = LocalTime.now();
        ArrayList<NotifyInbox.Candidate> list = NotifyInbox.extract(raw, today, now);
        if (list.isEmpty()) {
            NotifyLog.add(this, "没认出日期或时间", firstRaw);
            return;
        }

        for (NotifyInbox.Candidate c : list) {
            String key = pkg + "|" + c.content;
            if (!WINDOW.accept(key, System.currentTimeMillis(), RecentWindow.DEFAULT_MS)) {
                NotifyLog.add(this, "系统重复推送，跳过", c.content);
                continue;
            }
            String rawFull = NotifyIngest.fullText(c.raw);
            if (rawFull.length() == 0) rawFull = c.content;
            String from = NotifyIngest.sourceLabel(pkg, chatTitle, c.raw);
            dispose(c, today, now, source, rawFull, from);
        }
    }

    private String shortPkg(String pkg) {
        if (pkg == null) return "?";
        int dot = pkg.lastIndexOf('.');
        return dot > 0 ? pkg.substring(dot + 1) : pkg;
    }

    /** 把通知里可能藏文字的地方全翻一遍。 */
    private ArrayList<String> collectText(Notification n) {
        ArrayList<String> raw = new ArrayList<String>();
        Bundle ex = n.extras;

        Object messages = ex.get(Notification.EXTRA_MESSAGES);
        if (messages instanceof android.os.Parcelable[]) {
            for (android.os.Parcelable p : (android.os.Parcelable[]) messages) {
                if (p instanceof Bundle) {
                    CharSequence t = ((Bundle) p).getCharSequence("text");
                    if (t != null) raw.add(t.toString());
                }
            }
        }
        CharSequence[] lines = ex.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
        if (lines != null) for (CharSequence l : lines) if (l != null) raw.add(l.toString());

        CharSequence text = ex.getCharSequence(Notification.EXTRA_TEXT);
        if (text != null) raw.add(text.toString());
        CharSequence big = ex.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if (big != null) raw.add(big.toString());
        CharSequence sub = ex.getCharSequence(Notification.EXTRA_SUB_TEXT);
        if (sub != null) raw.add(sub.toString());
        CharSequence title = ex.getCharSequence(Notification.EXTRA_TITLE);
        if (title != null) raw.add(title.toString());

        if (raw.isEmpty()) {
            CharSequence cs = ex.getCharSequence(Notification.EXTRA_TITLE_BIG);
            if (cs != null) raw.add(cs.toString());
        }
        return raw;
    }

    /** 一条候选：日程里没有重复的，交给用户确认。 */
    private void dispose(NotifyInbox.Candidate c, LocalDate today, LocalTime now, String source,
                         String rawFull, String from) {
        TextParser.Draft d = c.draft;
        if (d == null || d.start == null) {
            NotifyLog.add(this, "解析失败", c.content);
            return;
        }

        Model.Schedule s = new Model.Schedule();
        s.id = Store.uid();
        s.title = d.title;
        s.remind = true;
        if (d.weekly) {
            s.repeat = "weekly";
            s.weekdays.addAll(d.weekdays);
            s.date = "";
        } else {
            s.repeat = "once";
            s.date = d.date == null ? today.toString() : d.date.toString();
        }
        s.start = Calc.hm(d.start);
        s.end = Calc.hm(d.end);

        String when;
        if (d.weekly) {
            StringBuilder sb = new StringBuilder("每周");
            for (Integer w : d.weekdays) sb.append(Calc.wdChar(w));
            when = sb.toString() + " " + s.start;
        } else {
            when = Calc.mdCn(d.date) + " " + s.start;
        }

        Store st = Store.get(this);
        if (Duplicates.find(st.schedules, s, null) != null) {
            NotifyLog.add(this, "日程里已存在，不弹窗", c.content);
            return;
        }

        if (NotifyConfig.needConfirm(this)) {
            Pending.Item it = new Pending.Item();
            it.id = s.id;
            it.title = s.title;
            it.date = s.date;
            it.start = s.start;
            it.end = s.end;
            it.repeat = s.repeat;
            it.weekdays.addAll(s.weekdays);
            it.raw = rawFull == null ? "" : rawFull;
            it.source = from == null ? "" : from;
            String pid = Pending.add(this, it);
            Alarms.showConfirm(this, pid, s.title, when, it.raw, it.source);
            NotifyLog.add(this, "等你确认 " + when, c.content);
            return;
        }

        st.schedules.add(s);
        st.save();
        Alarms.rescheduleAll(this);
        NotifyLog.add(this, "已添加 " + when, c.content);
        Alarms.show(this, "已记下日程：" + s.title, when);
    }
}
