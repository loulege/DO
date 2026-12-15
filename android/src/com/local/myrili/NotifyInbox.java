package com.local.myrili;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;

/** 把一条通知里的各种文本整理成「候选日程」，纯逻辑，可单测。 */
public final class NotifyInbox {

    public static class Candidate {
        public String raw = "";
        public String content = "";
        public TextParser.Draft draft;
    }

    private NotifyInbox() {}

    public static ArrayList<Candidate> extract(ArrayList<String> rawLines, LocalDate today, LocalTime now) {
        ArrayList<Candidate> out = new ArrayList<Candidate>();
        if (rawLines == null) return out;

        ArrayList<String> seen = new ArrayList<String>();
        for (String line : rawLines) {
            String content = NotifyIngest.stripPrefix(line);
            if (content == null) continue;
            content = content.trim();
            if (content.length() < 3) continue;
            if (seen.contains(content)) continue;   // 同一条通知里重复的行只算一次
            seen.add(content);

            TextParser.Draft d = TextParser.parse(content, today, now);
            if (d == null) continue;
            if (!d.hasDate && !d.timeFromText) continue;

            Candidate c = new Candidate();
            c.raw = line == null ? "" : line;
            c.content = content;
            c.draft = d;
            out.add(c);
        }
        return out;
    }
}
