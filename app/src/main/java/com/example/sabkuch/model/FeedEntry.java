package com.example.sabkuch.model;

public class FeedEntry {
    public static final int TYPE_VIDEO = 0;
    public static final int TYPE_AD = 1;

    public final int type;
    public final VideoItem video;

    private FeedEntry(int type, VideoItem video) {
        this.type = type;
        this.video = video;
    }

    public static FeedEntry forVideo(VideoItem video) {
        return new FeedEntry(TYPE_VIDEO, video);
    }

    public static FeedEntry forAd() {
        return new FeedEntry(TYPE_AD, null);
    }
}
