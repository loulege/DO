package com.local.myrili;

/** 多行文本只保留最近 N 行的纯逻辑，方便单测。 */
public final class TextLines {

    private TextLines() {}

    /**
     * 在最前面插入一行，整体最多保留 max 行。
     * @param existing 已有的多行文本（可空）
     * @param newLine  新的一行
     * @param max      最多保留的行数
     */
    public static String keepNewest(String existing, String newLine, int max) {
        StringBuilder sb = new StringBuilder(newLine == null ? "" : newLine);
        if (max <= 0) return "";
        int kept = 1;
        if (existing != null && existing.length() > 0) {
            for (String line : existing.split("\n")) {
                if (line.trim().length() == 0) continue;
                if (kept >= max) break;
                sb.append('\n').append(line);
                kept++;
            }
        }
        return sb.toString();
    }
}
