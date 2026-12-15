package com.local.myrili;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 最近几条通知识别的处理结果，只存结果摘要，最多 3 条。 */
public final class NotifyLog {

    private static final String PREF = "notify";
    private static final String KEY = "decisions";
    public static final int KEEP = 3;

    private NotifyLog() {}

    public static synchronized void add(Context c, String result, String content) {
        String snippet = content == null ? "" : content.trim();
        if (snippet.length() > 14) snippet = snippet.substring(0, 14) + "…";
        String time = new SimpleDateFormat("HH:mm", Locale.US).format(new Date());
        String line = time + " 「" + snippet + "」→ " + result;

        SharedPreferences sp = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        String old = sp.getString(KEY, "");
        sp.edit().putString(KEY, TextLines.keepNewest(old, line, KEEP)).apply();
    }

    public static String[] recent(Context c) {
        String old = c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, "");
        if (old.length() == 0) return new String[0];
        String[] all = old.split("\n");
        if (all.length <= KEEP) return all;
        String[] out = new String[KEEP];
        System.arraycopy(all, 0, out, 0, KEEP);
        return out;
    }
}
