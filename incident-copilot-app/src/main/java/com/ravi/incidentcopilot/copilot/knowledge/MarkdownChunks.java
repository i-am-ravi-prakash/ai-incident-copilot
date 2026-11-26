package com.ravi.incidentcopilot.copilot.knowledge;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

final class MarkdownChunks {
    private static final Pattern HEADING = Pattern.compile("(?m)^#{1,6} +([^\\r\\n]+)");
    private static final int LENGTH = 1400;
    private static final int OVERLAP = 200;

    private MarkdownChunks() {}

    record Chunk(int index, String heading, int start, int end, String text) {}

    static List<Chunk> split(String content, String title) {
        var chunks = new ArrayList<Chunk>();
        var headings = HEADING.matcher(content);
        int start = 0;
        String heading = title;
        while (headings.find()) {
            add(chunks, content, heading, start, headings.start());
            start = headings.start();
            heading = headings.group(1).strip();
        }
        add(chunks, content, heading, start, content.length());
        return List.copyOf(chunks);
    }

    private static void add(List<Chunk> chunks, String source, String heading, int start, int sectionEnd) {
        while (start < sectionEnd) {
            int end = Math.min(sectionEnd, start + LENGTH);
            if (end < sectionEnd && Character.isHighSurrogate(source.charAt(end - 1))) {
                end--;
            }
            String text = source.substring(start, end);
            if (!text.isBlank()) {
                chunks.add(new Chunk(chunks.size(), heading, start, end, text));
            }
            if (end == sectionEnd) {
                return;
            }
            start = end - OVERLAP;
            if (Character.isLowSurrogate(source.charAt(start))) {
                start++;
            }
        }
    }
}
