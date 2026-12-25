package com.scrollbuddy.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.scrollbuddy.app.data.DailyCount;
import com.scrollbuddy.app.utils.PrefsHelper;
import com.scrollbuddy.app.utils.MindfulLogic;
import java.time.LocalDate;
import java.util.Arrays;

import org.junit.Test;

public class ScrollBuddyLogicTest {
    @Test public void calendarAveragesUseRequestedWindow() {
        LocalDate today = LocalDate.parse("2026-12-18");
        var days = Arrays.asList(new DailyCount("2026-12-18", 7, 7),
                new DailyCount("2026-12-10", 7, 7), new DailyCount("2026-11-25", 7, 7));
        assertEquals(2, MindfulLogic.average(days, today, 0, 7), .0001);
        assertEquals(2, MindfulLogic.average(days, today, 0, 14), .0001);
        assertEquals(1.4, MindfulLogic.average(days, today, 0, 30), .0001);
    }

    @Test public void shortPages_countOnlySettledTransitionsIncludingRevisits() {
        com.scrollbuddy.app.utils.ShortPageTracker tracker = new com.scrollbuddy.app.utils.ShortPageTracker();
        assertFalse(tracker.observe("A", 0));
        assertFalse(tracker.observe("A", 150)); // baseline
        assertFalse(tracker.observe("B", 200));
        assertFalse(tracker.observe("A", 260)); // snap back
        assertFalse(tracker.observe("B", 300));
        assertTrue(tracker.observe("B", 450));
        assertFalse(tracker.observe("B", 480)); // duplicate
        assertFalse(tracker.observe("C", 500));
        assertTrue(tracker.observe("C", 650)); // no cooldown
        assertFalse(tracker.observe("B", 700));
        assertTrue(tracker.observe("B", 850)); // revisit
        tracker.reset();
        assertFalse(tracker.observe("B", 900));
        assertFalse(tracker.observe("B", 1050)); // new session baseline
    }

    @Test public void styleDefaults_areBounded() {
        assertEquals(0, PrefsHelper.validBotStyle(-1));
        assertEquals(10, PrefsHelper.validBotStyle(10));
        assertEquals(0, PrefsHelper.validBotStyle(11));
        assertEquals(0, PrefsHelper.validAccessory(99));
        assertEquals(8, PrefsHelper.validAccessory(8));
    }

    @Test public void burstAndCountdown_respectBoundaries() {
        assertTrue(MindfulLogic.isScrollBurst(4, 1000, 9000));
        assertFalse(MindfulLogic.isScrollBurst(4, 1000, 9001));
        assertFalse(MindfulLogic.isScrollBurst(3, 1000, 2000));
        assertEquals(1, MindfulLogic.secondsRemaining(1001, 1000));
        assertEquals(0, MindfulLogic.secondsRemaining(1000, 1000));
    }

    @Test public void streak_requiresRecordedConsecutiveDays() {
        var days = Arrays.asList(new DailyCount("2026-12-18", 2, 1),
                new DailyCount("2026-12-17", 4, 0), new DailyCount("2026-12-15", 1, 0));
        assertEquals(2, MindfulLogic.streak(days, LocalDate.parse("2026-12-18"), 5));
        assertEquals(2, MindfulLogic.longestStreak(days, 5));
        assertEquals(8.0 / 7, MindfulLogic.average(days, LocalDate.parse("2026-12-18"), 0, 7), .0001);
        assertEquals(0, MindfulLogic.streak(days, LocalDate.parse("2026-12-18"), 3));
    }

    @Test
    public void dailyCountTotal_sumsInstagramAndYoutube() {
        DailyCount dc = new DailyCount("2026-12-16", 18, 12);
        assertEquals(30, dc.getTotalCount());
    }

    @Test
    public void formatWatchDuration_formatsSecondsMinutesHours() {
        assertEquals("0s", PrefsHelper.formatWatchDuration(-5));
        assertEquals("0s", PrefsHelper.formatWatchDuration(0));
        assertEquals("45s", PrefsHelper.formatWatchDuration(45));
        assertEquals("1m", PrefsHelper.formatWatchDuration(60));
        assertEquals("12m", PrefsHelper.formatWatchDuration(740));
        assertEquals("1h", PrefsHelper.formatWatchDuration(3600));
        assertEquals("1h 15m", PrefsHelper.formatWatchDuration(4500));
    }

    @Test
    public void bedtimeSchedule_handlesOvernightWrapAround() {
        // 23:00 -> 07:00 overnight schedule
        assertTrue(PrefsHelper.isHourInSchedule(23, 23, 7));
        assertTrue(PrefsHelper.isHourInSchedule(0, 23, 7));
        assertTrue(PrefsHelper.isHourInSchedule(6, 23, 7));
        assertFalse(PrefsHelper.isHourInSchedule(7, 23, 7));
        assertFalse(PrefsHelper.isHourInSchedule(14, 23, 7));
        assertFalse(PrefsHelper.isHourInSchedule(22, 23, 7));
    }

    @Test
    public void dynamicIsland_onlyVisibleInShortFormWhenShieldHidden() {
        // Hidden on Home/Search/Profile/Regular Video (inShortForm = false)
        assertFalse(MindfulLogic.shouldShowDynamicIsland(false, true, true, false));
        // Visible on Reels/Shorts tab when overlay enabled and shield not covering screen
        assertTrue(MindfulLogic.shouldShowDynamicIsland(true, true, true, false));
        // Hidden when Limit Break Shield is covering the player
        assertFalse(MindfulLogic.shouldShowDynamicIsland(true, true, true, true));
        // Hidden when overlay disabled or permission missing
        assertFalse(MindfulLogic.shouldShowDynamicIsland(true, false, true, false));
        assertFalse(MindfulLogic.shouldShowDynamicIsland(true, true, false, false));
    }

    @Test
    public void transientOverlayPackages_doNotDismissSessionOrShield() {
        assertTrue(MindfulLogic.isTransientOverlayPackage("com.scrollbuddy.app", "com.scrollbuddy.app"));
        assertTrue(MindfulLogic.isTransientOverlayPackage("com.android.systemui", "com.scrollbuddy.app"));
        assertTrue(MindfulLogic.isTransientOverlayPackage("", "com.scrollbuddy.app"));
        assertTrue(MindfulLogic.isTransientOverlayPackage(null, "com.scrollbuddy.app"));
        assertFalse(MindfulLogic.isTransientOverlayPackage("com.instagram.android", "com.scrollbuddy.app"));
        assertFalse(MindfulLogic.isTransientOverlayPackage("com.google.android.youtube", "com.scrollbuddy.app"));
        assertFalse(MindfulLogic.isTransientOverlayPackage("com.android.chrome", "com.scrollbuddy.app"));
    }

    @Test
    public void limitShield_staysVisibleUntilUserLeavesShortTabOrApp() {
        assertTrue(MindfulLogic.shouldKeepLimitShieldVisible(true, false));
        assertFalse(MindfulLogic.shouldKeepLimitShieldVisible(true, true));
        assertFalse(MindfulLogic.shouldKeepLimitShieldVisible(false, false));
    }

    @Test
    public void botRoaming_onlyActivatesInShortFormWhenOverLimitOrSnoozed() {
        // Active when over limit or snoozed in Reels/Shorts with shield hidden and cooldown elapsed
        assertTrue(MindfulLogic.shouldRoamOnScreen(true, true, false, false, true, 5000L, 0L));
        assertTrue(MindfulLogic.shouldRoamOnScreen(true, false, true, false, true, 5000L, 5000L));
        // Inactive outside short-form, when under limit & not snoozed, when shield visible, disabled, or on cooldown
        assertFalse(MindfulLogic.shouldRoamOnScreen(false, true, true, false, true, 5000L, 0L));
        assertFalse(MindfulLogic.shouldRoamOnScreen(true, false, false, false, true, 5000L, 0L));
        assertFalse(MindfulLogic.shouldRoamOnScreen(true, true, true, true, true, 5000L, 0L));
        assertFalse(MindfulLogic.shouldRoamOnScreen(true, true, true, false, false, 5000L, 0L));
        assertFalse(MindfulLogic.shouldRoamOnScreen(true, true, true, false, true, 4999L, 5000L));
    }

    @Test
    public void botRoaming_cyclesRoutinesAndClampsSafelyAboveBottomTabs() {
        assertEquals(0, MindfulLogic.nextRoamingRoutine(-1));
        assertEquals(1, MindfulLogic.nextRoamingRoutine(0));
        assertEquals(2, MindfulLogic.nextRoamingRoutine(1));
        assertEquals(3, MindfulLogic.nextRoamingRoutine(2));
        assertEquals(4, MindfulLogic.nextRoamingRoutine(3));
        assertEquals(5, MindfulLogic.nextRoamingRoutine(4));
        assertEquals(6, MindfulLogic.nextRoamingRoutine(5));
        assertEquals(7, MindfulLogic.nextRoamingRoutine(6));
        assertEquals(8, MindfulLogic.nextRoamingRoutine(7));
        assertEquals(0, MindfulLogic.nextRoamingRoutine(8));

        // Screen 2400px tall, top inset 100px, bottom safe margin 350px, bot 180px -> maxY = 1870
        assertEquals(100, MindfulLogic.clampRoamingY(20, 180, 2400, 100, 350));
        assertEquals(1870, MindfulLogic.clampRoamingY(2300, 180, 2400, 100, 350));
        assertEquals(1200, MindfulLogic.clampRoamingY(1200, 180, 2400, 100, 350));
    }

    @Test
    public void roamEscalationAndHapticIntensity_scaleCleanly() {
        assertEquals(0, MindfulLogic.roamEscalationTier(0, 0L));
        assertEquals(1, MindfulLogic.roamEscalationTier(3, 0L));
        assertEquals(1, MindfulLogic.roamEscalationTier(0, 75_000L));
        assertEquals(2, MindfulLogic.roamEscalationTier(8, 0L));
        assertEquals(2, MindfulLogic.roamEscalationTier(0, 180_000L));

        assertEquals(15_000L, MindfulLogic.roamIntervalMs(0));
        assertEquals(11_000L, MindfulLogic.roamIntervalMs(1));
        assertEquals(8_000L, MindfulLogic.roamIntervalMs(2));

        assertEquals(64, MindfulLogic.roamBotSizeDp(0));
        assertEquals(72, MindfulLogic.roamBotSizeDp(1));
        assertEquals(80, MindfulLogic.roamBotSizeDp(2));

        assertEquals(0.55f, MindfulLogic.hapticScale(PrefsHelper.HAPTIC_GENTLE), 0.001f);
        assertEquals(0.82f, MindfulLogic.hapticScale(PrefsHelper.HAPTIC_STRONG), 0.001f);
        assertEquals(1.0f, MindfulLogic.hapticScale(PrefsHelper.HAPTIC_HARD), 0.001f);
        assertEquals(PrefsHelper.HAPTIC_HARD, PrefsHelper.validHapticIntensity(99));
        assertEquals(PrefsHelper.HAPTIC_GENTLE, PrefsHelper.validHapticIntensity(0));
    }

    @Test
    public void botRoaming_supportsIndependentBeforeAndAfterLimitToggles() {
        // Before limit: only active if roamBeforeLimitEnabled is true
        assertTrue(MindfulLogic.shouldRoamOnScreen(true, false, false, false, false, true, 5000L, 0L));
        assertFalse(MindfulLogic.shouldRoamOnScreen(true, false, false, false, true, false, 5000L, 0L));
        // After limit or snooze: only active if roamAfterLimitEnabled is true
        assertTrue(MindfulLogic.shouldRoamOnScreen(true, true, false, false, true, false, 5000L, 0L));
        assertFalse(MindfulLogic.shouldRoamOnScreen(true, true, false, false, false, true, 5000L, 0L));
        // Both enabled: active both before and after limit
        assertTrue(MindfulLogic.shouldRoamOnScreen(true, false, false, false, true, true, 5000L, 0L));
        assertTrue(MindfulLogic.shouldRoamOnScreen(true, false, true, false, true, true, 5000L, 0L));

        // Timing cadence: 15s initial / 20s repeat before limit; 4.5s initial / 15s->11s->8s after limit
        assertEquals(15_000L, MindfulLogic.roamInitialDelayMs(false));
        assertEquals(4_500L, MindfulLogic.roamInitialDelayMs(true));
        assertEquals(20_000L, MindfulLogic.roamIntervalMs(false, 2));
        assertEquals(15_000L, MindfulLogic.roamIntervalMs(true, 0));
        assertEquals(8_000L, MindfulLogic.roamIntervalMs(true, 2));
    }

    @Test
    public void botRoaming_randomSkillNeverRepeatsAndIntervalsStayInBounds() {
        java.util.Random rng = new java.util.Random(42L);
        int last = -1;
        boolean[] seen = new boolean[MindfulLogic.ROAM_ROUTINE_COUNT];
        for (int i = 0; i < 120; i++) {
            int next = MindfulLogic.pickRandomRoamRoutine(last, rng);
            assertTrue(next >= 0 && next < MindfulLogic.ROAM_ROUTINE_COUNT);
            assertTrue(next != last);
            seen[next] = true;
            last = next;

            long beforeDelay = MindfulLogic.randomRoamIntervalMs(false, 0, rng);
            assertTrue(beforeDelay >= 14_000L && beforeDelay <= 28_000L);

            long afterDelay = MindfulLogic.randomRoamIntervalMs(true, i % 3, rng);
            assertTrue(afterDelay >= 7_000L && afterDelay <= 16_000L);

            int sizeDp = MindfulLogic.randomRoamBotSizeDp(i % 3, rng);
            assertTrue(sizeDp >= 64 && sizeDp <= 98);
        }
        for (boolean s : seen) {
            assertTrue(s);
        }
    }

    @Test
    public void defocusBot_staysOutsideAndIsBigger() {
        java.util.Random rng = new java.util.Random(7L);
        for (int i = 0; i < 100; i++) {
            int defocus = MindfulLogic.randomRoamBotSizeDp(true, i % 3, rng);
            int calm = MindfulLogic.randomRoamBotSizeDp(false, i % 3, rng);
            assertTrue(defocus >= 92 && defocus <= 136);
            assertTrue(calm >= 72 && calm <= 98);
            long gap = MindfulLogic.randomOutsideGapMs(rng);
            assertTrue(gap >= 1_200L && gap <= 3_000L);
        }
        assertTrue(MindfulLogic.shouldStayOutside(true, 0));
        assertTrue(MindfulLogic.shouldStayOutside(true, MindfulLogic.OUTSIDE_ROUTINES_BEFORE_REST - 1));
        assertFalse(MindfulLogic.shouldStayOutside(true, MindfulLogic.OUTSIDE_ROUTINES_BEFORE_REST));
        assertFalse(MindfulLogic.shouldStayOutside(false, 0));
    }

    @Test
    public void contextExpression_selectsExpectedCuteBotMoods() {
        assertEquals(MindfulLogic.EXPR_DIZZY, MindfulLogic.selectContextExpression(0.2f, true, 14, 0));
        assertEquals(MindfulLogic.EXPR_PLEADING, MindfulLogic.selectContextExpression(1.0f, false, 14, 5));
        assertEquals(MindfulLogic.EXPR_WORRIED, MindfulLogic.selectContextExpression(0.85f, false, 14, 0));
        assertEquals(MindfulLogic.EXPR_SLEEPY, MindfulLogic.selectContextExpression(0.2f, false, 23, 0));
        assertEquals(MindfulLogic.EXPR_SLEEPY, MindfulLogic.selectContextExpression(0.2f, false, 2, 0));
        assertEquals(MindfulLogic.EXPR_PROUD, MindfulLogic.selectContextExpression(0.2f, false, 14, 3));
        assertEquals(MindfulLogic.EXPR_CURIOUS, MindfulLogic.selectContextExpression(0.55f, false, 14, 0));
        assertEquals(MindfulLogic.EXPR_NEUTRAL, MindfulLogic.selectContextExpression(0.1f, false, 14, 0));
    }

    @Test
    public void antiDoomscroll_frictionLadderReelsAndEnergyWorkCleanly() {
        // Friction stage escalates 1 -> 2 -> 3
        assertEquals(1, MindfulLogic.snoozeFrictionStage(0));
        assertEquals(2, MindfulLogic.snoozeFrictionStage(1));
        assertEquals(3, MindfulLogic.snoozeFrictionStage(2));
        assertEquals(3, MindfulLogic.snoozeFrictionStage(5));

        // Finite reel grants: +3 -> +2 -> 0 (with 3m / 2m silent failsafes)
        assertEquals(3, MindfulLogic.snoozeGrantReels(0));
        assertEquals(2, MindfulLogic.snoozeGrantReels(1));
        assertEquals(0, MindfulLogic.snoozeGrantReels(2));
        assertEquals(180_000L, MindfulLogic.snoozeFailsafeMs(1));
        assertEquals(120_000L, MindfulLogic.snoozeFailsafeMs(2));

        // CuteBot Energy drain & recovery clamped to [10, 100]
        assertEquals(65, MindfulLogic.drainEnergy(100, MindfulLogic.ENERGY_SNOOZE_COST));
        assertEquals(30, MindfulLogic.drainEnergy(65, MindfulLogic.ENERGY_SNOOZE_COST));
        assertEquals(10, MindfulLogic.drainEnergy(30, MindfulLogic.ENERGY_SNOOZE_COST));
        assertEquals(50, MindfulLogic.recoverEnergy(30, MindfulLogic.ENERGY_BREAK_RECOVERY));
        assertEquals(100, MindfulLogic.recoverEnergy(90, MindfulLogic.ENERGY_BREAK_RECOVERY));

        // Mental math challenge generator produces valid sums
        java.util.Random rng = new java.util.Random(123L);
        for (int i = 0; i < 30; i++) {
            int[] m = MindfulLogic.generateMathChallenge(rng);
            assertEquals(m[0] + m[1], m[2]);
            assertTrue(m[0] >= 12 && m[0] <= 29);
            assertTrue(m[1] >= 13 && m[1] <= 37);
        }

        // Mindful Break strictly locks IG/YT until end time (never acts as a snooze)
        assertTrue(MindfulLogic.isBreakLockActive(10_000L, 9_999L));
        assertFalse(MindfulLogic.isBreakLockActive(10_000L, 10_000L));
        assertFalse(MindfulLogic.isBreakLockActive(0L, 10_000L));
    }

    @Test
    public void jitaiAndForgivingStreak_followEvidenceSpec() {
        // 5:00 AM logical day reset stops midnight reset gaming
        assertEquals("2026-12-20", MindfulLogic.logicalDayKey(java.time.LocalDateTime.of(2026, 12, 21, 1, 30)));
        assertEquals("2026-12-21", MindfulLogic.logicalDayKey(java.time.LocalDateTime.of(2026, 12, 21, 5, 0)));

        // Late-night window (11PM - 6AM) & Stage 0 Pre-Entry rules (4m rapid bounce window)
        assertTrue(MindfulLogic.isLateNightWindow(23));
        assertTrue(MindfulLogic.isLateNightWindow(2));
        assertFalse(MindfulLogic.isLateNightWindow(14));
        assertTrue(MindfulLogic.shouldShowPreEntryCard(false, 42_000L));   // 42s < 4m
        assertTrue(MindfulLogic.shouldShowPreEntryCard(false, 200_000L));  // 3m20s < 4m
        assertFalse(MindfulLogic.shouldShowPreEntryCard(false, 250_000L)); // 4m10s >= 4m
        assertTrue(MindfulLogic.shouldShowPreEntryCard(true, 999_999L));   // late night
        assertEquals(30, MindfulLogic.clampPreEntryDelaySeconds(0));
        assertEquals(5, MindfulLogic.clampPreEntryDelaySeconds(2));
        assertEquals(30, MindfulLogic.clampPreEntryDelaySeconds(30));
        assertEquals(120, MindfulLogic.clampPreEntryDelaySeconds(300));

        // Honest exit requires >= 3m away
        assertFalse(MindfulLogic.isHonestMindfulExit(1000L, 60_000L));
        assertTrue(MindfulLogic.isHonestMindfulExit(1000L, 181_000L));

        // Escalating Weak-ILM cooldown wall: 15m -> 30m -> 60m
        assertEquals(15 * 60_000L, MindfulLogic.cooldownWallDurationMs(1));
        assertEquals(30 * 60_000L, MindfulLogic.cooldownWallDurationMs(2));
        assertEquals(60 * 60_000L, MindfulLogic.cooldownWallDurationMs(3));

        // Fast swipe burst: >=5 swipes with <4s gaps within 30s
        assertTrue(MindfulLogic.isFastSwipeBurst(
                Arrays.asList(1000L, 3000L, 5000L, 7000L, 9000L), 10_000L));
        assertFalse(MindfulLogic.isFastSwipeBurst(
                Arrays.asList(1000L, 8000L, 15000L, 22000L, 29000L), 30_000L));

        // Forgiving streak freeze bridges a single rough day without wiping to 0
        var days = Arrays.asList(
                new DailyCount("2026-12-21", 2, 1), // under limit (10)
                new DailyCount("2026-12-20", 12, 0), // 1 rough day -> bridged by freeze!
                new DailyCount("2026-12-19", 3, 2)  // under limit
        );
        assertEquals(1, MindfulLogic.streakWithFreeze(days, LocalDate.parse("2026-12-21"), 10, 0));
        assertEquals(3, MindfulLogic.streakWithFreeze(days, LocalDate.parse("2026-12-21"), 10, 1));
    }

    @Test
    public void honestExitAndSnoozeExpiry_rulesHold() {
        // Spark is only honest when the user stays away >= 3 minutes
        assertFalse(MindfulLogic.isHonestMindfulExit(1_000L, 5_000L));
        assertTrue(MindfulLogic.isHonestMindfulExit(1_000L, 1_000L + MindfulLogic.HONEST_EXIT_WINDOW_MS));
    }

    @Test
    public void bedtimeSchedule_handlesDaytimeWindow() {
        // 09:00 -> 17:00 daytime focus window
        assertFalse(PrefsHelper.isHourInSchedule(8, 9, 17));
        assertTrue(PrefsHelper.isHourInSchedule(9, 9, 17));
        assertTrue(PrefsHelper.isHourInSchedule(16, 9, 17));
        assertFalse(PrefsHelper.isHourInSchedule(17, 9, 17));
    }

    @Test
    public void pillVisibilityResync_andYoutubeShortIdentityFilter_workAccurately() {
        // If local cache thinks pill is visible, but overlay service restarted (actual=false), MUST resend!
        assertTrue(MindfulLogic.shouldResendPillVisibility(true, false, true));
        assertFalse(MindfulLogic.shouldResendPillVisibility(true, true, true));
        assertFalse(MindfulLogic.shouldResendPillVisibility(false, false, false));
        assertTrue(MindfulLogic.shouldResendPillVisibility(false, true, false));

        // YouTube Shorts identity filter keeps real creator/title/subscribe labels and rejects UI chrome
        assertTrue(MindfulLogic.isStableYoutubeShortIdentityText("@Fireship"));
        assertTrue(MindfulLogic.isStableYoutubeShortIdentityText("Subscribe to @TechChannel"));
        assertTrue(MindfulLogic.isStableYoutubeShortIdentityText("How Android Accessibility works #shorts"));
        assertFalse(MindfulLogic.isStableYoutubeShortIdentityText("Shorts"));
        assertFalse(MindfulLogic.isStableYoutubeShortIdentityText("Subscribe"));
        assertFalse(MindfulLogic.isStableYoutubeShortIdentityText("Like this video along with 12K other people"));
        assertFalse(MindfulLogic.isStableYoutubeShortIdentityText("View 456 comments"));
        assertFalse(MindfulLogic.isStableYoutubeShortIdentityText("12K"));
        assertFalse(MindfulLogic.isStableYoutubeShortIdentityText("4.2M"));
        assertFalse(MindfulLogic.isStableYoutubeShortIdentityText("0:15"));
    }

    @Test
    public void specGaps_burstB_repeatedVisits_nightWindowKey_andHoldDurationWork() {
        // Burst B: 10 transitions spread across 2 minutes (not Burst A, which requires <4s gaps in 30s)
        var tenInTwoMin = Arrays.asList(
                10_000L, 20_000L, 30_000L, 40_000L, 50_000L,
                60_000L, 70_000L, 80_000L, 90_000L, 100_000L);
        assertTrue(MindfulLogic.isFastSwipeBurst(tenInTwoMin, 110_000L));

        // Repeated visits (>=3 in 15m) triggers Stage 0 Pre-Entry even when msSinceExit > 4m
        assertTrue(MindfulLogic.shouldShowPreEntryCard(false, 300_000L, 3));
        assertFalse(MindfulLogic.shouldShowPreEntryCard(false, 300_000L, 2));

        // 12s hold during daytime burst vs 10s normal hold
        assertEquals(12_000L, MindfulLogic.firstSnoozeHoldDurationMs(true));
        assertEquals(10_000L, MindfulLogic.firstSnoozeHoldDurationMs(false));

        // Configurable night window & stable nightWindowKey across 05:00 reset
        assertTrue(MindfulLogic.isHourInWindow(23, 22, 6));
        assertTrue(MindfulLogic.isHourInWindow(5, 22, 6));
        assertFalse(MindfulLogic.isHourInWindow(6, 22, 6));
        String beforeFive = MindfulLogic.nightWindowKey(java.time.LocalDateTime.of(2026, 12, 21, 4, 50), 23, 6);
        String afterFive = MindfulLogic.nightWindowKey(java.time.LocalDateTime.of(2026, 12, 21, 5, 10), 23, 6);
        String elevenPmPrev = MindfulLogic.nightWindowKey(java.time.LocalDateTime.of(2026, 12, 20, 23, 30), 23, 6);
        assertEquals(elevenPmPrev, beforeFive);
        assertEquals(elevenPmPrev, afterFive);
    }

    @Test
    public void configurableSnoozes_limitIncreaseReset_nightCooldown_andSlipRecoveryWork() {
        // Configurable snooze grants & clamping
        assertEquals(3, MindfulLogic.clampSnooze1Reels(0));
        assertEquals(8, MindfulLogic.clampSnooze1Reels(8));
        assertEquals(20, MindfulLogic.clampSnooze1Reels(99));
        assertEquals(2, MindfulLogic.clampSnooze2Reels(0));
        assertEquals(5, MindfulLogic.clampSnooze2Reels(5));
        assertEquals(15, MindfulLogic.clampSnooze2Reels(40));
        assertEquals(2, MindfulLogic.clampNightSnoozeReels(0));
        assertEquals(10, MindfulLogic.clampNightSnoozeReels(25));
        assertEquals(7, MindfulLogic.snoozeGrantReels(0, 7, 4));
        assertEquals(4, MindfulLogic.snoozeGrantReels(1, 7, 4));
        assertEquals(0, MindfulLogic.snoozeGrantReels(2, 7, 4));

        // Limit-increase detection triggers full snooze & cooldown reset
        assertTrue(MindfulLogic.wasAnyLimitIncreased(15, 25, 0, 0, 0, 0, 0, 0));
        assertTrue(MindfulLogic.wasAnyLimitIncreased(15, 15, 10, 20, 0, 0, 0, 0));
        assertTrue(MindfulLogic.wasAnyLimitIncreased(15, 15, 10, 0, 0, 0, 0, 0)); // disabled per-app cap
        assertTrue(MindfulLogic.wasAnyLimitIncreased(15, 15, 0, 0, 0, 0, 15, 30));
        assertFalse(MindfulLogic.wasAnyLimitIncreased(20, 15, 10, 5, 0, 0, 30, 15));
        assertFalse(MindfulLogic.wasAnyLimitIncreased(15, 15, 10, 10, 0, 0, 20, 20));

        // Night cooldown: 23:30 with 06:00 wake -> 6.5h; 05:55 -> <15m so falls back to 60m
        assertEquals(390 * 60_000L, MindfulLogic.nightCooldownDurationMs(
                java.time.LocalDateTime.of(2026, 12, 22, 23, 30), 6));
        assertEquals(60 * 60_000L, MindfulLogic.nightCooldownDurationMs(
                java.time.LocalDateTime.of(2026, 12, 23, 5, 55), 6));

        // Next-day slip recovery banner detects when a freeze bridged yesterday
        var days = Arrays.asList(
                new DailyCount("2026-12-22", 2, 1),
                new DailyCount("2026-12-21", 20, 0)
        );
        assertTrue(MindfulLogic.didFreezeSaveYesterday(days, LocalDate.parse("2026-12-22"), 15, 1));
        assertFalse(MindfulLogic.didFreezeSaveYesterday(days, LocalDate.parse("2026-12-22"), 15, 0));
        assertFalse(MindfulLogic.didFreezeSaveYesterday(days, LocalDate.parse("2026-12-22"), 25, 1));
    }

    @Test
    public void adaptiveStepDownCoach_andReplacementCatalog_workAccurately() {
        LocalDate today = LocalDate.parse("2026-12-25");

        // 2 consecutive completed days under limit of 50 -> recommends stepping down to 40 or 45
        var goodDays = Arrays.asList(
                new DailyCount("2026-12-24", 20, 15), // 35 < 50
                new DailyCount("2026-12-23", 18, 12)  // 30 < 50
        );
        MindfulLogic.StepDownRecommendation rec =
                MindfulLogic.computeStepDownRecommendation(goodDays, today, 50);
        org.junit.Assert.assertNotNull(rec);
        assertTrue(rec.recommendedLimit < 50 && rec.recommendedLimit >= MindfulLogic.MIN_TAPER_FLOOR);

        // Already at or below floor (10) with compliant days -> never recommends lowering further
        var floorDays = Arrays.asList(
                new DailyCount("2026-12-24", 5, 3), // 8 <= 10
                new DailyCount("2026-12-23", 4, 2)  // 6 <= 10
        );
        org.junit.Assert.assertNull(MindfulLogic.computeStepDownRecommendation(floorDays, today, 10));

        // 2 heavy slips in 5d -> auto-pause (no tightening proposed)
        var twoSlips = Arrays.asList(
                new DailyCount("2026-12-24", 45, 25), // 70 > 1.25 * 50 (62.5)
                new DailyCount("2026-12-23", 40, 25)  // 65 > 62.5
        );
        org.junit.Assert.assertNull(MindfulLogic.computeStepDownRecommendation(twoSlips, today, 50));

        // Replacement catalog picks trigger-matched categories and has 30 valid items
        assertEquals(com.scrollbuddy.app.utils.ReplacementCatalog.CAT_STRESS,
                com.scrollbuddy.app.utils.ReplacementCatalog.pickForContext(14, "Stressed", 0).category);
        assertEquals(com.scrollbuddy.app.utils.ReplacementCatalog.CAT_BOREDOM,
                com.scrollbuddy.app.utils.ReplacementCatalog.pickForContext(14, "Bored", 0).category);
        assertEquals(com.scrollbuddy.app.utils.ReplacementCatalog.CAT_NIGHT,
                com.scrollbuddy.app.utils.ReplacementCatalog.pickForContext(23, "Bored", 0).category);
        assertEquals(30, com.scrollbuddy.app.utils.ReplacementCatalog.getAll().size());
        for (com.scrollbuddy.app.utils.ReplacementCatalog.Item item : com.scrollbuddy.app.utils.ReplacementCatalog.getAll()) {
            assertFalse(item.title.isEmpty());
            assertFalse(item.targetUri.isEmpty());
        }
    }

    @Test
    public void hybridTaperMath_cushionOffer_offlinePool_andBanditReward_workAccurately() {
        // Median & percentile (robust to outliers)
        assertEquals(30, MindfulLogic.medianInt(Arrays.asList(20, 30, 200)));
        assertEquals(25, MindfulLogic.medianInt(Arrays.asList(10, 20, 30, 200)));
        assertEquals(20, MindfulLogic.percentileInt(Arrays.asList(10, 20, 30, 40, 200), 0.40));

        // Weekend multiplier clamped to [1.00, 1.35] & Late-Night sub-budget >= 3
        assertEquals(1.00f, MindfulLogic.weekendMultiplier(40, 30), 0.001f);
        assertEquals(1.25f, MindfulLogic.weekendMultiplier(40, 50), 0.001f);
        assertEquals(1.35f, MindfulLogic.weekendMultiplier(40, 90), 0.001f);
        assertEquals(3, MindfulLogic.lateNightSubBudget(10));
        assertEquals(10, MindfulLogic.lateNightSubBudget(50));

        // 7-day consistency rate (days in target / recorded days)
        LocalDate today = LocalDate.parse("2026-12-25");
        var weekDays = Arrays.asList(
                new DailyCount("2026-12-24", 15, 10), // 25 <= 30
                new DailyCount("2026-12-23", 20, 15), // 35 > 30
                new DailyCount("2026-12-22", 12, 8)   // 20 <= 30
        );
        int[] cons = MindfulLogic.consistencyInWindow(weekDays, today, 30, 7);
        assertEquals(2, cons[0]);
        assertEquals(3, cons[1]);

        // Sustained relapse cluster (>=3 heavy slips in 5d) -> STATE_CUSHION_OFFER
        var relapseDays = Arrays.asList(
                new DailyCount("2026-12-24", 35, 25), // 60 > 37.5
                new DailyCount("2026-12-23", 30, 20), // 50 > 37.5
                new DailyCount("2026-12-22", 28, 22)  // 50 > 37.5
        );
        MindfulLogic.StepDownRecommendation cushion =
                MindfulLogic.computeStepDownRecommendation(relapseDays, today, 30, 10, false);
        org.junit.Assert.assertNotNull(cushion);
        assertEquals(MindfulLogic.StepDownRecommendation.STATE_CUSHION_OFFER, cushion.state);
        assertTrue(cushion.recommendedLimit > 30);

        // Off-Routine Pause suppresses proposals
        org.junit.Assert.assertNull(
                MindfulLogic.computeStepDownRecommendation(relapseDays, today, 30, 10, true));

        // Offline filtering only returns offline-ready items; late-night filtering returns night-safe items
        var offlinePool = com.scrollbuddy.app.utils.ReplacementCatalog.getEligiblePool(
                com.scrollbuddy.app.utils.ReplacementCatalog.CAT_STRESS, false, false);
        assertFalse(offlinePool.isEmpty());
        for (com.scrollbuddy.app.utils.ReplacementCatalog.Item it : offlinePool) {
            assertTrue(it.offlineReady);
        }
        var nightPool = com.scrollbuddy.app.utils.ReplacementCatalog.getEligiblePool(
                com.scrollbuddy.app.utils.ReplacementCatalog.CAT_BOREDOM, true, true);
        assertFalse(nightPool.isEmpty());
        for (com.scrollbuddy.app.utils.ReplacementCatalog.Item it : nightPool) {
            assertTrue(it.nightSafe);
        }

        // Bandit composite reward & Beta sampler bounds
        assertEquals(0.0, com.scrollbuddy.app.utils.ReplacementBandit.computeCompositeReward(false, false), 0.001);
        assertEquals(0.25, com.scrollbuddy.app.utils.ReplacementBandit.computeCompositeReward(true, false), 0.001);
        assertEquals(0.75, com.scrollbuddy.app.utils.ReplacementBandit.computeCompositeReward(false, true), 0.001);
        assertEquals(1.00, com.scrollbuddy.app.utils.ReplacementBandit.computeCompositeReward(true, true), 0.001);
        java.util.Random rng = new java.util.Random(99L);
        for (int i = 0; i < 40; i++) {
            double s = com.scrollbuddy.app.utils.ReplacementBandit.sampleBeta(1.5, 1.5, rng);
            assertTrue(s >= 0.0 && s <= 1.0);
        }
    }
}
