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
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(Alarms.confirmNotificationId(id));

        if (ACTION_CONFIRM.equals(i.getAction())) {
            boolean ok = Pending.confirm(c, id);
            Alarms.show(c, ok ? "已加入日程" : "已有相同日程，没有重复添加", "");
        } else {
            Pending.dismiss(c, id);
        }
    }
}
