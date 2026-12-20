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
        assertEquals(0, MindfulLogic.nextRoamingRoutine(7));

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
    public void bedtimeSchedule_handlesDaytimeWindow() {
        // 09:00 -> 17:00 daytime focus window
        assertFalse(PrefsHelper.isHourInSchedule(8, 9, 17));
        assertTrue(PrefsHelper.isHourInSchedule(9, 9, 17));
        assertTrue(PrefsHelper.isHourInSchedule(16, 9, 17));
        assertFalse(PrefsHelper.isHourInSchedule(17, 9, 17));
    }
}
