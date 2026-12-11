package com.example.sabkuch.model;

public class CommentItem {
    public final String name;
    public final String text;
    public final long time;

    public CommentItem(String name, String text, long time) {
        this.name = name;
        this.text = text;
        this.time = time;
    }
}
