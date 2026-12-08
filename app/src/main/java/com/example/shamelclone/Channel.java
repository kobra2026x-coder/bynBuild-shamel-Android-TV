package com.example.shamelclone;

/** One entry of a playlist (live channel, movie or episode). */
public class Channel {
    public static final int LIVE = 0, MOVIE = 1, SERIES = 2;

    public final String name, url, group;
    public final int type;

    public Channel(String name, String url, String group, int type) {
        this.name = name; this.url = url; this.group = group; this.type = type;
    }
}
