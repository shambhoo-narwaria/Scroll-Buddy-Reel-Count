package com.scrollbuddy.app.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "daily_counts")
public class DailyCount {

    @PrimaryKey
    @NonNull
    public String date;

    public int instagramCount;

    public int youtubeCount;

    public DailyCount(@NonNull String date, int instagramCount, int youtubeCount) {
        this.date = date;
        this.instagramCount = instagramCount;
        this.youtubeCount = youtubeCount;
    }

    public int getTotalCount() {
        return instagramCount + youtubeCount;
    }
}
