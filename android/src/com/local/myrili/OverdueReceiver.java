package com.local.myrili;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.time.LocalDate;
import java.util.ArrayList;

/** 每天上午 9:00 提醒：有哪些日程逾期了还没做。 */
public class OverdueReceiver extends BroadcastReceiver {

    public static final int NID = 300001;

    @Override
    public void onReceive(Context c, Intent i) {
        try {
            ArrayList<Model.Schedule> od = Housekeeping.overdue(Store.get(c).schedules, LocalDate.now());
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                if (od.isEmpty()) {
                    nm.cancel(NID);
                } else {
                    Alarms.ensureChannel(c);
                    Intent open = new Intent(c, MainActivity.class);
                    open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    int flags = PendingIntent.FLAG_UPDATE_CURRENT;
                    if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
                    PendingIntent pi = PendingIntent.getActivity(c, 101, open, flags);
                    StringBuilder sb = new StringBuilder();
                    int n = Math.min(2, od.size());
                    for (int k = 0; k < n; k++) {
                        if (k > 0) sb.append("、");
                        sb.append(od.get(k).title).append("（").append(Calc.mdCn(od.get(k).dateD())).append("）");
                    }
                    if (od.size() > n) sb.append(" 等 ").append(od.size()).append(" 件");
                    Notification notif = new Notification.Builder(c, Alarms.CHANNEL)
                            .setSmallIcon(R.drawable.ic_small)
                            .setContentTitle(od.size() + " 件日程已逾期")
                            .setContentText(sb.toString())
                            .setStyle(new Notification.BigTextStyle().bigText(sb.toString()))
                            .setAutoCancel(true)
                            .setContentIntent(pi)
                            .build();
                    nm.notify(NID, notif);
                }
            }
            Alarms.scheduleOverdue(c);
        } catch (Throwable ignored) {}
    }
}
