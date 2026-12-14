package com.local.myrili.tests;

import com.local.myrili.SnapshotPolicy;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;

public class SnapshotTest {

    private static int passed = 0;
    private static final ArrayList<String> failures = new ArrayList<String>();

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else failures.add(name);
    }

    public static void main(String[] args) {
        // 文件名按字典序 = 时间序
        ArrayList<String> names = new ArrayList<String>();
        for (int i = 1; i <= 25; i++) {
            names.add(String.format("snap-20261212-%02d%02d%02d-000.json", i / 60, i % 60, 0));
        }
        ArrayList<String> del = SnapshotPolicy.toDelete(names, 20);
        check("25 份留 20 份，删 5 份", del.size() == 5);
        check("删的是最旧的 5 份", del.contains(names.get(0)) && del.contains(names.get(4)));
        check("最新的一份不会被删", !del.contains(names.get(24)));

        check("不足上限不删", SnapshotPolicy.toDelete(
                new ArrayList<String>(Arrays.asList("snap-a.json", "snap-b.json")), 20).isEmpty());
        check("正好等于上限不删", SnapshotPolicy.toDelete(
                new ArrayList<String>(Arrays.asList("snap-a.json")), 1).isEmpty());
        check("空列表不崩", SnapshotPolicy.toDelete(new ArrayList<String>(), 20).isEmpty());

        // 时间顺序：先比日期再比时分秒
        ArrayList<String> mix = new ArrayList<String>(Arrays.asList(
                "snap-20261213-000000-000.json",
                "snap-20261212-235959-999.json",
                "snap-20261212-000000-000.json"));
        ArrayList<String> delMix = SnapshotPolicy.toDelete(mix, 2);
        check("跨天排序正确，删最早的一天", delMix.size() == 1
                && delMix.get(0).equals("snap-20261212-000000-000.json"));

        check("文件名带毫秒且可排序",
                SnapshotPolicy.nameFor(LocalDateTime.of(2026, 12, 12, 22, 8, 15, 123000000))
                        .equals("snap-20261212-220815-123.json"));
        check("文件名补零",
                SnapshotPolicy.nameFor(LocalDateTime.of(2026, 1, 2, 3, 4, 5, 6000000))
                        .equals("snap-20260102-030405-006.json"));
        check("文件名连续递增", SnapshotPolicy.nameFor(LocalDateTime.of(2026, 12, 12, 22, 8, 15, 123000000))
                .compareTo(SnapshotPolicy.nameFor(LocalDateTime.of(2026, 12, 12, 22, 8, 15, 124000000))) < 0);

        System.out.println("通过 " + passed + " 项，失败 " + failures.size() + " 项");
        for (String f : failures) System.out.println("  ✗ " + f);
        if (!failures.isEmpty()) System.exit(1);
        System.out.println("全部通过");
    }
}
