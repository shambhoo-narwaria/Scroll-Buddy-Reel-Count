package com.scrollbuddy.app.utils;

import com.scrollbuddy.app.data.DailyCount;

import java.time.LocalDate;
import java.time.DayOfWeek;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

/** Descriptive measures for completed calendar days. An absent row is unknown. */
public final class HistoryPatterns {
    private HistoryPatterns() {}

    public static final class Pattern {
        public int days, belowLimit, instagram, youtube, timedDays;
        public long watchSeconds;
        public double median, lowerQuartile, upperQuartile, average;
    }

    private static Map<LocalDate, DailyCount> index(List<DailyCount> rows) {
        Map<LocalDate, DailyCount> result = new HashMap<>();
        if (rows != null) for (DailyCount row : rows) {
            if (row == null || row.date == null) continue;
            try { result.put(LocalDate.parse(row.date), row); }
            catch (DateTimeParseException ignored) { }
        }
        return result;
    }

    /** Linear interpolation between sorted observations (R type 7). */
    private static double quantile(List<Integer> sorted, double p) {
        if (sorted.isEmpty()) return 0;
        double position = (sorted.size() - 1) * p;
        int lower = (int) position;
        int upper = Math.min(lower + 1, sorted.size() - 1);
        return sorted.get(lower) + (position - lower) * (sorted.get(upper) - sorted.get(lower));
    }

    public static Pattern recent(List<DailyCount> rows, LocalDate today, int limit,
                                 ToIntFunction<String> watchSeconds) {
        Map<LocalDate, DailyCount> indexed = index(rows);
        Pattern result = new Pattern();
        List<Integer> totals = new ArrayList<>();
        long sum = 0;
        for (int i = 1; i <= 7; i++) {
            LocalDate date = today.minusDays(i);
            DailyCount row = indexed.get(date);
            if (row == null) continue;
            int ig = Math.max(0, row.instagramCount), yt = Math.max(0, row.youtubeCount);
            int total = ig + yt;
            totals.add(total);
            sum += total;
            result.instagram += ig;
            result.youtube += yt;
            if (limit > 0 && total < limit) result.belowLimit++;
            int seconds = watchSeconds == null ? 0 : watchSeconds.applyAsInt(date.toString());
            if (seconds > 0) { result.timedDays++; result.watchSeconds += seconds; }
        }
        Collections.sort(totals);
        result.days = totals.size();
        if (result.days > 0) result.average = (double) sum / result.days;
        result.median = quantile(totals, .5);
        result.lowerQuartile = quantile(totals, .25);
        result.upperQuartile = quantile(totals, .75);
        return result;
    }

    public static final class ExperimentResult {
        public int elapsedDays, recordedDays, atOrBelowTarget;
        public double average;
        public boolean finished;
    }

    public static final class WeekPattern {
        public int weekdayDays, weekendDays;
        public double weekdayAverage, weekendAverage;
        public boolean comparable() { return weekdayDays >= 3 && weekendDays >= 3; }
    }

    /** Compare recorded weekdays and weekends over four completed weeks. */
    public static WeekPattern weekdays(List<DailyCount> rows, LocalDate today) {
        Map<LocalDate, DailyCount> indexed = index(rows);
        WeekPattern result = new WeekPattern();
        long weekdaySum = 0, weekendSum = 0;
        for (int i = 1; i <= 28; i++) {
            LocalDate date = today.minusDays(i);
            DailyCount row = indexed.get(date);
            if (row == null) continue;
            int count = Math.max(0, row.instagramCount) + Math.max(0, row.youtubeCount);
            if (date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY) {
                result.weekendDays++; weekendSum += count;
            } else { result.weekdayDays++; weekdaySum += count; }
        }
        if (result.weekdayDays > 0) result.weekdayAverage = (double) weekdaySum / result.weekdayDays;
        if (result.weekendDays > 0) result.weekendAverage = (double) weekendSum / result.weekendDays;
        return result;
    }

    /** Seven full days beginning on start; today is always excluded. */
    public static ExperimentResult experiment(List<DailyCount> rows, LocalDate start,
                                               LocalDate today, int target) {
        ExperimentResult result = new ExperimentResult();
        if (start == null || today == null) return result;
        Map<LocalDate, DailyCount> indexed = index(rows);
        long sum = 0;
        for (int i = 0; i < 7; i++) {
            LocalDate date = start.plusDays(i);
            if (!date.isBefore(today)) break;
            result.elapsedDays++;
            DailyCount row = indexed.get(date);
            if (row == null) continue;
            int count = Math.max(0, row.instagramCount) + Math.max(0, row.youtubeCount);
            result.recordedDays++;
            sum += count;
            if (count <= target) result.atOrBelowTarget++;
        }
        result.finished = !today.isBefore(start.plusDays(7));
        if (result.recordedDays > 0) result.average = (double) sum / result.recordedDays;
        return result;
    }
}
