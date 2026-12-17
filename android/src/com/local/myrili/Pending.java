package com.local.myrili;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

/** 识别出来、但还没经用户确认的日程。 */
public final class Pending {

    public static class Item {
        public String id = "";
        public String title = "";
        public String date = "";
        public String start = "09:00";
        public String end = "10:00";
        public String repeat = "once";
        public ArrayList<Integer> weekdays = new ArrayList<Integer>();
        /** 通知原文（完整消息） */
        public String raw = "";
        /** 来源，如「微信 · 张三」 */
        public String source = "";
    }

    private static final String PREF = "notify";
    private static final String KEY = "pending";

    private Pending() {}

    private static String read(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, "[]");
    }

    private static void write(Context c, String s) {
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY, s).apply();
    }

    public static synchronized ArrayList<Item> list(Context c) {
        ArrayList<Item> out = new ArrayList<Item>();
        try {
            JSONArray arr = new JSONArray(read(c));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Item it = new Item();
                it.id = o.optString("id", "");
                it.title = o.optString("title", "");
                it.date = o.optString("date", "");
                it.start = o.optString("start", "09:00");
                it.end = o.optString("end", "10:00");
                it.repeat = o.optString("repeat", "once");
                JSONArray wd = o.optJSONArray("weekdays");
                if (wd != null) for (int j = 0; j < wd.length(); j++) it.weekdays.add(wd.getInt(j));
                it.raw = o.optString("raw", "");
                it.source = o.optString("source", "");
                out.add(it);
            }
        } catch (Exception ignored) {}
        return out;
    }

    /** 最多留这么多条待确认，防止无限堆积。 */
    private static final int MAX_PENDING = 20;

    /**
     * 加入待确认。不做「软件内去重」——同一条消息再发一次也照样新建一条，
     * 是否重复只看日程表（由调用方判断）。
     */
    public static synchronized String add(Context c, Item it) {
        try {
            ArrayList<Item> all = list(c);
            while (all.size() >= MAX_PENDING) all.remove(0);
            all.add(it);
            JSONArray arr = new JSONArray();
            for (Item x : all) {
                JSONObject o = new JSONObject();
                o.put("id", x.id);
                o.put("title", x.title);
                o.put("date", x.date);
                o.put("start", x.start);
                o.put("end", x.end);
                o.put("repeat", x.repeat);
                JSONArray wd = new JSONArray();
                for (Integer d : x.weekdays) wd.put(d.intValue());
                o.put("weekdays", wd);
                o.put("raw", x.raw);
                o.put("source", x.source);
                arr.put(o);
            }
            write(c, arr.toString());
        } catch (Exception ignored) {}
        return it.id;
    }

    public static synchronized void remove(Context c, String id) {
        try {
            ArrayList<Item> all = list(c);
            JSONArray arr = new JSONArray();
            for (Item x : all) {
                if (x.id.equals(id)) continue;
                JSONObject o = new JSONObject();
                o.put("id", x.id);
                o.put("title", x.title);
                o.put("date", x.date);
                o.put("start", x.start);
                o.put("end", x.end);
                o.put("repeat", x.repeat);
                JSONArray wd = new JSONArray();
                for (Integer d : x.weekdays) wd.put(d.intValue());
                o.put("weekdays", wd);
                o.put("raw", x.raw);
                o.put("source", x.source);
                arr.put(o);
            }
            write(c, arr.toString());
        } catch (Exception ignored) {}
    }

    public static synchronized Item get(Context c, String id) {
        for (Item x : list(c)) if (x.id.equals(id)) return x;
        return null;
    }

    public static synchronized int count(Context c) { return list(c).size(); }

    /** 用户点了「添加」：真正写进日程。已经有一样的就不写。 */
    public static synchronized boolean confirm(Context c, String id) {
        Item it = get(c, id);
        if (it == null) return false;
        Model.Schedule s = new Model.Schedule();
        s.id = it.id.length() == 0 ? Store.uid() : it.id;
        s.title = it.title;
        s.repeat = it.repeat;
        s.date = it.date;
        s.start = it.start;
        s.end = it.end;
        s.remind = true;
        s.weekdays.addAll(it.weekdays);

        Store st = Store.get(c);
        boolean ok = Duplicates.find(st.schedules, s, null) == null;
        if (ok) {
            st.schedules.add(s);
            st.save();
            Alarms.rescheduleAll(c);
        }
        remove(c, id);
        return ok;
    }

    public static void dismiss(Context c, String id) { remove(c, id); }
}
