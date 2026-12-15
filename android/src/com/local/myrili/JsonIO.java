package com.local.myrili;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** JSON 序列化：不依赖 Android，可以和磁盘/上下文彻底分开测试。 */
public final class JsonIO {

    public static class Snapshot {
        public final ArrayList<Model.Schedule> schedules = new ArrayList<Model.Schedule>();
        public final ArrayList<Model.Countdown> countdowns = new ArrayList<Model.Countdown>();
        public final ArrayList<Model.Goal> goals = new ArrayList<Model.Goal>();
        public final ArrayList<Model.Flash> flashes = new ArrayList<Model.Flash>();
    }

    private JsonIO() {}

    public static String toJson(List<Model.Schedule> schedules, List<Model.Countdown> countdowns,
                                List<Model.Goal> goals) {
        return toJson(schedules, countdowns, goals, new ArrayList<Model.Flash>());
    }

    public static String toJson(List<Model.Schedule> schedules, List<Model.Countdown> countdowns,
                                List<Model.Goal> goals, List<Model.Flash> flashes) {
        try {
            JSONObject root = new JSONObject();
            JSONArray sa = new JSONArray();
            for (Model.Schedule s : schedules) {
                JSONObject o = new JSONObject();
                o.put("id", s.id);
                o.put("title", s.title);
                o.put("repeat", s.repeat);
                o.put("date", s.date);
                o.put("start", s.start);
                o.put("end", s.end);
                o.put("remind", s.remind);
                JSONArray wd = new JSONArray();
                for (Integer w : s.weekdays) wd.put(w.intValue());
                o.put("weekdays", wd);
                JSONArray dn = new JSONArray();
                for (String d : s.done) dn.put(d);
                o.put("done", dn);
                o.put("doneDay", s.doneDay);
                sa.put(o);
            }
            root.put("schedules", sa);

            JSONArray ca = new JSONArray();
            for (Model.Countdown c : countdowns) {
                JSONObject o = new JSONObject();
                o.put("id", c.id);
                o.put("title", c.title);
                o.put("date", c.date);
                o.put("yearly", c.yearly);
                o.put("lunar", c.lunar);
                o.put("lunarMonth", c.lunarMonth);
                o.put("lunarDay", c.lunarDay);
                ca.put(o);
            }
            root.put("countdowns", ca);

            JSONArray ga = new JSONArray();
            for (Model.Goal g : goals) {
                JSONObject o = new JSONObject();
                o.put("id", g.id);
                o.put("title", g.title);
                o.put("target", g.target);
                o.put("current", g.current);
                o.put("unit", g.unit);
                ga.put(o);
            }
            root.put("goals", ga);

            JSONArray fa = new JSONArray();
            for (Model.Flash f : flashes) {
                JSONObject o = new JSONObject();
                o.put("id", f.id);
                o.put("text", f.text);
                o.put("at", f.at);
                fa.put(o);
            }
            root.put("flashes", fa);

            return root.toString();
        } catch (Exception e) {
            return "{}";
        }
    }

    public static boolean looksLikeBackup(String text) {
        try {
            JSONObject o = new JSONObject(text);
            return o.has("schedules") || o.has("countdowns") || o.has("goals") || o.has("flashes");
        } catch (Exception e) {
            return false;
        }
    }

    public static Snapshot parse(String text) throws Exception {
        Snapshot snap = new Snapshot();
        JSONObject root = new JSONObject(text);

        JSONArray sa = root.optJSONArray("schedules");
        if (sa != null) {
            for (int i = 0; i < sa.length(); i++) {
                JSONObject o = sa.getJSONObject(i);
                Model.Schedule s = new Model.Schedule();
                s.id = o.optString("id", "");
                s.title = o.optString("title", "");
                s.repeat = o.optString("repeat", "once");
                s.date = o.optString("date", "");
                s.start = o.optString("start", "09:00");
                s.end = o.optString("end", "10:00");
                s.remind = o.optBoolean("remind", true);
                JSONArray wd = o.optJSONArray("weekdays");
                if (wd != null) for (int j = 0; j < wd.length(); j++) s.weekdays.add(wd.getInt(j));
                JSONArray dn = o.optJSONArray("done");
                if (dn != null) for (int j = 0; j < dn.length(); j++) s.done.add(dn.getString(j));
                s.doneDay = o.optString("doneDay", "");
                snap.schedules.add(s);
            }
        }

        JSONArray ca = root.optJSONArray("countdowns");
        if (ca != null) {
            for (int i = 0; i < ca.length(); i++) {
                JSONObject o = ca.getJSONObject(i);
                Model.Countdown c = new Model.Countdown();
                c.id = o.optString("id", "");
                c.title = o.optString("title", "");
                c.date = o.optString("date", "");
                c.yearly = o.optBoolean("yearly", false);
                c.lunar = o.optBoolean("lunar", false);
                c.lunarMonth = o.optInt("lunarMonth", 1);
                c.lunarDay = o.optInt("lunarDay", 1);
                snap.countdowns.add(c);
            }
        }

        JSONArray ga = root.optJSONArray("goals");
        if (ga != null) {
            for (int i = 0; i < ga.length(); i++) {
                JSONObject o = ga.getJSONObject(i);
                Model.Goal g = new Model.Goal();
                g.id = o.optString("id", "");
                g.title = o.optString("title", "");
                g.target = o.optDouble("target", 100);
                g.current = o.optDouble("current", 0);
                g.unit = o.optString("unit", "");
                snap.goals.add(g);
            }
        }

        JSONArray fa = root.optJSONArray("flashes");
        if (fa != null) {
            for (int i = 0; i < fa.length(); i++) {
                JSONObject o = fa.optJSONObject(i);
                if (o == null) continue;
                Model.Flash f = new Model.Flash();
                f.id = o.optString("id", "");
                f.text = o.optString("text", "");
                f.at = o.optLong("at", 0L);
                snap.flashes.add(f);
            }
        }
        return snap;
    }
}
