package com.scrollbuddy.app.utils;

import com.scrollbuddy.app.data.DailyCount;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
     * Dynamic Island pill should only be visible while inside Instagram Reels or YouTube Shorts
     * (and hidden when the full Limit Break Shield is covering the player or on other tabs).
     */
    public static boolean shouldShowDynamicIsland(
            boolean inShortForm,
            boolean overlayEnabled,
            boolean canDrawOverlays,
            boolean shieldVisible
    ) {
        return inShortForm && overlayEnabled && canDrawOverlays && !shieldVisible;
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

    public static final int ROAM_ROUTINE_COUNT = 8;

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
    public static final long SNOOZE_1_FAILSAFE_MS = 3 * 60_000L;
    public static final long SNOOZE_2_FAILSAFE_MS = 2 * 60_000L;
    public static final long SNOOZE_COOLDOWN_WALL_MS = 15 * 60_000L;
    public static final long RAPID_REENTRY_WINDOW_MS = 180_000L; // 3 minutes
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

    /** Late-night vulnerability window (11:00 PM – 6:00 AM). */
    public static boolean isLateNightWindow(int hourOfDay) {
        return hourOfDay >= 23 || hourOfDay < 6;
    }

    /** Stage 0 Explainable Pre-Entry Card fires ONLY on rapid <3m bounce or late-night hours. */
    public static boolean shouldShowPreEntryCard(boolean isLateNight, long msSinceLastExit) {
        if (isLateNight) return true;
        return msSinceLastExit >= 0L && msSinceLastExit < RAPID_REENTRY_WINDOW_MS;
    }

    /** Honest Mindful Exit credit: only credited if user stays away >= 3 minutes. */
    public static boolean isHonestMindfulExit(long exitMs, long reEntryMs) {
        return exitMs > 0L && reEntryMs >= exitMs && (reEntryMs - exitMs) >= RAPID_REENTRY_WINDOW_MS;
    }

    /** Escalating Weak-ILM cooldown wall: 15m (1st) -> 30m (2nd) -> 60m (3rd+ breach today). */
    public static long cooldownWallDurationMs(int breachCountToday) {
        if (breachCountToday <= 1) return 15 * 60_000L;
        if (breachCountToday == 2) return 30 * 60_000L;
        return 60 * 60_000L;
    }

    /**
     * Detects restless boredom-switching (Stage 1 Velocity Binge):
     * >= 5 swipes within 30s where consecutive swipe gaps average < 4s.
     */
    public static boolean isFastSwipeBurst(List<Long> timestamps, long nowMs) {
        if (timestamps == null || timestamps.size() < 5) return false;
        int fastCount = 0;
        long prev = -1L;
        for (Long ts : timestamps) {
            if (ts == null || nowMs - ts > 30_000L) continue;
            if (prev < 0L || (ts - prev) < 4_000L) {
                fastCount++;
            } else {
                fastCount = 1;
            }
            prev = ts;
            if (fastCount >= 5) return true;
        }
        return false;
    }

    /** Forgiving streak calculation that bridges up to `freezesAvailable` single-day slips. */
    public static int streakWithFreeze(List<DailyCount> days, LocalDate today, int limit, int freezesAvailable) {
        Map<String, Integer> counts = totals(days);
        LocalDate cursor = counts.containsKey(today.toString()) ? today : today.minusDays(1);
        int streak = 0;
        int freezesLeft = Math.max(0, freezesAvailable);
        int safeLimit = Math.max(1, limit);
        while (true) {
            Integer count = counts.get(cursor.toString());
            if (count == null) break;
            if (count < safeLimit) {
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

    /** Finite reel grant per snooze stage (3 reels -> 2 reels -> 0). */
    public static int snoozeGrantReels(int snoozesUsedToday) {
        if (snoozesUsedToday <= 0) return SNOOZE_1_REELS;
        if (snoozesUsedToday == 1) return SNOOZE_2_REELS;
        return 0;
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

    private static Map<String, Integer> totals(List<DailyCount> days) {
        Map<String, Integer> result = new HashMap<>();
        if (days != null) for (DailyCount day : days) result.put(day.date, day.getTotalCount());
        return result;
    }

    public static int streak(List<DailyCount> days, LocalDate today, int limit) {
        Map<String, Integer> counts = totals(days);
        LocalDate cursor = counts.containsKey(today.toString()) ? today : today.minusDays(1);
        int streak = 0;
        while (true) {
            Integer count = counts.get(cursor.toString());
            if (count == null || count >= Math.max(1, limit)) break;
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
        Map<String, Integer> counts = totals(days);
        int best = 0;
        for (String date : counts.keySet()) {
            LocalDate cursor = LocalDate.parse(date);
            int length = 0;
            while (counts.containsKey(cursor.toString()) && counts.get(cursor.toString()) < Math.max(1, limit)) {
                length++;
                cursor = cursor.minusDays(1);
            }
            best = Math.max(best, length);
        }
        return best;
    }
}
