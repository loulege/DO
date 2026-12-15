package com.local.myrili;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class DailyReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        try { Store.get(c).purgeCompletedOnce(java.time.LocalDate.now()); } catch (Throwable ignored) {}
        Alarms.rescheduleAll(c);
    }
}
