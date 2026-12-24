package com.scrollbuddy.app.utils;

/** A local calendar schedule for the combined daily limit. Days without usage still advance it. */
public final class GradualLimitPlan {
    public static final long NOT_PAUSED = Long.MIN_VALUE;
    public final int start, target, step, intervalDays;
    public final long startDay, pausedDay;

    public GradualLimitPlan(int start, int target, int step, int intervalDays,
                            long startDay, long pausedDay) {
        this.start = start;
        this.target = target;
        this.step = step;
        this.intervalDays = intervalDays;
        this.startDay = startDay;
        this.pausedDay = pausedDay;
    }

    public boolean isValid() {
        return start >= 1 && start <= 9999 && target >= 1 && target < start
                && step >= 1 && step <= 9999 && intervalDays >= 1 && intervalDays <= 30;
    }

    public boolean isPaused() { return pausedDay != NOT_PAUSED; }

    private long elapsedDays(long day) {
        return Math.max(0, (isPaused() ? Math.min(day, pausedDay) : day) - startDay);
    }

    public int limitOn(long day) {
        if (!isValid()) return Math.max(1, start);
        long steps = elapsedDays(day) / intervalDays;
        long stepsToTarget = ((long) start - target + step - 1) / step;
        return steps >= stepsToTarget ? target : (int) (start - steps * step);
    }

    /** Epoch day of the next reduction, or Long.MAX_VALUE if paused or complete. */
    public long nextChangeDay(long day) {
        if (!isValid() || isPaused() || limitOn(day) == target) return Long.MAX_VALUE;
        return startDay + (elapsedDays(day) / intervalDays + 1) * intervalDays;
    }

    public GradualLimitPlan pause(long day) {
        return isPaused() ? this : new GradualLimitPlan(start, target, step, intervalDays, startDay, day);
    }

    public GradualLimitPlan resume(long day) {
        if (!isPaused()) return this;
        return new GradualLimitPlan(start, target, step, intervalDays,
                startDay + Math.max(0, day - pausedDay), NOT_PAUSED);
    }
}
