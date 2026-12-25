package com.scrollbuddy.app.utils;

import com.scrollbuddy.app.data.DailyCount;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

public final class MindfulLogic {
    private MindfulLogic() {}

    public static boolean isScrollBurst(int count, long oldest, long newest) {
        return count >= 4 && newest >= oldest && newest - oldest <= 8000;
    }

    public static int secondsRemaining(long endMs, long nowMs) {
        return (int) Math.max(0, Math.min(Integer.MAX_VALUE, (endMs - nowMs + 999) / 1000));
    }

    /** True while a real-world Mindful Break is actively locking Instagram & YouTube. */
    public static boolean isBreakLockActive(long breakEndMs, long nowMs) {
        return breakEndMs > nowMs;
    }

    /**
     * Packages whose transient window events (overlays, notifications, system bars) must NOT
     * dismiss an active Reels/Shorts session or flicker the Limit Break Shield.
     */
    public static boolean isTransientOverlayPackage(String pkg, String ownPackage) {
        if (pkg == null || pkg.isEmpty()) return true;
        return "com.android.systemui".equals(pkg)
                || (ownPackage != null && ownPackage.equals(pkg));
    }

    /**
     * Show the island on an eligible target screen unless another overlay is covering it.
     */
    public static boolean shouldShowDynamicIsland(
            boolean eligibleScreen,
            boolean overlayEnabled,
            boolean canDrawOverlays,
            boolean shieldVisible
    ) {
        return eligibleScreen && overlayEnabled && canDrawOverlays && !shieldVisible;
    }

    /**
     * While the Limit Break Shield is covering the video player on IG/YT, keep it visible unless
     * the user explicitly switches to a non-Reels/non-Shorts tab or leaves IG/YT for another app.
     */
    public static boolean shouldKeepLimitShieldVisible(
            boolean isTargetAppForeground,
            boolean switchedAwayToNonShortTab
    ) {
        return isTargetAppForeground && !switchedAwayToNonShortTab;
    }

    public static final int ROAM_ROUTINE_COUNT = 9;

    // CuteBot v2 expression states
    public static final int EXPR_NEUTRAL = 0;
    public static final int EXPR_HAPPY = 1;
    public static final int EXPR_EXCITED = 2;
    public static final int EXPR_CURIOUS = 3;
    public static final int EXPR_WORRIED = 4;
    public static final int EXPR_SLEEPY = 5;
    public static final int EXPR_PROUD = 6;
    public static final int EXPR_DIZZY = 7;
    public static final int EXPR_SMUG = 8;
    public static final int EXPR_PLEADING = 9;

    /** Context-driven expression selection (100% local: progress, burst, hour, streak). */
    public static int selectContextExpression(
            float limitRatio,
            boolean scrollBurst,
            int hourOfDay,
            int streakDays
    ) {
        if (scrollBurst) return EXPR_DIZZY;
        if (limitRatio >= 1.0f) return EXPR_PLEADING;
        if (limitRatio >= 0.80f) return EXPR_WORRIED;
        if (hourOfDay >= 23 || hourOfDay < 6) return EXPR_SLEEPY;
        if (streakDays >= 3 && limitRatio < 0.50f) return EXPR_PROUD;
        if (limitRatio >= 0.50f) return EXPR_CURIOUS;
        return EXPR_NEUTRAL;
    }

    // ==================== Anti-Doomscroll Friction Ladder & Energy ====================

    public static final int MAX_DAILY_SNOOZES = 2;
    public static final int SNOOZE_1_REELS = 3;
    public static final int SNOOZE_2_REELS = 2;
    public static final int NIGHT_SNOOZE_REELS = 2;
    public static final long SNOOZE_1_FAILSAFE_MS = 3 * 60_000L;
    public static final long SNOOZE_2_FAILSAFE_MS = 2 * 60_000L;
    public static final long SNOOZE_COOLDOWN_WALL_MS = 15 * 60_000L;
    public static final long RAPID_REENTRY_WINDOW_MS = 240_000L; // 4 minutes rapid re-open window
    public static final long HONEST_EXIT_WINDOW_MS = 180_000L;   // 3 minutes honest exit credit
    public static final long BURST_NUDGE_SUPPRESSION_MS = 60_000L;
    public static final long REPEATED_VISIT_WINDOW_MS = 15 * 60_000L;
    public static final int REPEATED_VISIT_THRESHOLD = 3;
    public static final long WATCH_DWELL_THRESHOLD_MS = 1_500L;
    public static final long FINAL_CLIP_LOOP_FAILSAFE_MS = 3 * 60_000L;
    public static final int DEFAULT_PRE_ENTRY_DELAY_SECONDS = 30;
    public static final int MAX_WEEKLY_SPECIFIC_REEL_PASSES = 2;
    public static final int ENERGY_SNOOZE_COST = 35;
    public static final int ENERGY_BREAK_RECOVERY = 20;
    public static final int SPARK_EXIT_REWARD = 15;

    /** Logical day key resetting at 5:00 AM so late-night scrolling cannot game midnight resets. */
    public static String logicalDayKey(java.time.LocalDateTime now) {
        if (now == null) return LocalDate.now().toString();
        LocalDate d = now.getHour() < 5 ? now.toLocalDate().minusDays(1) : now.toLocalDate();
        return d.toString();
    }

    /** Late-night vulnerability window (default 23:00–06:00). */
    public static boolean isLateNightWindow(int hourOfDay) {
        return isHourInWindow(hourOfDay, 23, 6);
    }

    /** Configurable hour-window check supporting windows that cross midnight (e.g. 23 -> 6). */
    public static boolean isHourInWindow(int hourOfDay, int startHour, int endHour) {
        int h = ((hourOfDay % 24) + 24) % 24;
        int s = ((startHour % 24) + 24) % 24;
        int e = ((endHour % 24) + 24) % 24;
        if (s == e) return false;
        return s < e ? (h >= s && h < e) : (h >= s || h < e);
    }

    /**
     * Stable identifier for a night window (e.g., 23:00–06:00) so crossing 05:00 does NOT
     * grant a second night snooze during the same overnight window.
     */
    public static String nightWindowKey(java.time.LocalDateTime now, int startHour, int endHour) {
        if (now == null) return LocalDate.now().toString();
        int h = now.getHour();
        LocalDate d = now.toLocalDate();
        if (startHour > endHour && h < endHour) {
            d = d.minusDays(1);
        }
        return d.toString() + "_" + startHour + "_" + endHour;
    }

    /** Stage 0 Explainable Pre-Entry Card fires on rapid <4m bounce, >=3 visits/15m, or night window. */
    public static boolean shouldShowPreEntryCard(boolean isLateNight, long msSinceLastExit, int visitsIn15Min) {
        if (isLateNight) return true;
        if (visitsIn15Min >= REPEATED_VISIT_THRESHOLD) return true;
        return msSinceLastExit >= 0L && msSinceLastExit < RAPID_REENTRY_WINDOW_MS;
    }

    /** Backward-compatible 2-arg overload for Stage 0 Pre-Entry Card. */
    public static boolean shouldShowPreEntryCard(boolean isLateNight, long msSinceLastExit) {
        return shouldShowPreEntryCard(isLateNight, msSinceLastExit, 0);
    }

    /** First snooze hold duration: 12s if a daytime binge burst is active, otherwise 10s. */
    public static long firstSnoozeHoldDurationMs(boolean daytimeBurstActive) {
        return daytimeBurstActive ? 12_000L : 10_000L;
    }

    /** Clamps configurable Pre-Entry pause duration to [5, 120] seconds (default 30s). */
    public static int clampPreEntryDelaySeconds(int seconds) {
        if (seconds <= 0) return DEFAULT_PRE_ENTRY_DELAY_SECONDS;
        return Math.max(5, Math.min(120, seconds));
    }

    /** Honest Mindful Exit credit: only credited if user stays away >= 3 minutes. */
    public static boolean isHonestMindfulExit(long exitMs, long reEntryMs) {
        return exitMs > 0L && reEntryMs >= exitMs && (reEntryMs - exitMs) >= HONEST_EXIT_WINDOW_MS;
    }

    /** Escalating Weak-ILM cooldown wall: 15m (1st) -> 30m (2nd) -> 60m (3rd+ breach today). */
    public static long cooldownWallDurationMs(int breachCountToday) {
        if (breachCountToday <= 1) return 15 * 60_000L;
        if (breachCountToday == 2) return 30 * 60_000L;
        return 60 * 60_000L;
    }

    /**
     * Late-night cooldown: waits until configured wake hour when between 15m and 9h away,
     * otherwise falls back cleanly to 60 minutes.
     */
    public static long nightCooldownDurationMs(java.time.LocalDateTime now, int wakeHour) {
        if (now == null) return 60 * 60_000L;
        int safeWake = ((wakeHour % 24) + 24) % 24;
        java.time.LocalDateTime target = now.toLocalDate().atTime(safeWake, 0);
        if (!target.isAfter(now)) {
            target = target.plusDays(1);
        }
        long diffMs = java.time.Duration.between(now, target).toMillis();
        if (diffMs >= 15 * 60_000L && diffMs <= 9 * 60 * 60_000L) {
            return diffMs;
        }
        return 60 * 60_000L;
    }

    /** Clamps configurable Snooze 1 reel grant to [1, 20] (default 3). */
    public static int clampSnooze1Reels(int count) {
        return count <= 0 ? SNOOZE_1_REELS : Math.max(1, Math.min(20, count));
    }

    /** Clamps configurable Snooze 2 reel grant to [1, 15] (default 2). */
    public static int clampSnooze2Reels(int count) {
        return count <= 0 ? SNOOZE_2_REELS : Math.max(1, Math.min(15, count));
    }

    /** Clamps configurable Night Snooze reel grant to [1, 10] (default 2). */
    public static int clampNightSnoozeReels(int count) {
        return count <= 0 ? NIGHT_SNOOZE_REELS : Math.max(1, Math.min(10, count));
    }

    /** Returns true if any limit was relaxed / increased (triggers full snooze & cooldown reset). */
    public static boolean wasAnyLimitIncreased(
            int oldDaily, int newDaily,
            int oldIg, int newIg,
            int oldYt, int newYt,
            int oldTimeMin, int newTimeMin
    ) {
        if (newDaily > oldDaily) return true;
        if (newIg > oldIg || (oldIg > 0 && newIg == 0)) return true;
        if (newYt > oldYt || (oldYt > 0 && newYt == 0)) return true;
        return newTimeMin > oldTimeMin || (oldTimeMin > 0 && newTimeMin == 0);
    }

    /** Returns true if yesterday went over limit while at least 1 Streak Freeze bridged the streak. */
    public static boolean didFreezeSaveYesterday(List<DailyCount> days, LocalDate today, int limit, int freezesAvailable) {
        if (freezesAvailable <= 0 || days == null || days.isEmpty()) return false;
        Map<String, Integer> counts = totals(days);
        Integer yesterday = counts.get(today.minusDays(1).toString());
        return yesterday != null && yesterday >= Math.max(1, limit);
    }

    /** Recommendation returned by the Adaptive Step-Down Habit Taper Coach. */
    public static final class StepDownRecommendation {
        public final int currentLimit;
        public final int recommendedLimit;
        public final int recentAverage;
        public final int underLimitDays;
        public final String reason;

        public StepDownRecommendation(int currentLimit, int recommendedLimit, int recentAverage, int underLimitDays, String reason) {
            this.currentLimit = currentLimit;
            this.recommendedLimit = recommendedLimit;
            this.recentAverage = recentAverage;
            this.underLimitDays = underLimitDays;
            this.reason = reason;
        }
    }

    public static final int MIN_TAPER_FLOOR = 15;
    public static final int TAPER_ACCEPT_SPARK_BONUS = 10;

    /**
     * Behavioral shaping / gradual habit taper:
     * When the user has a daily limit above 15 and either:
     *  (a) stayed under limit for >= 2 consecutive completed days, OR
     *  (b) has >= 3 recorded days in the last 7 days with an average <= 85% of their limit,
     * recommends a gentle 10%–15% step-down (2..10 clips) so habits shrink without burnout.
     */
    public static StepDownRecommendation computeStepDownRecommendation(
            List<DailyCount> days,
            LocalDate today,
            int currentLimit
    ) {
        if (currentLimit <= MIN_TAPER_FLOOR || days == null || days.isEmpty()) {
            return null;
        }
        Map<String, Integer> counts = totals(days);

        // Count consecutive completed days (yesterday, day before, ...) strictly under currentLimit
        int consecutiveUnder = 0;
        for (int i = 1; i <= 7; i++) {
            Integer c = counts.get(today.minusDays(i).toString());
            if (c != null && c < currentLimit) {
                consecutiveUnder++;
            } else {
                break;
            }
        }

        // Compute average across recorded days in the last 7 completed days
        int recordedDays = 0;
        int sum = 0;
        for (int i = 1; i <= 7; i++) {
            Integer c = counts.get(today.minusDays(i).toString());
            if (c != null) {
                recordedDays++;
                sum += c;
            }
        }
        int avg = recordedDays > 0 ? Math.round((float) sum / recordedDays) : 0;

        boolean qualifyStreak = consecutiveUnder >= 2;
        boolean qualifyAvg = recordedDays >= 3 && avg <= Math.round(currentLimit * 0.85f);
        if (!qualifyStreak && !qualifyAvg) {
            return null;
        }

        // Gentle 12% trim (at least 2 clips, at most 10 clips), rounded cleanly for larger limits
        int rawDrop = Math.max(2, Math.min(10, Math.round(currentLimit * 0.12f)));
        int target = Math.max(MIN_TAPER_FLOOR, currentLimit - rawDrop);
        if (currentLimit >= 35 && target > MIN_TAPER_FLOOR) {
            int snapped = (target / 5) * 5;
            if (snapped >= MIN_TAPER_FLOOR && snapped < currentLimit) {
                target = snapped;
            }
        }
        if (target >= currentLimit) {
            return null;
        }

        String reason = qualifyStreak
                ? String.format(java.util.Locale.getDefault(),
                        "You stayed under %d/day for %d straight days (avg %d). Try trimming gently to %d/day!",
                        currentLimit, consecutiveUnder, avg, target)
                : String.format(java.util.Locale.getDefault(),
                        "Your 7-day average is %d/day (well below %d). Ready to step down to %d/day?",
                        avg, currentLimit, target);
        return new StepDownRecommendation(currentLimit, target, avg, consecutiveUnder, reason);
    }

    /**
     * Detects restless boredom-switching (Stage 1 Velocity Binge):
     * - Burst A: >= 5 swipes within 30s where consecutive gaps are < 4s
     * - Burst B: >= 10 transitions within 2 minutes (120s)
     */
    public static boolean isFastSwipeBurst(List<Long> timestamps, long nowMs) {
        if (timestamps == null || timestamps.size() < 5) return false;
        int fastCount = 0;
        int twoMinCount = 0;
        long prev = -1L;
        for (Long ts : timestamps) {
            if (ts == null || ts > nowMs) continue;
            long age = nowMs - ts;
            if (age <= 120_000L) {
                twoMinCount++;
                if (twoMinCount >= 10) return true;
            }
            if (age <= 30_000L) {
                if (prev < 0L || (ts - prev) < 4_000L) {
                    fastCount++;
                } else {
                    fastCount = 1;
                }
                prev = ts;
                if (fastCount >= 5) return true;
            }
        }
        return false;
    }

    /** Forgiving streak calculation that bridges up to `freezesAvailable` single-day slips. */
    public static int streakWithFreeze(List<DailyCount> days, LocalDate today, int limit, int freezesAvailable) {
        return streakWithFreeze(days, today, date -> limit, freezesAvailable);
    }

    public static int streakWithFreeze(List<DailyCount> days, LocalDate today,
                                       ToIntFunction<String> limitForDate, int freezesAvailable) {
        Map<String, Integer> counts = totals(days);
        LocalDate cursor = counts.containsKey(today.toString()) ? today : today.minusDays(1);
        int streak = 0;
        int freezesLeft = Math.max(0, freezesAvailable);
        while (true) {
            Integer count = counts.get(cursor.toString());
            if (count == null) break;
            if (count < Math.max(1, limitForDate.applyAsInt(cursor.toString()))) {
                streak++;
            } else if (freezesLeft > 0) {
                freezesLeft--;
                streak++;
            } else {
                break;
            }
            cursor = cursor.minusDays(1);
        }
        return streak;
    }

    /**
     * Escalating friction stage for the Limit Shield:
     * - Stage 1 (0 snoozes used): 10s Physiological Sigh Press-and-Hold (+3 Reels)
     * - Stage 2 (1 snooze used): Polymorphic Semantic Mode A/B/C (+2 Dimmed Reels)
     * - Stage 3 (2+ snoozes used): Escalating Cooldown Wall (15m -> 30m -> 60m)
     */
    public static int snoozeFrictionStage(int snoozesUsedToday) {
        if (snoozesUsedToday <= 0) return 1;
        if (snoozesUsedToday == 1) return 2;
        return 3;
    }

    /** Finite reel grant per snooze stage using user-configured values. */
    public static int snoozeGrantReels(int snoozesUsedToday, int snooze1Reels, int snooze2Reels) {
        if (snoozesUsedToday <= 0) return clampSnooze1Reels(snooze1Reels);
        if (snoozesUsedToday == 1) return clampSnooze2Reels(snooze2Reels);
        return 0;
    }

    /** Finite reel grant per snooze stage (default 3 reels -> 2 reels -> 0). */
    public static int snoozeGrantReels(int snoozesUsedToday) {
        return snoozeGrantReels(snoozesUsedToday, SNOOZE_1_REELS, SNOOZE_2_REELS);
    }

    /** Silent time failsafe ceiling for each snooze stage (3m -> 2m). */
    public static long snoozeFailsafeMs(int effectiveStage) {
        return effectiveStage <= 1 ? SNOOZE_1_FAILSAFE_MS : SNOOZE_2_FAILSAFE_MS;
    }

    public static int drainEnergy(int currentEnergy, int cost) {
        return Math.max(10, Math.min(100, currentEnergy - Math.max(0, cost)));
    }

    public static int recoverEnergy(int currentEnergy, int amount) {
        return Math.max(10, Math.min(100, currentEnergy + Math.max(0, amount)));
    }

    /** Generates a System-2 waking 2-digit addition challenge: [a, b, answer]. */
    public static int[] generateMathChallenge(java.util.Random rng) {
        int a = 12 + (rng != null ? rng.nextInt(18) : 5); // 12..29
        int b = 13 + (rng != null ? rng.nextInt(25) : 9); // 13..37
        return new int[]{a, b, a + b};
    }

    /**
     * Determines whether CuteBot should playfully roam outside the Dynamic Island to gently
     * break Reels/Shorts focus, supporting independent After-Limit/Snooze and Before-Limit toggles.
     */
    public static boolean shouldRoamOnScreen(
            boolean shortSession,
            boolean limitReached,
            boolean snoozed,
            boolean shieldVisible,
            boolean roamAfterLimitEnabled,
            boolean roamBeforeLimitEnabled,
            long nowMs,
            long roamCooldownUntilMs
    ) {
        if (!shortSession || shieldVisible) return false;
        if (nowMs < roamCooldownUntilMs) return false;
        boolean pastLimitOrSnoozed = limitReached || snoozed;
        return pastLimitOrSnoozed ? roamAfterLimitEnabled : roamBeforeLimitEnabled;
    }

    /** Backwards-compatible overload for After-Limit roaming only. */
    public static boolean shouldRoamOnScreen(
            boolean shortSession,
            boolean limitReached,
            boolean snoozed,
            boolean shieldVisible,
            boolean roamingEnabled,
            long nowMs,
            long roamCooldownUntilMs
    ) {
        return shouldRoamOnScreen(shortSession, limitReached, snoozed, shieldVisible,
                roamingEnabled, false, nowMs, roamCooldownUntilMs);
    }

    /** Cycles deterministically across the 6 playful roaming routines (0..5). */
    public static int nextRoamingRoutine(int lastRoutineIndex) {
        if (lastRoutineIndex < 0) return 0;
        return (lastRoutineIndex + 1) % ROAM_ROUTINE_COUNT;
    }

    /** Picks a random roaming skill (0..5) without repeating the immediately previous skill. */
    public static int pickRandomRoamRoutine(int lastRoutineIndex, java.util.Random rng) {
        if (rng == null) return nextRoamingRoutine(lastRoutineIndex);
        if (lastRoutineIndex < 0 || lastRoutineIndex >= ROAM_ROUTINE_COUNT) {
            return rng.nextInt(ROAM_ROUTINE_COUNT);
        }
        int pick = rng.nextInt(ROAM_ROUTINE_COUNT - 1);
        return pick >= lastRoutineIndex ? pick + 1 : pick;
    }

    /**
     * Random unpredictable delay between roaming skills:
     * - Before limit: 14s..28s
     * - After limit / snooze: 7s..16s (tightening slightly with escalation tier)
     */
    public static long randomRoamIntervalMs(
            boolean pastLimitOrSnoozed,
            int escalationTier,
            java.util.Random rng
    ) {
        long minMs;
        long maxMs;
        if (!pastLimitOrSnoozed) {
            minMs = 14_000L;
            maxMs = 28_000L;
        } else if (escalationTier >= 2) {
            minMs = 7_000L;
            maxMs = 11_000L;
        } else if (escalationTier == 1) {
            minMs = 8_000L;
            maxMs = 13_000L;
        } else {
            minMs = 9_000L;
            maxMs = 16_000L;
        }
        if (rng == null || maxMs <= minMs) return minMs;
        int span = (int) (maxMs - minMs);
        return minMs + rng.nextInt(span + 1);
    }

    /** After this many chained routines outside the island, CuteBot rests in the island briefly. */
    public static final int OUTSIDE_ROUTINES_BEFORE_REST = 5;

    /**
     * Defocus mode (limit reached / snoozed): CuteBot stays outside the island and chains
     * routines back to back, only resting in the island after a few routines.
     */
    public static boolean shouldStayOutside(boolean pastLimitOrSnoozed, int routinesSinceReturn) {
        return pastLimitOrSnoozed && routinesSinceReturn < OUTSIDE_ROUTINES_BEFORE_REST;
    }

    /** Short random idle gap between routines while CuteBot stays outside (1.2s..3.0s). */
    public static long randomOutsideGapMs(java.util.Random rng) {
        if (rng == null) return 1_200L;
        return 1_200L + rng.nextInt(1_801);
    }

    /**
     * Roaming size in dp. Defocus mode (past limit/snoozed) is much bigger so CuteBot is hard to
     * ignore: 92 / 112 / 136dp. Before the limit it stays moderate: 72 / 84 / 98dp.
     */
    public static int randomRoamBotSizeDp(boolean pastLimitOrSnoozed, int escalationTier, java.util.Random rng) {
        int tierBonus = Math.max(0, Math.min(2, escalationTier)) * 4;
        int normal = (pastLimitOrSnoozed ? 92 : 72) + tierBonus;
        int chonky = pastLimitOrSnoozed ? 112 : 84;
        int jumbo = pastLimitOrSnoozed ? 136 : 98;
        if (rng == null) return normal;
        int roll = rng.nextInt(10);
        if (roll < 5) return normal;
        if (roll < 8) return chonky;
        return jumbo;
    }

    /** Picks a random playful CuteBot size (normal, chonky, or jumbo) for extra surprise. */
    public static int randomRoamBotSizeDp(int escalationTier, java.util.Random rng) {
        int base = roamBotSizeDp(escalationTier);
        if (rng == null) return base;
        int roll = rng.nextInt(10);
        if (roll < 5) return base;       // 50% normal/escalated (64..80dp)
        if (roll < 8) return Math.max(base, 84); // 30% chonky (84dp)
        return Math.max(base, 98);       // 20% jumbo surprise (98dp)
    }

    /**
     * Clamps roaming bot Y position safely between the top inset (status bar) and the bottom
     * safe margin (above navigation bar + Instagram/YouTube bottom tabs).
     */
    public static int clampRoamingY(
            int targetY,
            int botHeightPx,
            int screenHeightPx,
            int topInsetPx,
            int bottomSafeMarginPx
    ) {
        int minY = Math.max(0, topInsetPx);
        int maxY = Math.max(minY, screenHeightPx - Math.max(0, bottomSafeMarginPx) - Math.max(0, botHeightPx));
        return Math.max(minY, Math.min(maxY, targetY));
    }

    /**
     * Escalates CuteBot roaming insistence (0 -> 1 -> 2) as the user keeps scrolling past
     * their limit or deeper into a 5-minute snooze.
     */
    public static int roamEscalationTier(int overLimitScrolls, long snoozeElapsedMs) {
        if (overLimitScrolls >= 8 || snoozeElapsedMs >= 180_000L) return 2;
        if (overLimitScrolls >= 3 || snoozeElapsedMs >= 75_000L) return 1;
        return 0;
    }

    /** Initial delay before first roam: 15s before limit, 4.5s after limit or snooze. */
    public static long roamInitialDelayMs(boolean pastLimitOrSnoozed) {
        return pastLimitOrSnoozed ? 4_500L : 15_000L;
    }

    /** Wait between roaming routines: 20s before limit, escalating 15s -> 11s -> 8s after limit. */
    public static long roamIntervalMs(boolean pastLimitOrSnoozed, int escalationTier) {
        if (!pastLimitOrSnoozed) return 20_000L;
        return roamIntervalMs(escalationTier);
    }

    /** Shorter wait between roaming routines at higher escalation tiers. */
    public static long roamIntervalMs(int escalationTier) {
        if (escalationTier >= 2) return 8_000L;
        if (escalationTier == 1) return 11_000L;
        return 15_000L;
    }

    /** Slightly larger roaming CuteBot at higher escalation tiers. */
    public static int roamBotSizeDp(int escalationTier) {
        if (escalationTier >= 2) return 80;
        if (escalationTier == 1) return 72;
        return 64;
    }

    /** Amplitude multiplier for Gentle (0), Strong (1), and Hard (2) haptic intensity. */
    public static float hapticScale(int intensity) {
        if (intensity <= 0) return 0.55f;
        if (intensity == 1) return 0.82f;
        return 1.0f;
    }

    /**
     * Returns true when the AccessibilityService should send a show/hide update to
     * FloatingOverlayService — including when the overlay service restarted or got out of sync.
     */
    public static boolean shouldResendPillVisibility(
            boolean localCachedVisible,
            boolean serviceActuallyVisible,
            boolean desiredVisible
    ) {
        return localCachedVisible != desiredVisible || serviceActuallyVisible != desiredVisible;
    }

    /**
     * Filters YouTube Shorts node text / contentDescription to keep stable per-Short
     * identity strings (creator @handle, "Subscribe to ...", Short title, audio label)
     * while rejecting generic buttons, tab labels, and live counters.
     */
    public static boolean isStableYoutubeShortIdentityText(String text) {
        if (text == null) return false;
        String trimmed = text.trim();
        if (trimmed.length() < 3) return false;
        String lower = trimmed.toLowerCase(java.util.Locale.US);

        if (lower.equals("shorts") || lower.equals("subscribe") || lower.equals("subscribed")
                || lower.equals("unsubscribe") || lower.equals("like") || lower.equals("dislike")
                || lower.equals("comment") || lower.equals("comments") || lower.equals("share")
                || lower.equals("remix") || lower.equals("home") || lower.equals("subscriptions")
                || lower.equals("you") || lower.equals("library") || lower.equals("search")
                || lower.equals("live") || lower.equals("create") || lower.equals("pause")
                || lower.equals("play") || lower.equals("mute") || lower.equals("unmute")
                || lower.equals("more") || lower.equals("more actions") || lower.equals("close")
                || lower.equals("back") || lower.equals("captions") || lower.equals("save")) {
            return false;
        }
        if (lower.startsWith("like this video") || lower.startsWith("dislike this video")
                || lower.startsWith("share this") || lower.startsWith("remix this")
                || lower.startsWith("more actions") || lower.startsWith("pause video")
                || lower.startsWith("play video") || lower.startsWith("turn on captions")
                || lower.startsWith("turn off captions") || lower.startsWith("add a comment")
                || lower.startsWith("open description")
                || (lower.startsWith("view ") && lower.contains("comment"))
                || lower.endsWith(" likes") || lower.endsWith(" comments")
                || lower.endsWith(" views")) {
            return false;
        }

        // Skip purely numeric / compact counters like "12K", "4.2M", "345", "0:15"
        boolean hasLetter = false;
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (Character.isLetter(c)) {
                if (i == trimmed.length() - 1
                        && (c == 'K' || c == 'k' || c == 'M' || c == 'm' || c == 'B' || c == 'b')) {
                    continue;
                }
                hasLetter = true;
                break;
            }
        }
        return hasLetter;
    }

    private static Map<String, Integer> totals(List<DailyCount> days) {
        Map<String, Integer> result = new HashMap<>();
        if (days != null) for (DailyCount day : days) result.put(day.date, day.getTotalCount());
        return result;
    }

    public static int streak(List<DailyCount> days, LocalDate today, int limit) {
        return streak(days, today, date -> limit);
    }

    public static int streak(List<DailyCount> days, LocalDate today, ToIntFunction<String> limitForDate) {
        Map<String, Integer> counts = totals(days);
        LocalDate cursor = counts.containsKey(today.toString()) ? today : today.minusDays(1);
        int streak = 0;
        while (true) {
            Integer count = counts.get(cursor.toString());
            if (count == null || count >= Math.max(1, limitForDate.applyAsInt(cursor.toString()))) break;
            streak++;
            cursor = cursor.minusDays(1);
        }
        return streak;
    }

    public static double average(List<DailyCount> days, LocalDate today, int offset, int window) {
        if (window <= 0) return 0;
        Map<String, Integer> counts = totals(days);
        long sum = 0;
        for (int i = offset; i < offset + window; i++) {
            Integer value = counts.get(today.minusDays(i).toString());
            if (value != null) sum += value;
        }
        return (double) sum / window;
    }

    public static int longestStreak(List<DailyCount> days, int limit) {
        return longestStreak(days, date -> limit);
    }

    public static int longestStreak(List<DailyCount> days, ToIntFunction<String> limitForDate) {
        Map<String, Integer> counts = totals(days);
        int best = 0;
        for (String date : counts.keySet()) {
            LocalDate cursor = LocalDate.parse(date);
            int length = 0;
            while (counts.containsKey(cursor.toString()) && counts.get(cursor.toString())
                    < Math.max(1, limitForDate.applyAsInt(cursor.toString()))) {
                length++;
                cursor = cursor.minusDays(1);
            }
            best = Math.max(best, length);
        }
        return best;
    }
}
