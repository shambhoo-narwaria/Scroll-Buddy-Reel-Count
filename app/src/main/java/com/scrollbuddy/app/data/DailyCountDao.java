package com.scrollbuddy.app.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Transaction;

import java.util.List;

@Dao
public interface DailyCountDao {

    @Query("SELECT * FROM daily_counts WHERE date = :date LIMIT 1")
    LiveData<DailyCount> getTodayCount(String date);

    @Query("SELECT * FROM daily_counts WHERE date = :date LIMIT 1")
    DailyCount getTodayCountSync(String date);

    @Query("SELECT * FROM daily_counts ORDER BY date DESC LIMIT 7")
    LiveData<List<DailyCount>> getLast7Days();

    @Query("SELECT * FROM daily_counts ORDER BY date DESC LIMIT 30")
    LiveData<List<DailyCount>> getLast30Days();

    @Query("SELECT * FROM daily_counts ORDER BY date DESC")
    LiveData<List<DailyCount>> getHistoryForInsights();

    @Query("SELECT * FROM daily_counts ORDER BY date DESC LIMIT 30")
    List<DailyCount> getRecentDaysSync();

    @Query("DELETE FROM daily_counts WHERE date = :date")
    void resetDate(String date);

    @Query("DELETE FROM daily_counts")
    void deleteAll();

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insertIfAbsent(DailyCount dailyCount);

    @Query("UPDATE daily_counts SET instagramCount = instagramCount + 1 WHERE date = :date")
    void updateInstagramCount(String date);

    @Query("UPDATE daily_counts SET youtubeCount = youtubeCount + 1 WHERE date = :date")
    void updateYoutubeCount(String date);

    @Transaction
    default void incrementInstagram(String date) {
        insertIfAbsent(new DailyCount(date, 0, 0));
        updateInstagramCount(date);
    }

    @Transaction
    default void incrementYoutube(String date) {
        insertIfAbsent(new DailyCount(date, 0, 0));
        updateYoutubeCount(date);
    }
}
