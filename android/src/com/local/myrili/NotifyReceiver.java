package com.local.myrili;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class NotifyReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        String title = i.getStringExtra("title");
        String when = i.getStringExtra("when");
        if (title == null || title.length() == 0) title = "日程提醒";
        if (when == null) when = "";
        try {
            if (Build.VERSION.SDK_INT < 33 || c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                    == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                Alarms.show(c, title, when);
            }
        } catch (Exception ignored) {}
        Alarms.rescheduleAll(c);
    }
}
