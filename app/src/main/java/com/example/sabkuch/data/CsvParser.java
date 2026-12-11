package com.example.sabkuch.data;

import com.example.sabkuch.model.VideoItem;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class CsvParser {
    private CsvParser() {
    }

    public static List<String> parseCSVLine(String line) {
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            char nextChar = (i + 1 < line.length()) ? line.charAt(i + 1) : '\0';

            if (ch == '"') {
                if (inQuotes && nextChar == '"') {
                    current.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (ch == ',' && !inQuotes) {
                result.add(current.toString());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        result.add(current.toString());
        return result;
    }

    public static List<VideoItem> parseCSV(String csvText) {
        List<VideoItem> result = new ArrayList<>();
        if (csvText == null || csvText.isEmpty()) {
            return result;
        }
        if (csvText.charAt(0) == '\uFEFF') {
            csvText = csvText.substring(1);
        }

        String[] rawLines = csvText.split("\\r?\\n");
        List<String> lines = new ArrayList<>();
        for (String line : rawLines) {
            if (!line.trim().isEmpty()) {
                lines.add(line);
            }
        }
        if (lines.size() < 2) {
            return result;
        }

        List<String> headers = parseCSVLine(lines.get(0));
        for (int i = 1; i < lines.size(); i++) {
            List<String> values = parseCSVLine(lines.get(i));
            if (values.size() < headers.size()) {
                continue;
            }
            Map<String, String> row = new HashMap<>();
            for (int h = 0; h < headers.size(); h++) {
                String header = headers.get(h).trim();
                String val = h < values.size() ? values.get(h).trim() : "";
                row.put(header, val);
            }

            String idStr = row.get("id");
            if (idStr != null && !idStr.isEmpty()) {
                long id;
                try {
                    id = Long.parseLong(idStr);
                } catch (NumberFormatException e) {
                    id = i;
                }
                String title = nonEmptyOr(row.get("title"), "अज्ञात शीर्षक");
                String desc = nonEmptyOr(row.get("desc"), "विवरण उपलब्ध नहीं");
                String category = nonEmptyOr(row.get("category"), "all");
                String youtubeId = nonEmptyOr(row.get("youtubeId"), "");
                String ratio = row.get("aspectRatio");
                String aspectRatio = (ratio != null && "9:16".equals(ratio.trim())) ? "9:16" : "16:9";

                result.add(new VideoItem(id, title, desc, category, youtubeId, aspectRatio));
            }
        }
        return result;
    }

    private static String nonEmptyOr(String val, String fallback) {
        return (val != null && !val.trim().isEmpty()) ? val.trim() : fallback;
    }
}
