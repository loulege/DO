package com.local.myrili;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.provider.Telephony;

/** 通知识别的开关与授权状态。 */
public final class NotifyConfig {

    private static final String PREF = "notify";

    private NotifyConfig() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static boolean enabled(Context c) { return sp(c).getBoolean("enabled", false); }
    public static void setEnabled(Context c, boolean v) { sp(c).edit().putBoolean("enabled", v).apply(); }

    public static boolean wechat(Context c) { return sp(c).getBoolean("wechat", true); }
    public static void setWechat(Context c, boolean v) { sp(c).edit().putBoolean("wechat", v).apply(); }

    public static boolean needConfirm(Context c) { return sp(c).getBoolean("confirm", true); }
    public static void setNeedConfirm(Context c, boolean v) { sp(c).edit().putBoolean("confirm", v).apply(); }

    public static boolean sms(Context c) { return sp(c).getBoolean("sms", true); }
    public static void setSms(Context c, boolean v) { sp(c).edit().putBoolean("sms", v).apply(); }

    /** 现在这台手机的默认短信应用；拿不到就返回 null。 */
    public static String smsPkg(Context c) {
        try {
            return Telephony.Sms.getDefaultSmsPackage(c);
        } catch (Throwable t) {
            return null;
        }
    }

    /** 监听服务有没有连上系统。 */
    public static void setConnected(Context c, String v) { sp(c).edit().putString("connected", v).apply(); }
    public static String connected(Context c) { return sp(c).getString("connected", ""); }

    /** 心跳：App 进程最近一次活着的时间。 */
    public static void setHeartbeat(Context c, String v) { sp(c).edit().putString("beat", v).apply(); }
    public static String heartbeat(Context c) { return sp(c).getString("beat", ""); }

    public static void setConnectedAt(Context c, long ms) { sp(c).edit().putLong("connAt", ms).apply(); }
    public static long connectedAt(Context c) { return sp(c).getLong("connAt", 0); }

    /** 微信最近一次通知的时间；空表示从没收到过微信通知。 */
    public static void setWechatSeen(Context c, String v) { sp(c).edit().putString("wxSeen", v).apply(); }
    public static String wechatSeen(Context c) { return sp(c).getString("wxSeen", ""); }

    /** 其它 App 最近一次通知（只记包名和时间），用来证明监听本身是通的。 */
    public static void setOtherSeen(Context c, String v) { sp(c).edit().putString("otherSeen", v).apply(); }
    public static String otherSeen(Context c) { return sp(c).getString("otherSeen", ""); }

    /** 最近收到的任意通知（只记来源和时间，不记内容），用来判断系统到底有没有把通知给我们。 */
    public static void setLastAny(Context c, String v) { sp(c).edit().putString("lastAny", v).apply(); }
    public static String lastAny(Context c) { return sp(c).getString("lastAny", ""); }

    /** 记下最近一次读到的通知，用来判断权限到底通没通。 */
    public static void setLastSeen(Context c, String s) {
        sp(c).edit().putString("lastSeen", s).apply();
    }

    public static String lastSeen(Context c) {
        return sp(c).getString("lastSeen", "");
    }

    /** 系统里是否已授予「通知使用权」。 */
    public static boolean granted(Context c) {
        try {
            String flat = Settings.Secure.getString(c.getContentResolver(),
                    "enabled_notification_listeners");
            if (flat == null) return false;
            return flat.contains(c.getPackageName());
        } catch (Throwable t) {
            return false;
        }
    }

    public static void openSettings(Context c) {
        try {
            Intent i = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Throwable ignored) {}
    }
}
