package com.scrollbuddy.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.scrollbuddy.app.data.DailyCount;
import com.scrollbuddy.app.utils.PrefsHelper;

import org.junit.Test;

public class ScrollBuddyLogicTest {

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
    public void bedtimeSchedule_handlesDaytimeWindow() {
        // 09:00 -> 17:00 daytime focus window
        assertFalse(PrefsHelper.isHourInSchedule(8, 9, 17));
        assertTrue(PrefsHelper.isHourInSchedule(9, 9, 17));
        assertTrue(PrefsHelper.isHourInSchedule(16, 9, 17));
        assertFalse(PrefsHelper.isHourInSchedule(17, 9, 17));
    }
}
