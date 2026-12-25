package com.scrollbuddy.app.utils;

import android.content.Context;
import android.content.SharedPreferences;

import java.time.LocalTime;
import java.time.LocalDate;

public class PrefsHelper {

    private static final String PREFS_NAME = "SCROLLBUDDY_prefs";
    private static final String KEY_DAILY_LIMIT = "daily_limit";
    private static final String KEY_PLAN_START = "gradual_start_day";
    private static final String KEY_PLAN_TARGET = "gradual_target";
    private static final String KEY_PLAN_STEP = "gradual_step";
    private static final String KEY_PLAN_INTERVAL = "gradual_interval";
    private static final String KEY_PLAN_PAUSED = "gradual_paused_day";
    private static final String KEY_LEGACY_LIMIT = "legacy_daily_limit";
    private static final String KEY_LIMIT_DAY = "daily_limit_on_";
    private static final String KEY_IG_LIMIT = "instagram_limit";
    private static final String KEY_YT_LIMIT = "youtube_limit";
    private static final String KEY_FLOATING_OVERLAY_ENABLED = "floating_overlay_enabled";
    private static final String KEY_PILL_ONLY_SHORT_FORM = "pill_only_short_form";
    private static final String KEY_DEBUG_MODE_ENABLED = "debug_mode_enabled";
    private static final String KEY_LAST_NOTIFIED_DATE = "last_notified_date";
    private static final String KEY_OVERLAY_X = "overlay_x";
    private static final String KEY_OVERLAY_Y = "overlay_y";
    private static final String KEY_LIMIT_SHIELD_ENABLED = "limit_shield_enabled";
    private static final String KEY_LIMIT_SHIELD_SNOOZE_UNTIL = "limit_shield_snooze_until";
    private static final String KEY_SHIELD_MESSAGE_INDEX = "shield_message_index";

    // New 5-pillar preferences
    private static final String KEY_BOT_STYLE = "bot_style";
    private static final String KEY_HAPTICS_ENABLED = "haptics_enabled";
    private static final String KEY_STRICT_MODE_ENABLED = "strict_mode_enabled";
    private static final String KEY_FOCUS_MODE_MANUAL = "focus_mode_manual";
    private static final String KEY_BEDTIME_ENABLED = "bedtime_enabled";
    private static final String KEY_BEDTIME_START_HOUR = "bedtime_start_hour";
    private static final String KEY_BEDTIME_END_HOUR = "bedtime_end_hour";
    private static final String KEY_CUSTOM_ALTERNATIVE = "custom_alternative";
    private static final String KEY_HOURLY_PREFIX = "hourly_scrolls_";
    private static final String KEY_WATCH_SECONDS_PREFIX = "watch_seconds_";
    private static final String KEY_DAILY_TIME_LIMIT_MINUTES = "daily_time_limit_minutes";
    private static final String KEY_RESET_VERSION = "reset_version";

    public static final int DEFAULT_DAILY_LIMIT = 50;

    public static final int BOT_STYLE_PEARL = 0;
    public static final int BOT_STYLE_CAT = 1;
    public static final int BOT_STYLE_CYBER = 2;
    public static final int BOT_STYLE_CLOUD = 3;
    public static final int BOT_STYLE_BUNNY = 4, BOT_STYLE_FROG = 5,
            BOT_STYLE_FOX = 6, BOT_STYLE_PIXEL = 7;
    public static final int BOT_STYLE_MOCHI = 8, BOT_STYLE_AXOLOTL = 9,
            BOT_STYLE_MUSHROOM = 10;
    public static int validBotStyle(int value) { return value >= 0 && value <= 10 ? value : BOT_STYLE_PEARL; }
    public static int validAccessory(int value) { return value >= 0 && value <= 8 ? value : 0; }
    public int getBotAccessory() { return validAccessory(prefs.getInt("bot_accessory", 0)); }
    public void setBotAccessory(int value) { prefs.edit().putInt("bot_accessory", validAccessory(value)).apply(); }
    public void startMindfulBreak(long endMs) {
        // Real-world break must LOCK social apps — never act as a snooze!
        prefs.edit()
                .putLong("mindful_break_end", endMs)
                .putLong(KEY_LIMIT_SHIELD_SNOOZE_UNTIL, 0L)
                .putInt("snooze_reels_remaining", 0)
                .apply();
    }
    public long getMindfulBreakEnd() { return prefs.getLong("mindful_break_end", 0); }
    public boolean isMindfulBreakActive(long nowMs) {
        return MindfulLogic.isBreakLockActive(getMindfulBreakEnd(), nowMs);
    }
    public int settleMindfulBreak(long now) {
        long end = getMindfulBreakEnd();
        int count = prefs.getInt("completed_mindful_breaks", 0);
        if (end > 0 && now >= end) {
            count++;
            prefs.edit().remove("mindful_break_end").putInt("completed_mindful_breaks", count).apply();
            recoverBotEnergy(com.scrollbuddy.app.data.AppDatabase.getTodayDateString(),
                    MindfulLogic.ENERGY_BREAK_RECOVERY);
        }
        return count;
    }

    public int getSnoozesUsedToday(String today) {
        return prefs.getInt("snoozes_used_" + today, 0);
    }

    public int incrementSnoozesUsedToday(String today) {
        int next = getSnoozesUsedToday(today) + 1;
        prefs.edit().putInt("snoozes_used_" + today, next).apply();
        return next;
    }

    public int getSnoozeReelsRemaining() {
        return Math.max(0, prefs.getInt("snooze_reels_remaining", 0));
    }

    public int getSnooze1Reels() {
        return MindfulLogic.clampSnooze1Reels(
                prefs.getInt("snooze_1_reels", MindfulLogic.SNOOZE_1_REELS));
    }

    public void setSnooze1Reels(int count) {
        prefs.edit().putInt("snooze_1_reels", MindfulLogic.clampSnooze1Reels(count)).apply();
    }

    public int getSnooze2Reels() {
        return MindfulLogic.clampSnooze2Reels(
                prefs.getInt("snooze_2_reels", MindfulLogic.SNOOZE_2_REELS));
    }

    public void setSnooze2Reels(int count) {
        prefs.edit().putInt("snooze_2_reels", MindfulLogic.clampSnooze2Reels(count)).apply();
    }

    public int getNightSnoozeReels() {
        return MindfulLogic.clampNightSnoozeReels(
                prefs.getInt("night_snooze_reels", MindfulLogic.NIGHT_SNOOZE_REELS));
    }

    public void setNightSnoozeReels(int count) {
        prefs.edit().putInt("night_snooze_reels", MindfulLogic.clampNightSnoozeReels(count)).apply();
    }

    public void setSnoozeReelsRemaining(int count) {
        prefs.edit().putInt("snooze_reels_remaining", Math.max(0, count)).apply();
    }

    public int consumeSnoozeReel() {
        int cur = getSnoozeReelsRemaining();
        int next = Math.max(0, cur - 1);
        prefs.edit().putInt("snooze_reels_remaining", next).apply();
        return next;
    }

    /**
     * A micro-snooze is active only while granted reels remain AND the silent time failsafe
     * (3m / 2m) has not elapsed. Expired or exhausted snoozes are cleared here so they can
     * never linger.
     */
    public boolean isSnoozeActive() {
        int reels = getSnoozeReelsRemaining();
        long until = getLimitShieldSnoozeUntil();
        long now = System.currentTimeMillis();
        if (reels > 0 && now < until) return true;
        if (reels > 0 || until > 0L || getActiveVeilMode() != 0) {
            prefs.edit()
                    .putInt("snooze_reels_remaining", 0)
                    .putLong(KEY_LIMIT_SHIELD_SNOOZE_UNTIL, 0L)
                    .putInt("active_veil_mode", 0)
                    .apply();
        }
        return false;
    }

    /** Honest exit credit: remember the exit now; pay Spark only if user stays away >= 3 min. */
    public void markPendingExit(long nowMs) {
        prefs.edit().putLong("pending_exit_ms", nowMs).apply();
    }

    /**
     * @param force true when the user re-enters Reels/Shorts (an early return forfeits the credit);
     *              false when only checking (keeps waiting until 3 minutes have passed).
     * @return true if Spark was credited.
     */
    public boolean settlePendingExit(long nowMs, boolean force) {
        long pending = prefs.getLong("pending_exit_ms", 0L);
        if (pending <= 0L) return false;
        boolean honest = MindfulLogic.isHonestMindfulExit(pending, nowMs);
        if (!honest && !force) return false;
        prefs.edit().remove("pending_exit_ms").apply();
        if (!honest) return false;
        addSparkPoints(MindfulLogic.SPARK_EXIT_REWARD);
        incrementHonestMindfulExits();
        recoverBotEnergy(com.scrollbuddy.app.data.AppDatabase.getTodayDateString(), 10);
        return true;
    }

    public long getSnoozeCooldownWallUntil() {
        return prefs.getLong("snooze_cooldown_wall_until", 0L);
    }

    public void setSnoozeCooldownWallUntil(long epochMs) {
        prefs.edit().putLong("snooze_cooldown_wall_until", epochMs).apply();
    }

    public int getBotEnergy(String today) {
        return Math.max(10, Math.min(100, prefs.getInt("bot_energy_" + today, 100)));
    }

    public int drainBotEnergy(String today, int cost) {
        int next = MindfulLogic.drainEnergy(getBotEnergy(today), cost);
        prefs.edit().putInt("bot_energy_" + today, next).apply();
        return next;
    }

    public int recoverBotEnergy(String today, int amount) {
        int next = MindfulLogic.recoverEnergy(getBotEnergy(today), amount);
        prefs.edit().putInt("bot_energy_" + today, next).apply();
        return next;
    }

    public void recordSnoozeReason(String reason) {
        if (reason == null || reason.isEmpty()) return;
        String key = "snooze_reason_" + reason.toLowerCase(java.util.Locale.US).replace(" ", "_");
        prefs.edit().putInt(key, prefs.getInt(key, 0) + 1)
                .putString("last_snooze_reason", reason)
                .apply();
    }

    /** Logical day key resetting at 5:00 AM (prevents late-night midnight reset gaming). */
    public String getLogicalDayKey() {
        return MindfulLogic.logicalDayKey(java.time.LocalDateTime.now());
    }

    public String getAffirmationPhrase() {
        String saved = prefs.getString("affirmation_phrase", "").trim();
        return saved.isEmpty() ? "I protect my focus and rest" : saved;
    }

    public void setAffirmationPhrase(String phrase) {
        String clean = phrase != null ? phrase.trim() : "";
        prefs.edit().putString("affirmation_phrase",
                clean.isEmpty() ? "I protect my focus and rest" : clean).apply();
    }

    public int getCooldownBreachesToday(String dayKey) {
        return prefs.getInt("cooldown_breaches_" + dayKey, 0);
    }

    public int incrementCooldownBreachesToday(String dayKey) {
        int next = getCooldownBreachesToday(dayKey) + 1;
        prefs.edit().putInt("cooldown_breaches_" + dayKey, next).apply();
        return next;
    }

    private String currentWeekKey() {
        java.time.LocalDate now = java.time.LocalDate.now();
        java.time.temporal.WeekFields wf = java.time.temporal.WeekFields.ISO;
        return now.get(wf.weekBasedYear()) + "-W" + now.get(wf.weekOfWeekBasedYear());
    }

    public int getSpecificReelPassesUsedThisWeek() {
        return prefs.getInt("specific_reel_passes_" + currentWeekKey(), 0);
    }

    public int incrementSpecificReelPassesUsedThisWeek() {
        String key = "specific_reel_passes_" + currentWeekKey();
        int next = prefs.getInt(key, 0) + 1;
        prefs.edit().putInt(key, next).apply();
        return next;
    }

    public long getLastShortExitMs() {
        return prefs.getLong("last_short_exit_ms", 0L);
    }

    public void setLastShortExitMs(long epochMs) {
        prefs.edit().putLong("last_short_exit_ms", epochMs).apply();
    }

    public int getShortVisitsToday(String dayKey) {
        return prefs.getInt("short_visits_" + dayKey, 0);
    }

    public int incrementShortVisitsToday(String dayKey) {
        int next = getShortVisitsToday(dayKey) + 1;
        prefs.edit().putInt("short_visits_" + dayKey, next).apply();
        return next;
    }

    public int getSparkPoints() {
        return prefs.getInt("spark_points", 0);
    }

    public int addSparkPoints(int delta) {
        int next = Math.max(0, getSparkPoints() + delta);
        prefs.edit().putInt("spark_points", next).apply();
        return next;
    }

    public int getHonestMindfulExits() {
        return prefs.getInt("honest_mindful_exits", 0);
    }

    public void incrementHonestMindfulExits() {
        prefs.edit().putInt("honest_mindful_exits", getHonestMindfulExits() + 1).apply();
    }

    public int getStreakFreezesAvailable() {
        return Math.max(0, prefs.getInt("streak_freezes_available", 1));
    }

    public void setStreakFreezesAvailable(int count) {
        prefs.edit().putInt("streak_freezes_available", Math.max(0, Math.min(3, count))).apply();
    }

    public boolean isBedtimeMonkModeEnabled() {
        return prefs.getBoolean("bedtime_monk_mode_enabled", false);
    }

    public void setBedtimeMonkModeEnabled(boolean enabled) {
        prefs.edit().putBoolean("bedtime_monk_mode_enabled", enabled).apply();
    }

    public boolean isPreEntryGateEnabled() {
        return prefs.getBoolean("pre_entry_gate_enabled", true);
    }

    public void setPreEntryGateEnabled(boolean enabled) {
        prefs.edit().putBoolean("pre_entry_gate_enabled", enabled).apply();
    }

    public int getPreEntryDelaySeconds() {
        return MindfulLogic.clampPreEntryDelaySeconds(
                prefs.getInt("pre_entry_delay_seconds", MindfulLogic.DEFAULT_PRE_ENTRY_DELAY_SECONDS));
    }

    public void setPreEntryDelaySeconds(int seconds) {
        prefs.edit().putInt("pre_entry_delay_seconds", MindfulLogic.clampPreEntryDelaySeconds(seconds)).apply();
    }

    /** Alternates 0=START, 1=CENTER, 2=END to defeat thumb muscle memory on the ghost snooze link. */
    public int nextPolymorphicAlignment() {
        int cur = prefs.getInt("shield_ghost_align", 0);
        int next = (cur + 1) % 3;
        prefs.edit().putInt("shield_ghost_align", next).apply();
        return cur % 3;
    }

    /** Cycles Snooze 2 semantic mode (0=Value Typing, 1=Next-Action Swipe, 2=Attempt Mirror + Path). */
    public int nextSemanticMode() {
        int cur = prefs.getInt("snooze2_semantic_mode", 0);
        int next = (cur + 1) % 3;
        prefs.edit().putInt("snooze2_semantic_mode", next).apply();
        return cur % 3;
    }

    public int getActiveVeilMode() {
        return prefs.getInt("active_veil_mode", 0); // 0=none, 1=vignette15, 2=dimBlur45, 3=warmAmber45
    }

    public void setActiveVeilMode(int mode) {
        prefs.edit().putInt("active_veil_mode", mode).apply();
    }

    /** Clears today's active snoozes, cooldown wall, veil, break lock, and restores bot energy on Reset Today. */
    public void resetTodaySessionState(String today, String logicalDay) {
        prefs.edit()
                .putLong(KEY_LIMIT_SHIELD_SNOOZE_UNTIL, 0L)
                .putInt("snooze_reels_remaining", 0)
                .putInt("active_veil_mode", 0)
                .putLong("snooze_cooldown_wall_until", 0L)
                .putInt("snoozes_used_" + logicalDay, 0)
                .putInt("cooldown_breaches_" + logicalDay, 0)
                .putLong("mindful_break_end", 0L)
                .putLong("last_burst_active_ms", 0L)
                .putBoolean("night_snooze_used_" + getCurrentNightWindowKey(), false)
                .putInt("bot_energy_" + today, 100)
                .apply();
    }

    /** Resets all snoozes, cooldown wall, night grant, veil, burst state & energy when user increases a limit. */
    public void resetSnoozeAndCooldownState(String today, String logicalDay, String nightKey) {
        prefs.edit()
                .putLong(KEY_LIMIT_SHIELD_SNOOZE_UNTIL, 0L)
                .putInt("snooze_reels_remaining", 0)
                .putInt("active_veil_mode", 0)
                .putLong("snooze_cooldown_wall_until", 0L)
                .putInt("snoozes_used_" + logicalDay, 0)
                .putInt("cooldown_breaches_" + logicalDay, 0)
                .putLong("last_burst_active_ms", 0L)
                .putString(KEY_LAST_NOTIFIED_DATE, "")
                .putBoolean("night_snooze_used_" + nightKey, false)
                .putInt("bot_energy_" + today, 100)
                .apply();
    }

    /**
     * Spec §5 Stage 5: After a daytime cooldown expires, return to a fresh Snooze 1 -> Snooze 2
     * cycle while keeping `cooldown_breaches_<logicalDay>` so the next cooldown escalates 15->30->60m.
     */
    public void resetSnoozeCycleAfterCooldown(String logicalDay) {
        prefs.edit()
                .putInt("snoozes_used_" + logicalDay, 0)
                .putLong("snooze_cooldown_wall_until", 0L)
                .apply();
    }

    private final SharedPreferences prefs;

    public PrefsHelper(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public int getDailyLimit() {
        GradualLimitPlan plan = getGradualPlan();
        return plan == null ? prefs.getInt(KEY_DAILY_LIMIT, DEFAULT_DAILY_LIMIT)
                : plan.limitOn(LocalDate.now().toEpochDay());
    }

    /** Manual changes replace any active schedule. */
    public void setDailyLimit(int limit) {
        int old = getDailyLimit();
        int next = Math.max(1, limit);
        SharedPreferences.Editor edit = prefs.edit();
        if (!prefs.contains(KEY_LEGACY_LIMIT)) edit.putInt(KEY_LEGACY_LIMIT, old);
        clearPlan(edit);
        edit.putInt(KEY_DAILY_LIMIT, next);
        updateRecordedLimitToday(edit, next);
        edit.apply();
    }

    public GradualLimitPlan getGradualPlan() {
        if (!prefs.contains(KEY_PLAN_START)) return null;
        GradualLimitPlan plan = new GradualLimitPlan(
                prefs.getInt(KEY_DAILY_LIMIT, DEFAULT_DAILY_LIMIT),
                prefs.getInt(KEY_PLAN_TARGET, 1), prefs.getInt(KEY_PLAN_STEP, 1),
                prefs.getInt(KEY_PLAN_INTERVAL, 1), prefs.getLong(KEY_PLAN_START, 0),
                prefs.getLong(KEY_PLAN_PAUSED, GradualLimitPlan.NOT_PAUSED));
        return plan.isValid() ? plan : null;
    }

    public boolean startGradualPlan(int target, int step, int intervalDays) {
        long today = LocalDate.now().toEpochDay();
        int start = getDailyLimit();
        GradualLimitPlan plan = new GradualLimitPlan(start, target, step, intervalDays,
                today, GradualLimitPlan.NOT_PAUSED);
        if (!plan.isValid()) return false;
        SharedPreferences.Editor edit = prefs.edit();
        if (!prefs.contains(KEY_LEGACY_LIMIT)) edit.putInt(KEY_LEGACY_LIMIT, start);
        edit.putInt(KEY_DAILY_LIMIT, start).putLong(KEY_PLAN_START, today)
                .putInt(KEY_PLAN_TARGET, target).putInt(KEY_PLAN_STEP, step)
                .putInt(KEY_PLAN_INTERVAL, intervalDays).remove(KEY_PLAN_PAUSED);
        updateRecordedLimitToday(edit, start);
        edit.apply();
        return true;
    }

    public void setGradualPlanPaused(boolean paused) {
        GradualLimitPlan plan = getGradualPlan();
        if (plan == null || plan.isPaused() == paused) return;
        long today = LocalDate.now().toEpochDay();
        GradualLimitPlan updated = paused ? plan.pause(today) : plan.resume(today);
        prefs.edit().putLong(KEY_PLAN_START, updated.startDay)
                .putLong(KEY_PLAN_PAUSED, updated.pausedDay).apply();
    }

    public void stopGradualPlan() {
        if (getGradualPlan() != null) setDailyLimit(getDailyLimit());
    }

    private static void clearPlan(SharedPreferences.Editor edit) {
        edit.remove(KEY_PLAN_START).remove(KEY_PLAN_TARGET).remove(KEY_PLAN_STEP)
                .remove(KEY_PLAN_INTERVAL).remove(KEY_PLAN_PAUSED);
    }

    private void updateRecordedLimitToday(SharedPreferences.Editor edit, int limit) {
        String key = KEY_LIMIT_DAY + LocalDate.now();
        if (prefs.contains(key)) edit.putInt(key, limit);
    }

    /** Preserve each recorded day's goal for streaks when the schedule changes. */
    public void recordDailyLimit(String date) {
        String key = KEY_LIMIT_DAY + date;
        if (!prefs.contains(key)) {
            GradualLimitPlan plan = getGradualPlan();
            int limit = getDailyLimit();
            if (plan != null) {
                try { limit = plan.limitOn(LocalDate.parse(date).toEpochDay()); }
                catch (java.time.format.DateTimeParseException ignored) { }
            }
            prefs.edit().putInt(key, limit).apply();
        }
    }

    /** Older records predate goal snapshots; use the goal at the first change. */
    public int getDailyLimitForDate(String date) {
        if (LocalDate.now().toString().equals(date)) return getDailyLimit();
        return prefs.getInt(KEY_LIMIT_DAY + date,
                prefs.getInt(KEY_LEGACY_LIMIT, prefs.getInt(KEY_DAILY_LIMIT, DEFAULT_DAILY_LIMIT)));
    }

    public int getInstagramLimit() {
        return prefs.getInt(KEY_IG_LIMIT, 0); // 0 = use combined limit
    }

    public void setInstagramLimit(int limit) {
        prefs.edit().putInt(KEY_IG_LIMIT, Math.max(0, limit)).apply();
    }

    public int getYoutubeLimit() {
        return prefs.getInt(KEY_YT_LIMIT, 0); // 0 = use combined limit
    }

    public void setYoutubeLimit(int limit) {
        prefs.edit().putInt(KEY_YT_LIMIT, Math.max(0, limit)).apply();
    }

    public boolean isFloatingOverlayEnabled() {
        return prefs.getBoolean(KEY_FLOATING_OVERLAY_ENABLED, false);
    }

    public void setFloatingOverlayEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_FLOATING_OVERLAY_ENABLED, enabled).apply();
    }

    public boolean isPillOnlyInShortForm() {
        return prefs.getBoolean(KEY_PILL_ONLY_SHORT_FORM, false);
    }

    public void setPillOnlyInShortForm(boolean onlyShortForm) {
        prefs.edit().putBoolean(KEY_PILL_ONLY_SHORT_FORM, onlyShortForm).apply();
    }

    public boolean isDebugModeEnabled() {
        return prefs.getBoolean(KEY_DEBUG_MODE_ENABLED, false);
    }

    public void setDebugModeEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_DEBUG_MODE_ENABLED, enabled).apply();
    }

    public String getLastNotifiedDate() {
        return prefs.getString(KEY_LAST_NOTIFIED_DATE, "");
    }

    public void setLastNotifiedDate(String date) {
        prefs.edit().putString(KEY_LAST_NOTIFIED_DATE, date).apply();
    }

    public int getOverlayX(int defaultX) {
        return prefs.getInt(KEY_OVERLAY_X, defaultX);
    }

    public boolean hasOverlayPosition() { return prefs.contains(KEY_OVERLAY_X) && prefs.contains(KEY_OVERLAY_Y); }
    public boolean isBotRoamingEnabled() { return prefs.getBoolean("bot_roaming_enabled", true); }
    public void setBotRoamingEnabled(boolean enabled) {
        prefs.edit().putBoolean("bot_roaming_enabled", enabled).apply();
    }
    public boolean isBotRoamingBeforeLimitEnabled() {
        return prefs.getBoolean("bot_roaming_before_limit_enabled", false);
    }
    public void setBotRoamingBeforeLimitEnabled(boolean enabled) {
        prefs.edit().putBoolean("bot_roaming_before_limit_enabled", enabled).apply();
    }

    public int getOverlayY(int defaultY) {
        return prefs.getInt(KEY_OVERLAY_Y, defaultY);
    }

    public void saveOverlayPosition(int x, int y) {
        prefs.edit()
                .putInt(KEY_OVERLAY_X, x)
                .putInt(KEY_OVERLAY_Y, y)
                .apply();
    }

    public boolean isLimitShieldEnabled() {
        return prefs.getBoolean(KEY_LIMIT_SHIELD_ENABLED, true);
    }

    public void setLimitShieldEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_LIMIT_SHIELD_ENABLED, enabled).apply();
    }

    public long getLimitShieldSnoozeUntil() {
        return prefs.getLong(KEY_LIMIT_SHIELD_SNOOZE_UNTIL, 0L);
    }

    public void setLimitShieldSnoozeUntil(long epochMs) {
        prefs.edit().putLong(KEY_LIMIT_SHIELD_SNOOZE_UNTIL, epochMs).apply();
    }

    public int nextShieldMessageIndex(int totalMessages) {
        int current = prefs.getInt(KEY_SHIELD_MESSAGE_INDEX, 0);
        int next = (current + 1) % Math.max(1, totalMessages);
        prefs.edit().putInt(KEY_SHIELD_MESSAGE_INDEX, next).apply();
        return current % Math.max(1, totalMessages);
    }

    public int getBotStyle() {
        return validBotStyle(prefs.getInt(KEY_BOT_STYLE, BOT_STYLE_PEARL));
    }

    public void setBotStyle(int style) {
        prefs.edit().putInt(KEY_BOT_STYLE, style).apply();
    }

    public static final int HAPTIC_GENTLE = 0;
    public static final int HAPTIC_STRONG = 1;
    public static final int HAPTIC_HARD = 2;

    public static int validHapticIntensity(int value) {
        return value >= HAPTIC_GENTLE && value <= HAPTIC_HARD ? value : HAPTIC_HARD;
    }

    public boolean isHapticsEnabled() {
        return prefs.getBoolean(KEY_HAPTICS_ENABLED, true);
    }

    public void setHapticsEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_HAPTICS_ENABLED, enabled).apply();
    }

    public int getHapticIntensity() {
        return validHapticIntensity(prefs.getInt("haptic_intensity", HAPTIC_HARD));
    }

    public void setHapticIntensity(int intensity) {
        prefs.edit().putInt("haptic_intensity", validHapticIntensity(intensity)).apply();
    }

    public boolean isStrictModeEnabled() {
        return prefs.getBoolean(KEY_STRICT_MODE_ENABLED, false);
    }

    public void setStrictModeEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_STRICT_MODE_ENABLED, enabled).apply();
    }

    public boolean isManualFocusModeActive() {
        return prefs.getBoolean(KEY_FOCUS_MODE_MANUAL, false);
    }

    public void setManualFocusModeActive(boolean active) {
        prefs.edit().putBoolean(KEY_FOCUS_MODE_MANUAL, active).apply();
    }

    public boolean isBedtimeScheduleEnabled() {
        return prefs.getBoolean(KEY_BEDTIME_ENABLED, false);
    }

    public void setBedtimeScheduleEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_BEDTIME_ENABLED, enabled).apply();
    }

    public int getBedtimeStartHour() {
        return prefs.getInt(KEY_BEDTIME_START_HOUR, 23); // 11 PM
    }

    public int getBedtimeEndHour() {
        return prefs.getInt(KEY_BEDTIME_END_HOUR, 6); // 6 AM
    }

    public void setBedtimeWindowHours(int startHour, int endHour) {
        prefs.edit()
                .putInt(KEY_BEDTIME_START_HOUR, ((startHour % 24) + 24) % 24)
                .putInt(KEY_BEDTIME_END_HOUR, ((endHour % 24) + 24) % 24)
                .apply();
    }

    public boolean isInNightWindowNow() {
        return MindfulLogic.isHourInWindow(
                java.time.LocalTime.now().getHour(),
                getBedtimeStartHour(),
                getBedtimeEndHour());
    }

    public String getCurrentNightWindowKey() {
        return MindfulLogic.nightWindowKey(
                java.time.LocalDateTime.now(),
                getBedtimeStartHour(),
                getBedtimeEndHour());
    }

    public boolean isNightSnoozeUsed(String nightKey) {
        return prefs.getBoolean("night_snooze_used_" + nightKey, false);
    }

    public void markNightSnoozeUsed(String nightKey) {
        prefs.edit().putBoolean("night_snooze_used_" + nightKey, true).apply();
    }

    /** Records a short-form visit timestamp and returns total visits within the last 15 minutes. */
    public int recordVisitAndCountIn15Min(long nowMs) {
        String raw = prefs.getString("recent_visit_timestamps", "");
        StringBuilder kept = new StringBuilder();
        int count = 0;
        if (!raw.isEmpty()) {
            for (String part : raw.split(",")) {
                try {
                    long ts = Long.parseLong(part.trim());
                    if (nowMs >= ts && nowMs - ts <= MindfulLogic.REPEATED_VISIT_WINDOW_MS) {
                        if (kept.length() > 0) kept.append(',');
                        kept.append(ts);
                        count++;
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }
        if (kept.length() > 0) kept.append(',');
        kept.append(nowMs);
        count++;
        prefs.edit().putString("recent_visit_timestamps", kept.toString()).apply();
        return count;
    }

    public void recordBurstActiveNow(long nowMs) {
        prefs.edit().putLong("last_burst_active_ms", nowMs).apply();
    }

    public boolean isDaytimeBurstActive(long nowMs) {
        long last = prefs.getLong("last_burst_active_ms", 0L);
        return last > 0L && nowMs >= last && (nowMs - last) <= 120_000L;
    }

    public void incrementWatchedClipsToday(String today) {
        String key = "watched_clips_" + today;
        prefs.edit().putInt(key, prefs.getInt(key, 0) + 1).apply();
    }

    public int getWatchedClipsToday(String today) {
        return prefs.getInt("watched_clips_" + today, 0);
    }

    public void recordInterventionShown() {
        prefs.edit().putInt("metric_interventions_shown", getInterventionsShown() + 1).apply();
    }

    public int getInterventionsShown() {
        return prefs.getInt("metric_interventions_shown", 0);
    }

    public void recordImmediateExit() {
        prefs.edit().putInt("metric_immediate_exits", getImmediateExits() + 1).apply();
    }

    public int getImmediateExits() {
        return prefs.getInt("metric_immediate_exits", 0);
    }

    public void recordChallengeStarted() {
        prefs.edit().putInt("metric_challenges_started", getChallengesStarted() + 1).apply();
    }

    public int getChallengesStarted() {
        return prefs.getInt("metric_challenges_started", 0);
    }

    public void recordChallengeCompleted() {
        prefs.edit().putInt("metric_challenges_completed", getChallengesCompleted() + 1).apply();
    }

    public int getChallengesCompleted() {
        return prefs.getInt("metric_challenges_completed", 0);
    }

    /** Full local data wipe preserving core permission/toggle preferences? No — clears all local stats/history/prefs cleanly. */
    public void clearAllLocalData() {
        boolean overlay = isFloatingOverlayEnabled();
        boolean shield = isLimitShieldEnabled();
        int limit = getDailyLimit();
        prefs.edit().clear()
                .putBoolean(KEY_FLOATING_OVERLAY_ENABLED, overlay)
                .putBoolean(KEY_LIMIT_SHIELD_ENABLED, shield)
                .putInt(KEY_DAILY_LIMIT, limit)
                .apply();
    }

    public void setBedtimeHours(int startHour, int endHour) {
        prefs.edit()
                .putInt(KEY_BEDTIME_START_HOUR, startHour % 24)
                .putInt(KEY_BEDTIME_END_HOUR, endHour % 24)
                .apply();
    }

    public boolean isFocusOrBedtimeActiveNow() {
        if (isManualFocusModeActive()) {
            return true;
        }
        if (!isBedtimeScheduleEnabled()) {
            return false;
        }
        int currentHour = LocalTime.now().getHour();
        return isHourInSchedule(currentHour, getBedtimeStartHour(), getBedtimeEndHour());
    }

    public String getCustomAlternative() {
        return prefs.getString(KEY_CUSTOM_ALTERNATIVE, "").trim();
    }

    public void setCustomAlternative(String text) {
        prefs.edit().putString(KEY_CUSTOM_ALTERNATIVE, text != null ? text.trim() : "").apply();
    }

    public void recordHourlyScroll() {
        int hour = LocalTime.now().getHour();
        String key = KEY_HOURLY_PREFIX + hour;
        int current = prefs.getInt(key, 0);
        prefs.edit().putInt(key, current + 1).apply();
    }

    public int getPeakScrollHour() {
        int bestHour = -1;
        int bestCount = 0;
        for (int h = 0; h < 24; h++) {
            int c = prefs.getInt(KEY_HOURLY_PREFIX + h, 0);
            if (c > bestCount) {
                bestCount = c;
                bestHour = h;
            }
        }
        return bestHour;
    }

    /** Returns the real 24-hour scroll count distribution stored on device. */
    public int[] getHourlyScrollCounts() {
        int[] counts = new int[24];
        for (int h = 0; h < 24; h++) {
            counts[h] = Math.max(0, prefs.getInt(KEY_HOURLY_PREFIX + h, 0));
        }
        return counts;
    }

    /** Returns recorded snooze trigger counts: [Bored, Stressed, Specific, Habit]. */
    public int[] getSnoozeReasonCounts() {
        return new int[]{
                Math.max(0, prefs.getInt("snooze_reason_bored", 0)),
                Math.max(0, prefs.getInt("snooze_reason_stressed", 0)),
                Math.max(0, prefs.getInt("snooze_reason_specific", 0)),
                Math.max(0, prefs.getInt("snooze_reason_habit", 0))
        };
    }

    public int getCompletedMindfulBreaks() {
        return Math.max(0, prefs.getInt("completed_mindful_breaks", 0));
    }

    public boolean isSlipRecoveryDismissedForDate(String date) {
        return date != null && date.equals(prefs.getString("slip_recovery_dismissed_date", ""));
    }

    public void markSlipRecoveryDismissedForDate(String date) {
        if (date != null) {
            prefs.edit().putString("slip_recovery_dismissed_date", date).apply();
        }
    }

    public boolean isTaperDismissedForDate(String date) {
        return date != null && date.equals(prefs.getString("taper_coach_dismissed_date", ""));
    }

    public void markTaperDismissedForDate(String date) {
        if (date != null) {
            prefs.edit().putString("taper_coach_dismissed_date", date).apply();
        }
    }

    public String getLastSnoozeReason() {
        return prefs.getString("last_snooze_reason", "");
    }

    /** Personal Motivational Interviewing "WHY" mirrored inside pause & shield cards. */
    public String getMyWhy() {
        return prefs.getString("user_my_why", "").trim();
    }

    public void setMyWhy(String why) {
        prefs.edit().putString("user_my_why", why != null ? why.trim() : "").apply();
    }

    /** 1-tap "Pause Today (Travel / Off-Routine)" escape valve. */
    public boolean isOffRoutinePausedToday(String today) {
        return today != null && today.equals(prefs.getString("off_routine_paused_date", ""));
    }

    public void setOffRoutinePausedToday(String today, boolean paused) {
        prefs.edit().putString("off_routine_paused_date", paused && today != null ? today : "").apply();
    }

    /** Replacement Hub & Bandit honest telemetry (CTR & Conditional SER_180). */
    public void recordReplacementImpression() {
        prefs.edit().putInt("metric_rep_impressions", getReplacementImpressions() + 1).apply();
    }

    public int getReplacementImpressions() {
        return prefs.getInt("metric_rep_impressions", 0);
    }

    public void recordReplacementTap(String triggerId, String itemId) {
        recordReplacementTap(triggerId, itemId, true);
    }

    public void recordReplacementTap(String triggerId, String itemId, boolean countTowardShieldCtr) {
        SharedPreferences.Editor ed = prefs.edit()
                .putString("pending_rep_trigger", triggerId != null ? triggerId : "")
                .putString("pending_rep_item", itemId != null ? itemId : "")
                .putLong("pending_rep_at", System.currentTimeMillis())
                .putBoolean("pending_rep_from_shield", countTowardShieldCtr);
        if (countTowardShieldCtr) {
            ed.putInt("metric_rep_taps", getReplacementTaps() + 1);
        }
        ed.apply();
    }

    public int getReplacementTaps() {
        return prefs.getInt("metric_rep_taps", 0);
    }

    public void recordReplacementSustainedExit() {
        prefs.edit().putInt("metric_rep_sustained_exits", getReplacementSustainedExits() + 1).apply();
    }

    public int getReplacementSustainedExits() {
        return prefs.getInt("metric_rep_sustained_exits", 0);
    }

    /** Returns [triggerId, itemId, tapTimeMs, fromShield] of a pending replacement tap and clears it, or null if none. */
    public String[] consumePendingReplacementTap() {
        String item = prefs.getString("pending_rep_item", "");
        if (item.isEmpty()) return null;
        String trig = prefs.getString("pending_rep_trigger", "");
        long tapAt = prefs.getLong("pending_rep_at", 0L);
        boolean fromShield = prefs.getBoolean("pending_rep_from_shield", true);
        prefs.edit()
                .remove("pending_rep_item")
                .remove("pending_rep_trigger")
                .remove("pending_rep_at")
                .remove("pending_rep_from_shield")
                .apply();
        return new String[]{trig, item, String.valueOf(tapAt), fromShield ? "1" : "0"};
    }

    public int getDailyTimeLimitMinutes() {
        return prefs.getInt(KEY_DAILY_TIME_LIMIT_MINUTES, 0); // 0 = disabled
    }

    public void setDailyTimeLimitMinutes(int minutes) {
        prefs.edit().putInt(KEY_DAILY_TIME_LIMIT_MINUTES, Math.max(0, minutes)).apply();
    }

    public int getWatchSeconds(String date) {
        return prefs.getInt(KEY_WATCH_SECONDS_PREFIX + date, 0);
    }

    public void addWatchSeconds(String date, int deltaSeconds) {
        if (deltaSeconds <= 0) {
            return;
        }
        String key = KEY_WATCH_SECONDS_PREFIX + date;
        int current = prefs.getInt(key, 0);
        prefs.edit().putInt(key, current + deltaSeconds).apply();
    }

    public void resetWatchSeconds(String date) {
        prefs.edit().putInt(KEY_WATCH_SECONDS_PREFIX + date, 0).apply();
    }

    public long getResetVersion() {
        return prefs.getLong(KEY_RESET_VERSION, 0L);
    }

    public void bumpResetVersion() {
        long next = getResetVersion() + 1L;
        prefs.edit().putLong(KEY_RESET_VERSION, next).apply();
    }

    public static String formatWatchDuration(int totalSeconds) {
        int safe = Math.max(0, totalSeconds);
        if (safe < 60) {
            return safe + "s";
        }
        int totalMinutes = safe / 60;
        if (totalMinutes < 60) {
            return totalMinutes + "m";
        }
        int hours = totalMinutes / 60;
        int remMinutes = totalMinutes % 60;
        return remMinutes == 0 ? (hours + "h") : (hours + "h " + remMinutes + "m");
    }

    public static boolean isHourInSchedule(int currentHour, int startHour, int endHour) {
        if (startHour == endHour) {
            return true;
        }
        if (startHour < endHour) {
            return currentHour >= startHour && currentHour < endHour;
        }
        return currentHour >= startHour || currentHour < endHour;
    }
}
