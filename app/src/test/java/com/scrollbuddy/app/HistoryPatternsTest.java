package com.scrollbuddy.app;

import com.scrollbuddy.app.data.DailyCount;
import com.scrollbuddy.app.utils.HistoryPatterns;
import org.junit.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class HistoryPatternsTest {
    private final LocalDate today = LocalDate.of(2026, 12, 22);

    @Test public void computesDistributionAndCoverageOnCompletedDays() {
        List<DailyCount> rows = new ArrayList<>();
        for (int i = 1; i <= 4; i++) rows.add(new DailyCount(today.minusDays(i).toString(), i, i));
        rows.add(new DailyCount(today.toString(), 1000, 0));
        HistoryPatterns.Pattern p = HistoryPatterns.recent(rows, today, 6, date -> date.equals(today.minusDays(1).toString()) ? 60 : 0);
        assertEquals(4, p.days);
        assertEquals(10, p.instagram);
        assertEquals(10, p.youtube);
        assertEquals(5, p.median, .001);
        assertEquals(3.5, p.lowerQuartile, .001);
        assertEquals(6.5, p.upperQuartile, .001);
        assertEquals(2, p.belowLimit);
        assertEquals(1, p.timedDays);
        assertEquals(60, p.watchSeconds);
    }

    @Test public void experimentExcludesTodayAndMissingDays() {
        LocalDate start = today.minusDays(4);
        List<DailyCount> rows = Arrays.asList(
                new DailyCount(start.toString(), 3, 2),
                new DailyCount(start.plusDays(2).toString(), 8, 0),
                new DailyCount(today.toString(), 999, 0));
        HistoryPatterns.ExperimentResult r = HistoryPatterns.experiment(rows, start, today, 5);
        assertEquals(4, r.elapsedDays);
        assertEquals(2, r.recordedDays);
        assertEquals(1, r.atOrBelowTarget);
        assertEquals(6.5, r.average, .001);
        assertFalse(r.finished);
        r = HistoryPatterns.experiment(rows, start, start.plusDays(7), 5);
        assertTrue(r.finished);
        assertEquals(7, r.elapsedDays);
    }

    @Test public void emptyAndInvalidRowsRemainUnknown() {
        HistoryPatterns.Pattern p = HistoryPatterns.recent(Arrays.asList(new DailyCount("bad", 5, 0)), today, 10, null);
        assertEquals(0, p.days);
        assertEquals(0, p.watchSeconds);
        assertEquals(0, HistoryPatterns.experiment(null, null, today, 5).recordedDays);
    }

    @Test public void comparesWeekendsUsingRecordedDayCounts() {
        List<DailyCount> rows = new ArrayList<>();
        for (int i = 1; i <= 28; i++) {
            LocalDate date = today.minusDays(i);
            boolean weekend = date.getDayOfWeek() == java.time.DayOfWeek.SATURDAY
                    || date.getDayOfWeek() == java.time.DayOfWeek.SUNDAY;
            rows.add(new DailyCount(date.toString(), weekend ? 20 : 10, 0));
        }
        HistoryPatterns.WeekPattern p = HistoryPatterns.weekdays(rows, today);
        assertTrue(p.comparable());
        assertEquals(20, p.weekdayDays);
        assertEquals(8, p.weekendDays);
        assertEquals(10, p.weekdayAverage, .001);
        assertEquals(20, p.weekendAverage, .001);
    }
}
