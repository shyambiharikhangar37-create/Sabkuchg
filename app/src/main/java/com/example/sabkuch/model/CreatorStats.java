package com.example.sabkuch.model;

public class CreatorStats {
    public static final int TARGET_FOLLOWERS = 2000;
    public static final int TARGET_VIEWS = 1000000;
    public static final int TARGET_WATCHTIME = 1500;
    public static final int FOUNDING_CREATOR_LIMIT = 50;

    public final String userName;
    public final int followers;
    public final int views;
    public final int watchtime;
    public final int foundingNumber;
    public final String payoutStatus;
    public final String claimedAt;

    public CreatorStats(
            String userName,
            int followers,
            int views,
            int watchtime,
            int foundingNumber,
            String payoutStatus,
            String claimedAt
    ) {
        this.userName = userName;
        this.followers = followers;
        this.views = views;
        this.watchtime = watchtime;
        this.foundingNumber = foundingNumber;
        this.payoutStatus = payoutStatus;
        this.claimedAt = claimedAt;
    }
}
