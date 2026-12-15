package com.local.myrili;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 快照保留策略：只留最近 N 份，纯逻辑，可单测。 */
public final class SnapshotPolicy {

    private SnapshotPolicy() {}

    /** 文件名形如 snap-20261212-220815-123.json，字典序即时间先后。 */
    public static ArrayList<String> toDelete(List<String> names, int keep) {
        ArrayList<String> sorted = new ArrayList<String>(names);
        Collections.sort(sorted);
        ArrayList<String> out = new ArrayList<String>();
        int extra = sorted.size() - keep;
        for (int i = 0; i < extra; i++) out.add(sorted.get(i));
        return out;
    }

    public static String nameFor(java.time.LocalDateTime t) {
        String s = String.format(java.util.Locale.US, "%04d%02d%02d-%02d%02d%02d-%03d",
                t.getYear(), t.getMonthValue(), t.getDayOfMonth(),
                t.getHour(), t.getMinute(), t.getSecond(), t.getNano() / 1000000);
        return "snap-" + s + ".json";
    }

    /** 最多保留的快照份数：超过 10 份就删最旧的。 */
    public static final int KEEP = 10;
}
