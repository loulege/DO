package com.local.myrili;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 定时心跳：系统把监听进程杀掉后，靠这个把它叫醒并重新绑定监听。 */
public class WatchdogReceiver extends BroadcastReceiver {

    public static final String ACTION_HEARTBEAT = "com.local.myrili.HEARTBEAT";

    @Override
    public void onReceive(Context c, Intent i) {
        try {
            NotifyConfig.setHeartbeat(c, Calc.hm(java.time.LocalTime.now()));
            if (NotifyConfig.enabled(c) && NotifyConfig.granted(c)) {
                android.service.notification.NotificationListenerService.requestRebind(
                        new android.content.ComponentName(c, NotifyListener.class));
            }
        } catch (Throwable ignored) {}
        Alarms.scheduleHeartbeat(c);
    }
}
