package com.scrollbuddy.app;

import com.scrollbuddy.app.data.DailyCount;
import com.scrollbuddy.app.utils.ScrollInsights;

import org.junit.Test;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class ScrollInsightsTest {
    private final LocalDate today = LocalDate.of(2026, 12, 22);

    @Test public void comparesCompletedRecordedDaysOnly() {
        List<DailyCount> days = new ArrayList<>();
        days.add(new DailyCount(today.toString(), 999, 0));
        for (int i = 1; i <= 14; i++) {
            days.add(new DailyCount(today.minusDays(i).toString(), i <= 7 ? 8 : 12, 2));
        }
        ScrollInsights.Summary s = ScrollInsights.summarize(days, today);
        assertEquals(7, s.recentDays);
        assertEquals(10, s.recentAverage, 0.001);
        assertEquals(14, s.priorAverage, 0.001);
        assertEquals(-28.5714, s.changePercent(), 0.001);
        assertEquals(9, s.suggestedLimit);
    }

    @Test public void missingAndInvalidDaysDoNotBecomeZero() {
        ScrollInsights.Summary s = ScrollInsights.summarize(Arrays.asList(
                new DailyCount(today.minusDays(1).toString(), 4, 0),
                new DailyCount("invalid", 99, 0),
                new DailyCount(today.minusDays(8).toString(), 0, 0)), today);
        assertEquals(1, s.recentDays);
        assertEquals(4, s.recentAverage, 0.001);
        assertFalse(s.hasComparison());
        assertEquals(0, s.suggestedLimit);
    }

    @Test public void zeroBaselineCannotProducePercentage() {
        List<DailyCount> days = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            days.add(new DailyCount(today.minusDays(i).toString(), i <= 7 ? 5 : 0, 0));
        }
        ScrollInsights.Summary s = ScrollInsights.summarize(days, today);
        assertFalse(s.hasComparison());
        assertEquals(4, s.suggestedLimit);
    }
}
