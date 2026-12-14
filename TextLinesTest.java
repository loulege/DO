package com.local.myrili.tests;

import com.local.myrili.SnapshotPolicy;
import com.local.myrili.TextLines;

import java.util.ArrayList;

public class TextLinesTest {

    private static int passed = 0;
    private static final ArrayList<String> failures = new ArrayList<String>();

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else failures.add(name);
    }

    private static void eq(String name, String expect, String actual) {
        check(name + "（期望 " + expect.replace("\n", "/") + "，实际 " + actual.replace("\n", "/") + "）",
                expect.equals(actual));
    }

    public static void main(String[] args) {
        eq("空历史只留新行", "a", TextLines.keepNewest("", "a", 3));
        eq("null 历史只留新行", "x", TextLines.keepNewest(null, "x", 3));
        eq("超过上限删最旧", "d\na\nb", TextLines.keepNewest("a\nb\nc", "d", 3));
        eq("未超上限全保留", "b\na", TextLines.keepNewest("a", "b", 3));
        eq("上限 1 只留最新", "n", TextLines.keepNewest("a\nb", "n", 1));
        eq("上限 0 返回空", "", TextLines.keepNewest("a", "b", 0));
        eq("空行被跳过", "b\na", TextLines.keepNewest("a\n\n", "b", 3));

        check("备份只留 10 份", SnapshotPolicy.KEEP == 10);

        System.out.println("通过 " + passed + " 项，失败 " + failures.size() + " 项");
        for (String f : failures) System.out.println("  ✗ " + f);
        if (!failures.isEmpty()) System.exit(1);
        System.out.println("全部通过");
    }
}
