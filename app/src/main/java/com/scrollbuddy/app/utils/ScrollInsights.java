package com.scrollbuddy.app.utils;

import com.scrollbuddy.app.data.DailyCount;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Descriptive statistics over recorded, completed calendar days. Missing days are unknown. */
public final class ScrollInsights {
    private ScrollInsights() {}

    public static final class Summary {
        public final int recentDays, priorDays;
        public final double recentAverage, priorAverage;
        public final int suggestedLimit;

        private Summary(int recentDays, int priorDays, double recentAverage, double priorAverage) {
            this.recentDays = recentDays;
            this.priorDays = priorDays;
            this.recentAverage = recentAverage;
            this.priorAverage = priorAverage;
            // A modest 10% step is a suggested experiment, not a predicted effect.
            this.suggestedLimit = recentDays >= 3 && recentAverage > 1
                    ? Math.max(1, (int) Math.floor(recentAverage * 0.9)) : 0;
        }

        public boolean hasComparison() {
            return recentDays >= 3 && priorDays >= 3 && priorAverage > 0;
        }

        public double changePercent() {
            return hasComparison() ? (recentAverage - priorAverage) * 100 / priorAverage : 0;
        }
    }

    public static Summary summarize(List<DailyCount> days, LocalDate today) {
        Map<LocalDate, Integer> counts = new HashMap<>();
        if (days != null) for (DailyCount day : days) {
            if (day == null || day.date == null) continue;
            try {
                counts.put(LocalDate.parse(day.date), Math.max(0, day.getTotalCount()));
            } catch (DateTimeParseException ignored) {
                // Ignore malformed historical dates.
            }
        }
        long recent = 0, prior = 0;
        int recentDays = 0, priorDays = 0;
        for (int offset = 1; offset <= 14; offset++) {
            Integer count = counts.get(today.minusDays(offset));
            if (count == null) continue;
            if (offset <= 7) { recent += count; recentDays++; }
            else { prior += count; priorDays++; }
        }
        return new Summary(recentDays, priorDays,
                recentDays == 0 ? 0 : (double) recent / recentDays,
                priorDays == 0 ? 0 : (double) prior / priorDays);
    }
}
