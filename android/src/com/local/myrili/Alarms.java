package com.local.myrili;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

public class Alarms {

    public static final String ACTION_REMIND = "com.local.myrili.REMIND";
    public static final String ACTION_DAILY = "com.local.myrili.DAILY";
    public static final String CHANNEL = "plan";
    private static final String PREF = "alarmbook";
    private static final String KEY_RC = "rc";

    public static void ensureChannel(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel ch = nm.getNotificationChannel(CHANNEL);
        if (ch == null) {
            ch = new NotificationChannel(CHANNEL, "日程提醒", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("日程到点时提醒你");
            ch.enableVibration(true);
            nm.createNotificationChannel(ch);
        }
    }

    public static boolean canExact(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return false;
        if (Build.VERSION.SDK_INT >= 31) return am.canScheduleExactAlarms();
        return true;
    }

    private static PendingIntent remindPi(Context c, int rc, String id, String date, String title, String when) {
        Intent i = new Intent(c, NotifyReceiver.class);
        i.setAction(ACTION_REMIND);
        i.putExtra("id", id);
        i.putExtra("date", date);
        i.putExtra("title", title);
        i.putExtra("when", when);
        i.setData(android.net.Uri.parse("myrili://remind/" + rc));
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(c, rc, i, flags);
    }

    private static PendingIntent dailyPi(Context c) {
        Intent i = new Intent(c, DailyReceiver.class);
        i.setAction(ACTION_DAILY);
        i.setData(android.net.Uri.parse("myrili://daily"));
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(c, 999999, i, flags);
    }

    /** 重排未来 8 天的提醒，并安排每天 0:10 的滚动刷新。 */
    public static synchronized void rescheduleAll(Context c) {
        ensureChannel(c);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        SharedPreferences sp = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        Set<String> old = sp.getStringSet(KEY_RC, new HashSet<String>());
        for (String s : old) {
            try {
                am.cancel(remindPi(c, Integer.parseInt(s), "", "", "", ""));
            } catch (Exception ignored) {}
        }

        ArrayList<Plan.Reminder> plan = Plan.upcoming(Store.get(c).schedules, LocalDateTime.now(), 8);
        HashSet<String> book = new HashSet<String>();
        for (Plan.Reminder r : plan) {
            PendingIntent pi = remindPi(c, r.requestCode, r.scheduleId, r.date, r.title, r.label);
            try {
                if (canExact(c)) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.atMillis, pi);
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.atMillis, pi);
                }
            } catch (SecurityException e) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.atMillis, pi);
            }
            book.add(String.valueOf(r.requestCode));
        }

        LocalDate tomorrow = LocalDate.now().plusDays(1);
        long rAt = LocalDateTime.of(tomorrow, LocalTime.of(0, 10))
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        PendingIntent dpi = dailyPi(c);
        try {
            if (canExact(c)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, rAt, dpi);
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, rAt, dpi);
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, rAt, dpi);
        }

        scheduleOverdue(c);

        sp.edit().putStringSet(KEY_RC, book).apply();
    }

    /** 每 20 分钟唤醒一次，防止系统把监听进程杀掉后再也醒不过来。 */
    public static void scheduleHeartbeat(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(c, WatchdogReceiver.class);
        i.setAction(WatchdogReceiver.ACTION_HEARTBEAT);
        i.setData(android.net.Uri.parse("myrili://heartbeat"));
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getBroadcast(c, 5000, i, flags);
        long at = System.currentTimeMillis() + 20L * 60L * 1000L;
        try {
            if (canExact(c)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    /** 软件里处理过某条待确认后，把它对应的通知也撤掉。 */
    public static void cancelConfirm(Context c, String pendingId) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(confirmNotificationId(pendingId));
    }

    public static final String ACTION_OVERDUE = "com.local.myrili.OVERDUE";

    private static PendingIntent overduePi(Context c) {
        Intent i = new Intent(c, OverdueReceiver.class);
        i.setAction(ACTION_OVERDUE);
        i.setData(android.net.Uri.parse("myrili://overdue"));
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(c, 999997, i, flags);
    }

    /** 每天 9:00 检查一次有没有逾期未完成的日程，有就提醒。 */
    public static void scheduleOverdue(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime at = LocalDateTime.of(now.toLocalDate(), LocalTime.of(9, 0));
        if (!at.isAfter(now)) at = at.plusDays(1);
        long ms = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, overduePi(c));
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, overduePi(c));
        }
    }

    public static int confirmNotificationId(String pendingId) {
        return 200000 + Math.abs(pendingId.hashCode()) % 500000;
    }

    /** 识别到日程但还没入库：弹一条带「添加 / 不要」的通知。 */
    public static void showConfirm(Context c, String pendingId, String title, String whenText,
                                   String raw, String source) {
        ensureChannel(c);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        int nid = confirmNotificationId(pendingId);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;

        Intent add = new Intent(c, ConfirmReceiver.class);
        add.setFlags(Intent.FLAG_RECEIVER_FOREGROUND);
        add.setAction(ConfirmReceiver.ACTION_CONFIRM);
        add.putExtra("id", pendingId);
        add.setData(android.net.Uri.parse("myrili://confirm/" + nid));

        Intent skip = new Intent(c, ConfirmReceiver.class);
        skip.setFlags(Intent.FLAG_RECEIVER_FOREGROUND);
        skip.setAction(ConfirmReceiver.ACTION_DISMISS);
        skip.putExtra("id", pendingId);
        skip.setData(android.net.Uri.parse("myrili://dismiss/" + nid));

        PendingIntent pa = PendingIntent.getBroadcast(c, nid * 2 + 1, add, flags);
        PendingIntent ps = PendingIntent.getBroadcast(c, nid * 2 + 2, skip, flags);

        Intent open = new Intent(c, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent po = PendingIntent.getActivity(c, 102, open, flags);

        android.graphics.drawable.Icon icon =
                android.graphics.drawable.Icon.createWithResource(c, R.drawable.ic_small);
        String full = raw == null || raw.length() == 0 ? title : raw;
        Notification n = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_small)
                .setContentTitle("识别到日程，等你确认")
                .setContentText(full)
                .setSubText(source == null || source.length() == 0 ? null : "来源：" + source)
                .setStyle(new Notification.BigTextStyle()
                        .bigText(full + "\n识别为：" + title + " · " + whenText))
                .addAction(new Notification.Action.Builder(icon, "添加", pa).build())
                .addAction(new Notification.Action.Builder(icon, "不要", ps).build())
                .setAutoCancel(true)
                .setContentIntent(po)
                .build();
        nm.notify(nid, n);
    }

    public static void show(Context c, String title, String when) {
        ensureChannel(c);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        Intent open = new Intent(c, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(c, 100, open, flags);

        Notification.Builder b = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_small)
                .setContentTitle(title)
                .setContentText(when)
                .setAutoCancel(true)
                .setContentIntent(pi);
        nm.notify((int) (System.currentTimeMillis() % 100000), b.build());
    }
}
