package com.local.myrili;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 通知栏里的「添加 / 不要」。 */
public class ConfirmReceiver extends BroadcastReceiver {

    public static final String ACTION_CONFIRM = "com.local.myrili.CONFIRM";
    public static final String ACTION_DISMISS = "com.local.myrili.DISMISS";

    @Override
    public void onReceive(Context c, Intent i) {
        String id = i.getStringExtra("id");
        if (id == null) return;
        // 先把通知撤掉，界面立刻有反馈
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(Alarms.confirmNotificationId(id));

        final boolean confirm = ACTION_CONFIRM.equals(i.getAction());
        final String pid = id;
        final Context app = c.getApplicationContext();
        // 写盘/重排闹钟放到后台线程，别堵住广播，点起来才跟手
        final PendingResult pr = goAsync();
        new Thread(new Runnable() {
            public void run() {
                try {
                    if (confirm) {
                        boolean ok = Pending.confirm(app, pid);
                        Alarms.show(app, ok ? "已加入日程" : "已有相同日程，没有重复添加", "");
                    } else {
                        Pending.dismiss(app, pid);
                    }
                } catch (Throwable ignored) {
                } finally {
                    try { pr.finish(); } catch (Throwable ignored) {}
                }
            }
        }, "do-confirm").start();
    }
}
