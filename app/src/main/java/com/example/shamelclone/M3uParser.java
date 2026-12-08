package com.example.shamelclone;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Minimal, tolerant M3U / M3U8 playlist parser. */
public final class M3uParser {
    private static final Pattern ATTR = Pattern.compile("([A-Za-z0-9_-]+)=\"([^\"]*)\"");
    private static final String[] MOVIE_WORDS = {"movie", "film", "vod", "cinema", "أفلام", "فيلم", "افلام"};
    private static final String[] SERIES_WORDS = {"series", "serie", "show", "episode", "مسلسل", "مسلسلات", "حلقات"};

    private M3uParser() {}

    public static List<Channel> parse(BufferedReader reader) throws IOException {
        List<Channel> out = new ArrayList<>();
        String name = null, group = "";
        String line;
        boolean first = true;
        while ((line = reader.readLine()) != null) {
            line = line.trim();
            if (first) { line = line.replace("﻿", ""); first = false; }
            if (line.isEmpty()) continue;
            if (line.startsWith("#EXTINF")) {
                group = "";
                Matcher m = ATTR.matcher(line);
                while (m.find()) {
                    if (m.group(1).equalsIgnoreCase("group-title")) group = m.group(2).trim();
                }
                int comma = line.lastIndexOf(',');
                name = comma >= 0 && comma < line.length() - 1 ? line.substring(comma + 1).trim() : null;
            } else if (line.startsWith("#EXTGRP:")) {
                if (group.isEmpty()) group = line.substring(8).trim();
            } else if (line.startsWith("#")) {
                // other directives are ignored
            } else if (line.contains("://")) {
                String title = (name == null || name.isEmpty()) ? line : name;
                out.add(new Channel(title, line, group, classify(group, line)));
                name = null; group = "";
            }
        }
        return out;
    }

    static int classify(String group, String url) {
        String g = group.toLowerCase(Locale.ROOT);
        String u = url.toLowerCase(Locale.ROOT);
        if (u.contains("/series/") || containsAny(g, SERIES_WORDS)) return Channel.SERIES;
        if (u.contains("/movie/") || containsAny(g, MOVIE_WORDS)
                || u.endsWith(".mp4") || u.endsWith(".mkv") || u.endsWith(".avi")) return Channel.MOVIE;
        return Channel.LIVE;
    }

    private static boolean containsAny(String text, String[] words) {
        for (String w : words) if (text.contains(w)) return true;
        return false;
    }
}
