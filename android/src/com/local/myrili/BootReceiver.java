package com.local.myrili;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())
                || Intent.ACTION_TIME_CHANGED.equals(i.getAction())
                || Intent.ACTION_TIMEZONE_CHANGED.equals(i.getAction())) {
            Alarms.rescheduleAll(c);
            try {
                android.service.notification.NotificationListenerService.requestRebind(
                        new android.content.ComponentName(c, NotifyListener.class));
            } catch (Throwable ignored) {}
            Alarms.scheduleHeartbeat(c);
        }
    }
}
