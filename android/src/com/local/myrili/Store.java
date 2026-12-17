package com.local.myrili;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** 全部数据存在本机私有的 day.json，改完立即落盘并自动留备份。 */
public class Store {

    private static Store inst;

    private final Context ctx;
    private final File dataFile;
    private final File autoDir;

    public final ArrayList<Model.Schedule> schedules = new ArrayList<Model.Schedule>();
    public final ArrayList<Model.Countdown> countdowns = new ArrayList<Model.Countdown>();
    public final ArrayList<Model.Goal> goals = new ArrayList<Model.Goal>();
    public final ArrayList<Model.Flash> flashes = new ArrayList<Model.Flash>();

    public static synchronized Store get(Context c) {
        if (inst == null) {
            inst = new Store(c.getApplicationContext());
            inst.load();
        }
        return inst;
    }

    private Store(Context c) {
        ctx = c;
        dataFile = new File(c.getFilesDir(), "day.json");
        autoDir = new File(c.getFilesDir(), "autobak");
    }

    public static String uid() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    public File dataFile() { return dataFile; }

    public File autoDir() { return autoDir; }

    // ---------------- 读写 ----------------

    private void load() {
        try {
            if (!dataFile.exists()) return;
            String text = readAll(dataFile);
            JsonIO.Snapshot snap = JsonIO.parse(text);
            schedules.clear();
            countdowns.clear();
            goals.clear();
            flashes.clear();
            for (Model.Schedule s : snap.schedules) {
                if (s.id == null || s.id.length() == 0) s.id = uid();
                schedules.add(s);
            }
            for (Model.Countdown c : snap.countdowns) {
                if (c.id == null || c.id.length() == 0) c.id = uid();
                countdowns.add(c);
            }
            for (Model.Goal g : snap.goals) {
                if (g.id == null || g.id.length() == 0) g.id = uid();
                goals.add(g);
            }
            for (Model.Flash f : snap.flashes) {
                if (f.id == null || f.id.length() == 0) f.id = uid();
                flashes.add(f);
            }
        } catch (Exception e) {
            try { dataFile.renameTo(new File(dataFile.getParentFile(), "day.broken.json")); } catch (Exception ignored) {}
            schedules.clear();
            countdowns.clear();
            goals.clear();
            flashes.clear();
        }
    }

    private static String readAll(File f) throws IOException {
        FileInputStream in = new FileInputStream(f);
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            in.close();
        }
    }

    public String toJson() {
        return JsonIO.toJson(schedules, countdowns, goals, flashes);
    }

    /** 已完成的「只这一次」日程完成后第二天自动删除；每周旧打勾顺手清掉。 */
    public synchronized boolean purgeCompletedOnce(LocalDate today) {
        if (Housekeeping.cleanup(schedules, today)) {
            save();
            return true;
        }
        return false;
    }

    public synchronized void save() {
        try {
            String json = toJson();
            File tmp = new File(ctx.getFilesDir(), "day.tmp");
            FileOutputStream fo = new FileOutputStream(tmp);
            try {
                fo.write(json.getBytes(StandardCharsets.UTF_8));
                fo.getFD().sync();
            } finally {
                fo.close();
            }
            if (dataFile.exists()) dataFile.delete();
            tmp.renameTo(dataFile);
            writeAutoBackup(json);
        } catch (Exception e) {
            // 落盘失败也不让界面崩
        }
    }

    /** 每次改动都留一份快照，只保留最近 KEEP 份。 */
    private void writeAutoBackup(String json) {
        try {
            if (!autoDir.exists()) autoDir.mkdirs();
            String name = SnapshotPolicy.nameFor(java.time.LocalDateTime.now());
            File f = new File(autoDir, name);
            FileOutputStream fo = new FileOutputStream(f);
            try {
                fo.write(json.getBytes(StandardCharsets.UTF_8));
            } finally {
                fo.close();
            }
            File[] all = autoDir.listFiles();
            if (all != null) {
                ArrayList<String> names = new ArrayList<String>();
                for (File x : all) names.add(x.getName());
                for (String del : SnapshotPolicy.toDelete(names, SnapshotPolicy.KEEP)) {
                    new File(autoDir, del).delete();
                }
            }
        } catch (Exception ignored) {}
    }

    public int snapshotCount() {
        File[] all = autoDir.listFiles();
        return all == null ? 0 : all.length;
    }

    /** 最新一份快照的内容，没有就返回 null。 */
    public String recoverBackup() {
        try {
            File[] all = autoDir.listFiles();
            if (all == null || all.length == 0) return null;
            Arrays.sort(all, new Comparator<File>() {
                public int compare(File a, File b) { return b.getName().compareTo(a.getName()); }
            });
            return readAll(all[0]);
        } catch (Exception e) {
            return null;
        }
    }

    public void importJson(String text) throws Exception {
        if (!JsonIO.looksLikeBackup(text)) {
            throw new IllegalArgumentException("这个文件不像是本 App 的备份");
        }
        JsonIO.Snapshot snap = JsonIO.parse(text);
        File before = new File(ctx.getFilesDir(), "before-import.json");
        try {
            FileOutputStream fo = new FileOutputStream(before);
            fo.write(toJson().getBytes(StandardCharsets.UTF_8));
            fo.close();
        } catch (Exception ignored) {}
        schedules.clear();
        countdowns.clear();
        goals.clear();
        flashes.clear();
        for (Model.Schedule s : snap.schedules) {
            if (s.id == null || s.id.length() == 0) s.id = uid();
            schedules.add(s);
        }
        for (Model.Countdown c : snap.countdowns) {
            if (c.id == null || c.id.length() == 0) c.id = uid();
            countdowns.add(c);
        }
        for (Model.Goal g : snap.goals) {
            if (g.id == null || g.id.length() == 0) g.id = uid();
            goals.add(g);
        }
        for (Model.Flash f : snap.flashes) {
            if (f.id == null || f.id.length() == 0) f.id = uid();
            flashes.add(f);
        }
        save();
    }

    // ---------------- 业务小工具 ----------------

    public ArrayList<Model.Schedule> todays(LocalDate d) {
        return Model.todays(schedules, d);
    }

    public Model.Schedule findSchedule(String id) {
        for (Model.Schedule s : schedules) if (s.id.equals(id)) return s;
        return null;
    }

    public Model.Countdown findCountdown(String id) {
        for (Model.Countdown c : countdowns) if (c.id.equals(id)) return c;
        return null;
    }

    public Model.Goal findGoal(String id) {
        for (Model.Goal g : goals) if (g.id.equals(id)) return g;
        return null;
    }
}
