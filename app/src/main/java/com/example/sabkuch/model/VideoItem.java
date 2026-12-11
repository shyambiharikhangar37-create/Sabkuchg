package com.example.sabkuch.model;

public class VideoItem {
    public final long id;
    public final String title;
    public final String desc;
    public final String category;
    public final String youtubeId;
    public final String aspectRatio;

    public VideoItem(long id, String title, String desc, String category, String youtubeId, String aspectRatio) {
        this.id = id;
        this.title = title;
        this.desc = desc;
        this.category = category;
        this.youtubeId = youtubeId;
        this.aspectRatio = "9:16".equals(aspectRatio) ? "9:16" : "16:9";
    }

    public boolean isPortrait() {
        return "9:16".equals(aspectRatio);
    }
}
