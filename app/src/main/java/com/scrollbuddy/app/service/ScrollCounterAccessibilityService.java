package com.scrollbuddy.app.service;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import com.scrollbuddy.app.data.AppDatabase;
import com.scrollbuddy.app.data.DailyCount;
import com.scrollbuddy.app.data.DailyCountDao;
import com.scrollbuddy.app.utils.NotificationHelper;
import com.scrollbuddy.app.utils.PermissionHelper;
import com.scrollbuddy.app.utils.PrefsHelper;
import com.scrollbuddy.app.widget.ScrollBuddyWidgetProvider;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class ScrollCounterAccessibilityService extends AccessibilityService {

    public static final String PACKAGE_INSTAGRAM = "com.instagram.android";
    public static final String PACKAGE_YOUTUBE = "com.google.android.youtube";

    private static final String DEBUG_TAG = "ScrollBuddyDebug";
    private static final long COOLDOWN_MS = 750L;
    private static final long CONTENT_RECONCILE_THROTTLE_MS = 220L;
    private static final long FOREGROUND_CHECK_INTERVAL_MS = 1500L;
    private static final long DEBUG_LOG_COOLDOWN_MS = 500L;
    private static final int MIN_VERTICAL_SCROLL_DELTA_PX = 35;
    private static final int MAX_TRAVERSAL_NODES = 300;
    private static final int MAX_DEBUG_NODES = 160;
    private static final int MAX_TRAVERSAL_DEPTH = 24;

    // Strict full-screen Instagram Reels viewer container IDs (excludes inline feed clips_video_container)
    private static final List<String> INSTAGRAM_REELS_VIEWER_IDS = Arrays.asList(
            "clips_viewer_view_pager",
            "clips_viewer_root",
            "clips_swipe_refresh_container",
            "clips_viewer_video_layout",
            "clips_viewer_fragment",
            "clips_video_player"
    );

    // Indicators that the user is on Instagram Home / Feed / Stories (NOT Reels viewer)
    private static final List<String> INSTAGRAM_HOME_INDICATOR_IDS = Arrays.asList(
            "stories_tray",
            "tray_list",
            "action_bar_inbox_button",
            "title_logo",
            "action_bar_title_logo",
            "main_feed_container"
    );

    // Non-Reels Instagram bottom tabs; if visible & selected, user is not on Reels tab
    private static final List<String> INSTAGRAM_NON_REELS_TABS = Arrays.asList(
            "feed_tab",
            "search_tab",
            "profile_tab"
    );

    // Full-screen YouTube Shorts player containers
    private static final List<String> YOUTUBE_SHORTS_PLAYER_IDS = Arrays.asList(
            "reel_recycler",
            "reel_player_page_container",
            "reel_watch_player",
            "reel_player_view_container",
            "shorts_player",
            "shorts_video_view"
    );

    // Additional YouTube Shorts player overlay / keyword substrings (only checked after rejecting Home/Search/Regular Video)
    private static final List<String> YOUTUBE_SHORTS_ID_KEYWORDS = Arrays.asList(
            "reel_recycler",
            "reel_player_page_container",
            "reel_watch_fragment",
            "reel_watch_player",
            "reel_player_underlay",
            "reel_player_overlay",
            "reel_player_view_container",
            "reel_metapanel",
            "reel_channel_bar",
            "reel_progress_bar",
            "reel_dyn_",
            "shorts_player",
            "shorts_video_view",
            "shorts_pivot_button",
            "shorts_pause_overlay"
    );

    // Indicators that the user is on YouTube Home / Search / Subscriptions / Regular Video
    private static final List<String> YOUTUBE_NON_SHORTS_IDS = Arrays.asList(
            "results",
            "watch_list",
            "watch_while_time_bar_view",
            "player_control_play_pause_replay_button"
    );

    // Scroll sources that must NEVER be counted (feeds, comments, sheets, stories, shelves)
    private static final Set<String> EXCLUDED_SCROLL_SOURCE_KEYWORDS = new HashSet<>(Arrays.asList(
            "comment",
            "comments",
            "bottom_sheet",
            "engagement_panel",
            "composer",
            "tray",
            "story",
            "stories",
            "search",
            "direct_inbox",
            "results",
            "watch_list",
            "feed",
            "explore",
            "profile",
            "swipeable_container",
            "horizontal",
            "pivot_bar"
    ));

    private static volatile ScrollCounterAccessibilityService activeInstance;
    private PrefsHelper prefsHelper;
    private DailyCountDao dailyCountDao;
    private Handler mainHandler;
    private long lastClipStartElapsedMs = 0L;

    private long lastInstagramCountTime = 0L;
    private long lastYoutubeCountTime = 0L;
    private int lastInstagramIndex = -1;
    private int lastYoutubeIndex = -1;
    private String lastYoutubeSignature = "";
    private long lastContentReconcileTime = 0L;



    private long lastDebugLogTime = 0L;
    private long lastShieldTriggerTime = 0L;
    private long lastRapidNudgeTime = 0L;
    private long lastPreEntryTime = 0L;
    private long lastSeenResetVersion = -1L;
    private long shortFormTickMs = 0L;
    private boolean isInShortFormSession = false;
    private boolean isTargetAppForeground = false;
    private boolean pillVisible;
    private String activeShortPackage = "";
    private final com.scrollbuddy.app.utils.ShortPageTracker youtubeTracker = new com.scrollbuddy.app.utils.ShortPageTracker();
    private final Runnable settleYoutube = () -> settleYoutubePage();
    private final Runnable recheckWindow = () -> reconcileWindow(getRootInActiveWindow());
    private final Runnable recheckWindowSlow = () -> reconcileWindow(getRootInActiveWindow());
    private final Runnable finalClipFailsafeRunnable = this::triggerFinalClipFailsafe;

    private void triggerFinalClipFailsafe() {
        if (activeShortPackage.isEmpty() || FloatingOverlayService.isShieldVisible) return;
        if (prefsHelper == null || !prefsHelper.isLimitShieldEnabled() || prefsHelper.isSnoozeActive()) return;
        if (!PermissionHelper.canDrawOverlays(this)) return;
        int limit = prefsHelper.getDailyLimit();
        if (limit > 0 && cachedTodayTotal >= limit) {
            lastShieldTriggerTime = SystemClock.elapsedRealtime();
            isShieldCurrentlyShown = true;
            setPillVisible(false);
            vibratePattern();
            FloatingOverlayService.showLimitShield(this, cachedTodayTotal, limit, false);
        }
    }
    private boolean isShieldCurrentlyShown = false;
    private volatile int cachedTodayTotal = 0;
    private volatile int cachedIgCount = 0;
    private volatile int cachedYtCount = 0;
    private volatile String cachedDate = "";
    private final Deque<Long> recentScrollTimestamps = new ArrayDeque<>();

    private final Runnable foregroundWatcher = new Runnable() {
        @Override public void run() {
            if (mainHandler == null) return;
            reconcileWindow(getRootInActiveWindow());
            if (isTargetAppForeground) mainHandler.postDelayed(this, FOREGROUND_CHECK_INTERVAL_MS);
        }
    };

    private void setPillVisible(boolean visible) {
        if (!com.scrollbuddy.app.utils.MindfulLogic.shouldResendPillVisibility(
                pillVisible, FloatingOverlayService.isPillCurrentlyVisible, visible)) {
            return;
        }
        pillVisible = visible;
        FloatingOverlayService.notifyTargetAppActive(this, visible);
    }

    private void reconcileWindow(AccessibilityNodeInfo root) {
        String pkg = root != null && root.getPackageName() != null ? root.getPackageName().toString() : "";
        if (com.scrollbuddy.app.utils.MindfulLogic.isTransientOverlayPackage(pkg, getPackageName())) {
            // Never tear down the Limit Shield or active Reels/Shorts session for SystemUI or our own overlay.
            return;
        }
        boolean ig = PACKAGE_INSTAGRAM.equals(pkg);
        boolean yt = PACKAGE_YOUTUBE.equals(pkg);

        if (!ig && !yt) {
            // Switched to a real non-target app (Launcher, Chrome, WhatsApp, etc.)
            isTargetAppForeground = false;
            if (!activeShortPackage.isEmpty()) {
                recordDwellWatchIfQualified(SystemClock.elapsedRealtime());
                activeShortPackage = "";
                if (prefsHelper != null) prefsHelper.setLastShortExitMs(System.currentTimeMillis());
                FloatingOverlayService.setShortSession(this, false);
            }
            lastClipStartElapsedMs = 0L;
            lastInstagramIndex = -1;
            lastYoutubeIndex = -1;
            lastYoutubeSignature = "";
            youtubeTracker.reset();
            if (mainHandler != null) {
                mainHandler.removeCallbacks(settleYoutube);
                mainHandler.removeCallbacks(finalClipFailsafeRunnable);
            }
            updateWatchTimeSession(false);
            setPillVisible(false);
            FloatingOverlayService.dismissPreEntryCard(this);
            if (isShieldCurrentlyShown || FloatingOverlayService.isShieldVisible) {
                isShieldCurrentlyShown = false;
                FloatingOverlayService.hideLimitShield(this);
            }
            return;
        }

        isTargetAppForeground = true;

        // Active real-world Mindful Break: strictly lock Instagram & YouTube until timer finishes!
        if (prefsHelper != null && prefsHelper.isMindfulBreakActive(System.currentTimeMillis())
                && PermissionHelper.canDrawOverlays(this)) {
            setPillVisible(false);
            updateWatchTimeSession(false);
            if (!FloatingOverlayService.isShieldVisible) {
                lastShieldTriggerTime = SystemClock.elapsedRealtime();
                isShieldCurrentlyShown = true;
                FloatingOverlayService.showLimitShield(this, cachedTodayTotal, prefsHelper.getDailyLimit(), true);
            }
            return;
        }

        // While the Limit Shield is covering the video player on IG/YT, never dismiss it just because
        // the occluded video nodes aren't visible — only dismiss if the user explicitly switched tabs.
        if (FloatingOverlayService.isShieldVisible) {
            boolean switchedAway = hasUserSwitchedAwayFromShortForm(ig, root);
            if (!com.scrollbuddy.app.utils.MindfulLogic.shouldKeepLimitShieldVisible(true, switchedAway)) {
                isShieldCurrentlyShown = false;
                FloatingOverlayService.hideLimitShield(this);
                activeShortPackage = "";
                FloatingOverlayService.setShortSession(this, false);
                lastInstagramIndex = -1;
                lastYoutubeIndex = -1;
                youtubeTracker.reset();
                updateWatchTimeSession(false);
                setPillVisible(false);
            } else {
                activeShortPackage = pkg;
                setPillVisible(false);
            }
            return;
        }

        // While the Stage 0 Pre-Entry pause gate is covering the video player, never dismiss it
        // just because the occluded video nodes aren't visible — only dismiss if the user switched tabs.
        if (FloatingOverlayService.isPreEntryVisible) {
            boolean switchedAway = hasUserSwitchedAwayFromShortForm(ig, root);
            if (switchedAway) {
                FloatingOverlayService.dismissPreEntryCard(this);
                activeShortPackage = "";
                FloatingOverlayService.setShortSession(this, false);
                lastInstagramIndex = -1;
                lastYoutubeIndex = -1;
                youtubeTracker.reset();
                updateWatchTimeSession(false);
                setPillVisible(false);
            } else {
                activeShortPackage = pkg;
                setPillVisible(false);
            }
            return;
        }

        isShieldCurrentlyShown = false;
        boolean shortForm = (ig && isInsideInstagramReels(root)) || (yt && isInsideYoutubeShorts(root));
        boolean changed = !activeShortPackage.equals(shortForm ? pkg : "");
        if (changed) {
            boolean wasInShort = !activeShortPackage.isEmpty();
            activeShortPackage = shortForm ? pkg : "";
            if (prefsHelper != null && prefsHelper.isFloatingOverlayEnabled()) {
                FloatingOverlayService.setShortSession(this, shortForm);
            }
            if (wasInShort && !shortForm && prefsHelper != null) {
                recordDwellWatchIfQualified(SystemClock.elapsedRealtime());
                lastClipStartElapsedMs = 0L;
                if (mainHandler != null) mainHandler.removeCallbacks(finalClipFailsafeRunnable);
                prefsHelper.setLastShortExitMs(System.currentTimeMillis());
                FloatingOverlayService.dismissPreEntryCard(this);
            }
            if (shortForm && prefsHelper != null) {
                lastClipStartElapsedMs = SystemClock.elapsedRealtime();
                // Honest Spark: credited only if the user stayed away >= 3 minutes
                prefsHelper.settlePendingExit(System.currentTimeMillis(), true);
                String logicalDay = prefsHelper.getLogicalDayKey();
                int visits = prefsHelper.incrementShortVisitsToday(logicalDay);
                long nowWall = System.currentTimeMillis();
                int visits15m = prefsHelper.recordVisitAndCountIn15Min(nowWall);
                long lastExit = prefsHelper.getLastShortExitMs();
                long msSinceExit = lastExit > 0L ? (nowWall - lastExit) : -1L;
                int hour = java.time.LocalTime.now().getHour();
                boolean lateNight = prefsHelper.isInNightWindowNow();
                long elapsed = SystemClock.elapsedRealtime();
                boolean recentlyCompleted = FloatingOverlayService.lastPreEntryCompletedElapsedMs > 0L
                        && (elapsed - FloatingOverlayService.lastPreEntryCompletedElapsedMs < 45_000L);
                if (prefsHelper.isPreEntryGateEnabled()
                        && PermissionHelper.canDrawOverlays(this)
                        && !recentlyCompleted
                        && cachedTodayTotal < prefsHelper.getDailyLimit()
                        && com.scrollbuddy.app.utils.MindfulLogic.shouldShowPreEntryCard(lateNight, msSinceExit, visits15m)) {
                    lastPreEntryTime = elapsed;
                    int mins = (int) (Math.max(0L, msSinceExit) / 60_000L);
                    int secs = (int) ((Math.max(0L, msSinceExit) % 60_000L) / 1000L);
                    String sinceText = mins > 0
                            ? String.format(Locale.getDefault(), "%dm %ds", mins, secs)
                            : String.format(Locale.getDefault(), "%ds", Math.max(1, secs));
                    String reason;
                    if (lateNight) {
                        reason = String.format(Locale.getDefault(), "%02d:%02d · Wind-Down Mode",
                                hour, java.time.LocalTime.now().getMinute());
                    } else if (visits15m >= com.scrollbuddy.app.utils.MindfulLogic.REPEATED_VISIT_THRESHOLD) {
                        reason = String.format(Locale.getDefault(), "%d visits in 15 min (%d today)", visits15m, visits);
                    } else {
                        reason = String.format(Locale.getDefault(), "Back %s after closing (%d visits today)",
                                sinceText, visits);
                    }
                    setPillVisible(false);
                    FloatingOverlayService.showPreEntryCard(this, reason, lateNight);
                }
            }
            lastInstagramIndex = -1;
            lastYoutubeIndex = -1;
            lastYoutubeSignature = "";
            youtubeTracker.reset();
            if (mainHandler != null) mainHandler.removeCallbacks(settleYoutube);
        }

        boolean showPill = com.scrollbuddy.app.utils.MindfulLogic.shouldShowDynamicIsland(
                shortForm,
                prefsHelper != null && prefsHelper.isFloatingOverlayEnabled(),
                PermissionHelper.canDrawOverlays(this),
                FloatingOverlayService.isPreEntryVisible
        );
        setPillVisible(showPill);
        updateWatchTimeSession(shortForm);

        if (shortForm) {
            syncLimitShieldForCurrentTab(ig, root, true);
            if (FloatingOverlayService.isShieldVisible || isShieldCurrentlyShown) {
                setPillVisible(false);
            } else if (yt && changed) {
                observeYoutubePage(root);
            }
        } else {
            isShieldCurrentlyShown = false;
        }
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        activeInstance = this;
        prefsHelper = new PrefsHelper(this);
        dailyCountDao = AppDatabase.getInstance(this).dailyCountDao();
        mainHandler = new Handler(Looper.getMainLooper());
        NotificationHelper.createNotificationChannel(this);
        refreshCachedTodayCount();
    }

    /**
     * Verified safe exit (§7.2): attempts a single GLOBAL_ACTION_BACK first; if the user
     * is still inside Reels/Shorts after 380ms, falls back cleanly to Android Home.
     */
    public static void requestSafeBackExit(Context context) {
        ScrollCounterAccessibilityService svc = activeInstance;
        if (svc == null || svc.mainHandler == null) {
            goHomeFallback(context);
            return;
        }
        svc.mainHandler.post(() -> {
            boolean backed = svc.performGlobalAction(GLOBAL_ACTION_BACK);
            if (!backed) {
                goHomeFallback(svc);
                return;
            }
            svc.mainHandler.postDelayed(() -> {
                AccessibilityNodeInfo root = svc.getRootInActiveWindow();
                String pkg = root != null && root.getPackageName() != null ? root.getPackageName().toString() : "";
                boolean stillInFeed = (PACKAGE_INSTAGRAM.equals(pkg) && svc.isInsideInstagramReels(root))
                        || (PACKAGE_YOUTUBE.equals(pkg) && svc.isInsideYoutubeShorts(root));
                if (stillInFeed) {
                    goHomeFallback(svc);
                }
            }, 380L);
        });
    }

    private static void goHomeFallback(Context context) {
        android.content.Intent home = new android.content.Intent(android.content.Intent.ACTION_MAIN)
                .addCategory(android.content.Intent.CATEGORY_HOME)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(home);
        } catch (Exception ignored) {
        }
    }

    private void recordDwellWatchIfQualified(long nowElapsedMs) {
        if (prefsHelper != null && lastClipStartElapsedMs > 0L
                && (nowElapsedMs - lastClipStartElapsedMs) >= com.scrollbuddy.app.utils.MindfulLogic.WATCH_DWELL_THRESHOLD_MS) {
            prefsHelper.incrementWatchedClipsToday(AppDatabase.getTodayDateString());
        }
    }

    private void refreshCachedTodayCount() {
        String today = AppDatabase.getTodayDateString();
        AppDatabase.databaseWriteExecutor.execute(() -> {
            DailyCount count = dailyCountDao.getTodayCountSync(today);
            cachedDate = today;
            cachedIgCount = count != null ? count.instagramCount : 0;
            cachedYtCount = count != null ? count.youtubeCount : 0;
            cachedTodayTotal = cachedIgCount + cachedYtCount;
        });
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) return;

        if (prefsHelper == null) {
            prefsHelper = new PrefsHelper(this);
        }
        if (dailyCountDao == null) {
            dailyCountDao = AppDatabase.getInstance(this).dailyCountDao();
        }
        if (mainHandler == null) {
            mainHandler = new Handler(Looper.getMainLooper());
        }

        String packageName = event.getPackageName() == null ? "" : event.getPackageName().toString();
        // Ignore events originating from our own overlays or SystemUI so they never flicker the shield or pill.
        if (com.scrollbuddy.app.utils.MindfulLogic.isTransientOverlayPackage(packageName, getPackageName())) {
            return;
        }

        boolean isInstagram = PACKAGE_INSTAGRAM.equals(packageName);
        boolean isYoutube = PACKAGE_YOUTUBE.equals(packageName);
        int eventType = event.getEventType();
        boolean windowEvent = eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                || eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED;
        if (!isInstagram && !isYoutube && !windowEvent) return;

        AccessibilityNodeInfo rootNode = getRootInActiveWindow();
        if (!isInstagram && !isYoutube) {
            // Only dismiss when the active window is genuinely another non-target app.
            if (rootNode != null && rootNode.getPackageName() != null) {
                reconcileWindow(rootNode);
            }
            mainHandler.removeCallbacks(recheckWindow);
            mainHandler.postDelayed(recheckWindow, 180L);
            return;
        }

        // Fast-path tab clicks for zero-latency shield / pre-entry show/hide
        if (eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            boolean breakLock = prefsHelper.isMindfulBreakActive(System.currentTimeMillis());
            if (!breakLock && (FloatingOverlayService.isShieldVisible || FloatingOverlayService.isPreEntryVisible)
                    && isClickOnNonShortFormTab(isInstagram, event)) {
                isShieldCurrentlyShown = false;
                FloatingOverlayService.hideLimitShield(this);
                FloatingOverlayService.dismissPreEntryCard(this);
                activeShortPackage = "";
                FloatingOverlayService.setShortSession(this, false);
                setPillVisible(false);
                updateWatchTimeSession(false);
            } else if (!FloatingOverlayService.isShieldVisible && isClickOnShortFormTab(isInstagram, event)) {
                triggerShieldImmediatelyIfBlocked(isInstagram);
            }
            mainHandler.removeCallbacks(recheckWindow);
            mainHandler.removeCallbacks(recheckWindowSlow);
            mainHandler.postDelayed(recheckWindow, 150L);
            mainHandler.postDelayed(recheckWindowSlow, 450L);
        }

        long nowMs = SystemClock.elapsedRealtime();
        boolean isScrollEvent = eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED;
        boolean shouldReconcile = windowEvent
                || eventType == AccessibilityEvent.TYPE_VIEW_CLICKED
                || (isScrollEvent && !activeShortPackage.equals(packageName))
                || (nowMs - lastContentReconcileTime >= CONTENT_RECONCILE_THROTTLE_MS);
        if (shouldReconcile) {
            lastContentReconcileTime = nowMs;
            reconcileWindow(rootNode);
        }
        if (windowEvent) {
            mainHandler.removeCallbacks(recheckWindow);
            mainHandler.removeCallbacks(recheckWindowSlow);
            mainHandler.postDelayed(recheckWindow, 180L);
            mainHandler.postDelayed(recheckWindowSlow, 500L);
        }
        mainHandler.removeCallbacks(foregroundWatcher);
        if (isTargetAppForeground) mainHandler.postDelayed(foregroundWatcher, FOREGROUND_CHECK_INTERVAL_MS);

        if (rootNode == null || rootNode.getPackageName() == null
                || !packageName.contentEquals(rootNode.getPackageName())) return;
        if (prefsHelper.isDebugModeEnabled() && eventType != AccessibilityEvent.TYPE_VIEW_CLICKED) {
            logDebugViewIds(packageName, event, rootNode);
        }

        if (!activeShortPackage.equals(packageName)) return;
        if (FloatingOverlayService.isShieldVisible || FloatingOverlayService.isPreEntryVisible) return;

        if (isYoutube && (isScrollEvent
                || eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                || eventType == AccessibilityEvent.TYPE_VIEW_SELECTED)) {
            observeYoutubePage(rootNode);
        }
        if (!isScrollEvent || isIgnoredScrollEvent(event, isYoutube)) return;
        if (isInstagram && isValidInstagramScrollSource(event)) {
            handleInstagramScroll(event);
        } else if (isYoutube && isValidYoutubeScrollSource(event)) {
            handleYoutubeScroll(event, rootNode);
        }
    }

    private void syncResetVersionIfNeeded() {
        if (prefsHelper == null) {
            return;
        }
        long currentVer = prefsHelper.getResetVersion();
        if (lastSeenResetVersion == -1L) {
            lastSeenResetVersion = currentVer;
            return;
        }
        if (currentVer != lastSeenResetVersion) {
            lastSeenResetVersion = currentVer;
            cachedTodayTotal = 0;
            cachedIgCount = 0;
            cachedYtCount = 0;
            cachedDate = AppDatabase.getTodayDateString();
            lastInstagramIndex = -1;
            lastYoutubeIndex = -1;
            lastYoutubeSignature = "";
            lastRapidNudgeTime = 0L;
            lastClipStartElapsedMs = 0L;
            recentScrollTimestamps.clear();
            youtubeTracker.reset();
            if (mainHandler != null) mainHandler.removeCallbacks(finalClipFailsafeRunnable);
            refreshCachedTodayCount();
            if (isShieldCurrentlyShown) {
                isShieldCurrentlyShown = false;
                FloatingOverlayService.hideLimitShield(this);
            }
        }
    }

    private void updateWatchTimeSession(boolean inShortForm) {
        if (prefsHelper == null) {
            return;
        }
        long now = SystemClock.elapsedRealtime();
        if (inShortForm) {
            if (!isInShortFormSession) {
                isInShortFormSession = true;
                shortFormTickMs = now;
            } else if (!isShieldCurrentlyShown) {
                long elapsedMs = now - shortFormTickMs;
                if (elapsedMs >= 1000L) {
                    int deltaSec = (int) Math.min(10L, elapsedMs / 1000L);
                    shortFormTickMs = now;
                    prefsHelper.addWatchSeconds(AppDatabase.getTodayDateString(), deltaSec);
                }
            }
        } else if (isInShortFormSession) {
            long elapsedMs = now - shortFormTickMs;
            if (!isShieldCurrentlyShown && elapsedMs >= 1000L) {
                int deltaSec = (int) Math.min(10L, elapsedMs / 1000L);
                prefsHelper.addWatchSeconds(AppDatabase.getTodayDateString(), deltaSec);
            }
            isInShortFormSession = false;
            shortFormTickMs = 0L;
        }
    }

    private boolean isClickOnShortFormTab(boolean isInstagram, AccessibilityEvent event) {
        AccessibilityNodeInfo node = event.getSource();
        for (int level = 0; level < 3 && node != null; level++) {
            String viewId = node.getViewIdResourceName();
            if (viewId != null) {
                String lowerId = viewId.toLowerCase(Locale.US);
                if (isInstagram && lowerId.contains("clips_tab")) {
                    return true;
                }
                if (!isInstagram && (lowerId.contains("shorts_tab") || lowerId.contains("reel_tab"))) {
                    return true;
                }
            }
            CharSequence desc = node.getContentDescription();
            if (desc != null) {
                String d = desc.toString().trim().toLowerCase(Locale.US);
                if (isInstagram && (d.equals("reels") || d.startsWith("reels"))) {
                    return true;
                }
                if (!isInstagram && (d.equals("shorts") || d.startsWith("shorts"))) {
                    return true;
                }
            }
            node = node.getParent();
        }
        return false;
    }

    private void triggerShieldImmediatelyIfBlocked(boolean isInstagram) {
        syncResetVersionIfNeeded();
        if (prefsHelper == null || !PermissionHelper.canDrawOverlays(this)) {
            return;
        }
        if (prefsHelper.isSnoozeActive()) {
            return;
        }
        if (prefsHelper.isFocusOrBedtimeActiveNow()) {
            lastShieldTriggerTime = SystemClock.elapsedRealtime();
            isShieldCurrentlyShown = true;
            setPillVisible(false);
            vibratePattern();
            FloatingOverlayService.showLimitShield(this, cachedTodayTotal, prefsHelper.getDailyLimit(), true);
            return;
        }
        if (!prefsHelper.isLimitShieldEnabled()) {
            return;
        }
        String today = AppDatabase.getTodayDateString();
        if (!today.equals(cachedDate)) {
            refreshCachedTodayCount();
            return;
        }
        int combinedLimit = prefsHelper.getDailyLimit();
        int appLimit = isInstagram ? prefsHelper.getInstagramLimit() : prefsHelper.getYoutubeLimit();
        int appCount = isInstagram ? cachedIgCount : cachedYtCount;
        int timeLimitMin = prefsHelper.getDailyTimeLimitMinutes();
        int watchedSec = prefsHelper.getWatchSeconds(today);

        boolean hitTime = timeLimitMin > 0 && watchedSec >= (timeLimitMin * 60);
        boolean hitApp = appLimit > 0 && appCount >= appLimit;
        boolean hitCombined = combinedLimit > 0 && cachedTodayTotal >= combinedLimit;

        if (hitTime || hitApp || hitCombined) {
            lastShieldTriggerTime = SystemClock.elapsedRealtime();
            isShieldCurrentlyShown = true;
            setPillVisible(false);
            vibratePattern();
            int displayCount = hitApp ? appCount : cachedTodayTotal;
            int displayLimit = hitApp ? appLimit : combinedLimit;
            FloatingOverlayService.showLimitShield(this, displayCount, displayLimit, false);
        }
    }

    private boolean isClickOnNonShortFormTab(boolean isInstagram, AccessibilityEvent event) {
        AccessibilityNodeInfo node = event.getSource();
        for (int level = 0; level < 3 && node != null; level++) {
            String viewId = node.getViewIdResourceName();
            if (viewId != null) {
                String lowerId = viewId.toLowerCase(Locale.US);
                if (isInstagram) {
                    if (lowerId.contains("feed_tab")
                            || lowerId.contains("search_tab")
                            || lowerId.contains("profile_tab")
                            || lowerId.contains("creation_tab")
                            || lowerId.contains("direct")) {
                        return true;
                    }
                }
            }
            CharSequence desc = node.getContentDescription();
            if (desc != null) {
                String d = desc.toString().trim().toLowerCase(Locale.US);
                if (d.equals("home") || d.equals("search") || d.equals("search and explore")
                        || d.equals("profile") || d.equals("subscriptions")
                        || d.equals("you") || d.equals("library") || d.equals("create")) {
                    return true;
                }
            }
            node = node.getParent();
        }
        if (event.getText() != null && !event.getText().isEmpty()) {
            String d = event.getText().get(0).toString().trim().toLowerCase(Locale.US);
            return d.equals("home") || d.equals("search") || d.equals("profile")
                    || d.equals("subscriptions") || d.equals("you") || d.equals("library");
        }
        return false;
    }

    /**
     * Checks explicit positive proof that the user navigated to a non-Reels/non-Shorts tab,
     * safe to call even while the Limit Shield overlay is covering the video player area.
     */
    private boolean hasUserSwitchedAwayFromShortForm(boolean isInstagram, AccessibilityNodeInfo rootNode) {
        if (isInstagram) {
            return isAnyTabSelected(rootNode, PACKAGE_INSTAGRAM, INSTAGRAM_NON_REELS_TABS);
        } else {
            return hasAnyVisibleViewId(rootNode, PACKAGE_YOUTUBE, YOUTUBE_NON_SHORTS_IDS, false)
                    || isYoutubeNonShortsTabSelected(rootNode, 0, new int[]{0});
        }
    }

    private boolean isYoutubeNonShortsTabSelected(
            AccessibilityNodeInfo node,
            int depth,
            int[] visitedCount
    ) {
        if (node == null || depth > 14 || visitedCount[0] >= 120) {
            return false;
        }
        visitedCount[0]++;
        if (node.isVisibleToUser() && node.isSelected()) {
            CharSequence desc = node.getContentDescription();
            if (desc != null) {
                String d = desc.toString().trim().toLowerCase(Locale.US);
                if (d.equals("home") || d.equals("subscriptions")
                        || d.equals("you") || d.equals("library")) {
                    return true;
                }
            }
        }
        int childCount = node.getChildCount();
        for (int i = 0; i < childCount; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null && isYoutubeNonShortsTabSelected(child, depth + 1, visitedCount)) {
                return true;
            }
        }
        return false;
    }

    private void syncLimitShieldForCurrentTab(
            boolean isInstagram,
            AccessibilityNodeInfo rootNode,
            boolean alreadyVerifiedInShortForm
    ) {
        syncResetVersionIfNeeded();
        if (prefsHelper == null || !PermissionHelper.canDrawOverlays(this)) {
            if (FloatingOverlayService.isShieldVisible || isShieldCurrentlyShown) {
                isShieldCurrentlyShown = false;
                FloatingOverlayService.hideLimitShield(this);
            }
            return;
        }

        // If shield is ALREADY visible, never dismiss it due to covered video nodes;
        // only dismiss if the user explicitly switched to another tab.
        if (FloatingOverlayService.isShieldVisible) {
            if (hasUserSwitchedAwayFromShortForm(isInstagram, rootNode)) {
                isShieldCurrentlyShown = false;
                FloatingOverlayService.hideLimitShield(this);
            }
            return;
        }

        boolean inShortForm = alreadyVerifiedInShortForm || (isInstagram
                ? isInsideInstagramReels(rootNode)
                : isInsideYoutubeShorts(rootNode));

        if (!inShortForm) {
            isShieldCurrentlyShown = false;
            return;
        }

        if (prefsHelper.isSnoozeActive()) {
            return;
        }

        long now = SystemClock.elapsedRealtime();
        if (isShieldCurrentlyShown && now - lastShieldTriggerTime < 2000L) {
            return;
        }

        // 1. Focus / Bedtime Schedule Shield
        if (prefsHelper.isFocusOrBedtimeActiveNow()) {
            lastShieldTriggerTime = now;
            isShieldCurrentlyShown = true;
            FloatingOverlayService.showLimitShield(this, cachedTodayTotal, prefsHelper.getDailyLimit(), true);
            return;
        }

        if (!prefsHelper.isLimitShieldEnabled()) {
            return;
        }

        String today = AppDatabase.getTodayDateString();
        if (!today.equals(cachedDate)) {
            refreshCachedTodayCount();
            return;
        }

        // 2. Per-app limit, Combined daily limit, or Daily watch-time limit
        int combinedLimit = prefsHelper.getDailyLimit();
        int appSpecificLimit = isInstagram
                ? prefsHelper.getInstagramLimit()
                : prefsHelper.getYoutubeLimit();
        int appSpecificCount = isInstagram ? cachedIgCount : cachedYtCount;

        int timeLimitMin = prefsHelper.getDailyTimeLimitMinutes();
        int watchedSec = prefsHelper.getWatchSeconds(today);
        boolean hitTimeLimit = timeLimitMin > 0 && watchedSec >= (timeLimitMin * 60);
        boolean hitAppLimit = appSpecificLimit > 0 && appSpecificCount >= appSpecificLimit;
        boolean hitCombinedLimit = combinedLimit > 0 && cachedTodayTotal >= combinedLimit;

        if (hitTimeLimit || hitAppLimit || hitCombinedLimit) {
            lastShieldTriggerTime = now;
            isShieldCurrentlyShown = true;
            int displayCount = hitAppLimit ? appSpecificCount : cachedTodayTotal;
            int displayLimit = hitAppLimit ? appSpecificLimit : combinedLimit;
            FloatingOverlayService.showLimitShield(this, displayCount, displayLimit, false);
        }
    }

    private boolean isIgnoredScrollEvent(AccessibilityEvent event, boolean isYoutube) {
        // Ignore predominantly horizontal swipes (carousels, stories, Home <-> DM swipe)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            int dx = Math.abs(event.getScrollDeltaX());
            int dy = Math.abs(event.getScrollDeltaY());
            if (dx > 0 && dx >= dy) {
                return true;
            }
        }

        AccessibilityNodeInfo source = event.getSource();
        if (source != null) {
            String sourceId = source.getViewIdResourceName();
            if (sourceId != null) {
                String lowerId = sourceId.toLowerCase(Locale.US);
                // Never exclude an explicit Reels/Shorts pager even if its ID also contains "feed"
                if (isYoutube && (lowerId.contains("reel") || lowerId.contains("shorts"))) {
                    return false;
                }
                for (String excluded : EXCLUDED_SCROLL_SOURCE_KEYWORDS) {
                    if (lowerId.contains(excluded)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean isValidInstagramScrollSource(AccessibilityEvent event) {
        AccessibilityNodeInfo source = event.getSource();
        if (source == null) {
            return event.getFromIndex() >= 0 || event.getToIndex() >= 0;
        }

        String sourceId = source.getViewIdResourceName();
        if (sourceId != null) {
            for (String expected : INSTAGRAM_REELS_VIEWER_IDS) {
                if (sourceId.endsWith(":id/" + expected) || sourceId.endsWith("/" + expected)) {
                    return isNodeFullscreen(source, 0.80f, 0.65f);
                }
            }
        }

        CharSequence classNameCs = source.getClassName();
        String className = classNameCs != null ? classNameCs.toString() : "";
        boolean isPagerOrRecycler = className.contains("ViewPager2")
                || className.contains("RecyclerView")
                || className.contains("ViewPager");

        if (!isPagerOrRecycler) {
            return false;
        }

        // On Instagram, plain ViewPager without a clips ID is usually the Home/Camera/DM pager
        if (className.endsWith("ViewPager")
                && (sourceId == null || !sourceId.toLowerCase(Locale.US).contains("clips"))) {
            return false;
        }

        return isNodeFullscreen(source, 0.80f, 0.65f);
    }

    /**
     * YouTube Shorts uses RecyclerView, ViewPager2, or custom ViewGroup pagers
     * (e.g. ReelRecyclerView). Accept any full-screen scrollable source that is not
     * an excluded feed/comment/sheet view.
     */
    private boolean isValidYoutubeScrollSource(AccessibilityEvent event) {
        AccessibilityNodeInfo source = event.getSource();
        if (source == null) {
            return true;
        }
        String sourceId = source.getViewIdResourceName();
        if (sourceId != null) {
            String lower = sourceId.toLowerCase(Locale.US);
            for (String keyword : YOUTUBE_SHORTS_ID_KEYWORDS) {
                if (lower.contains(keyword)) {
                    return true;
                }
            }
        }
        CharSequence clsCs = source.getClassName();
        String cls = clsCs != null ? clsCs.toString() : "";
        if (cls.contains("RecyclerView") || cls.contains("ViewPager")) {
            return isNodeFullscreen(source, 0.65f, 0.45f);
        }
        return isNodeFullscreen(source, 0.70f, 0.50f);
    }

    private boolean isNodeFullscreen(AccessibilityNodeInfo node, float widthRatio, float heightRatio) {
        if (node == null || !node.isVisibleToUser()) {
            return false;
        }
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int minWidth = (int) (dm.widthPixels * widthRatio);
        int minHeight = (int) (dm.heightPixels * heightRatio);
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        return bounds.width() >= minWidth && bounds.height() >= minHeight;
    }

    private boolean isInsideInstagramReels(AccessibilityNodeInfo root) {
        if (root == null) {
            return false;
        }
        // 1. Strict full-screen Reels viewer is positive proof (even if Home fragments linger in backstack
        //    or the Reel was opened from Feed, Explore, or DMs).
        if (hasAnyVisibleViewId(root, PACKAGE_INSTAGRAM, INSTAGRAM_REELS_VIEWER_IDS, true)) {
            return true;
        }
        // 2. Reject if a non-Reels bottom tab is explicitly selected.
        if (isAnyTabSelected(root, PACKAGE_INSTAGRAM, INSTAGRAM_NON_REELS_TABS)) {
            return false;
        }
        // 3. Trust an explicitly selected Reels bottom tab immediately (even while first Reel is loading
        //    or when Instagram uses RecyclerView/custom pager instead of ViewPager2).
        if (isShortTabSelected(root, true, 0, new int[]{0})) {
            return true;
        }
        if (hasAnyVisibleViewId(root, PACKAGE_INSTAGRAM, INSTAGRAM_HOME_INDICATOR_IDS, false)) {
            return false;
        }
        return false;
    }

    private boolean isInsideYoutubeShorts(AccessibilityNodeInfo root) {
        if (root == null) return false;
        // 1. Reject regular YouTube video player immediately
        if (hasAnyVisibleViewId(root, PACKAGE_YOUTUBE,
                Arrays.asList("watch_while_time_bar_view", "player_control_play_pause_replay_button"), false)) {
            return false;
        }
        // 2. Full-screen Shorts player is positive proof (even if opened from Home/Search)
        if (hasAnyVisibleViewId(root, PACKAGE_YOUTUBE, YOUTUBE_SHORTS_PLAYER_IDS, true)) {
            return true;
        }
        // 3. Reject if a visible non-Shorts bottom tab is selected or Search/Watch feed is shown
        if (isYoutubeNonShortsTabSelected(root, 0, new int[]{0})) {
            return false;
        }
        if (isShortTabSelected(root, false, 0, new int[]{0})) {
            return true;
        }
        if (hasAnyVisibleViewId(root, PACKAGE_YOUTUBE, Arrays.asList("results", "watch_list"), false)) {
            return false;
        }
        if (containsAnyIdKeywordInTree(root, YOUTUBE_SHORTS_ID_KEYWORDS, 0, new int[]{0})) {
            return true;
        }
        return hasYoutubeShortsAccessibilityMarkers(root, 0, new int[]{0});
    }

    private boolean containsAnyIdKeywordInTree(
            AccessibilityNodeInfo node,
            List<String> keywords,
            int depth,
            int[] visitedCount
    ) {
        if (node == null || depth > MAX_TRAVERSAL_DEPTH || visitedCount[0] >= MAX_TRAVERSAL_NODES) {
            return false;
        }
        visitedCount[0]++;

        String viewId = node.getViewIdResourceName();
        if (viewId != null && node.isVisibleToUser()) {
            String lowerId = viewId.toLowerCase(Locale.US);
            for (String keyword : keywords) {
                if (lowerId.contains(keyword)) {
                    return true;
                }
            }
        }

        int childCount = node.getChildCount();
        for (int i = 0; i < childCount; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null && containsAnyIdKeywordInTree(child, keywords, depth + 1, visitedCount)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasYoutubeShortsAccessibilityMarkers(
            AccessibilityNodeInfo node,
            int depth,
            int[] visitedCount
    ) {
        if (node == null || depth > MAX_TRAVERSAL_DEPTH || visitedCount[0] >= MAX_TRAVERSAL_NODES) {
            return false;
        }
        visitedCount[0]++;

        if (node.isVisibleToUser()) {
            CharSequence desc = node.getContentDescription();
            if (desc != null) {
                String lowerDesc = desc.toString().trim().toLowerCase(Locale.US);
                if (("shorts".equals(lowerDesc) && node.isSelected())
                        || lowerDesc.equals("remix")
                        || lowerDesc.startsWith("remix this short")) {
                    return true;
                }
            }
        }

        int childCount = node.getChildCount();
        for (int i = 0; i < childCount; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null && hasYoutubeShortsAccessibilityMarkers(child, depth + 1, visitedCount)) {
                return true;
            }
        }
        return false;
    }

    private boolean isShortTabSelected(AccessibilityNodeInfo node, boolean instagram, int depth, int[] visited) {
        if (depth == 0 && (instagram
                ? isTabSelected(node, PACKAGE_INSTAGRAM, "clips_tab")
                : isTabSelected(node, PACKAGE_YOUTUBE, "shorts_tab")
                    || isTabSelected(node, PACKAGE_YOUTUBE, "reel_tab"))) return true;
        if (depth == 0 && !instagram) {
            List<AccessibilityNodeInfo> tabs = node.findAccessibilityNodeInfosByViewId(
                    PACKAGE_YOUTUBE + ":id/pivot_bar_item");
            if (tabs != null) for (AccessibilityNodeInfo tab : tabs) {
                if (tab != null && tab.isVisibleToUser() && tab.isSelected()
                        && hasShortTabLabel(tab, false, 0)) return true;
            }
        }
        if (node == null || depth > MAX_TRAVERSAL_DEPTH || visited[0]++ >= MAX_TRAVERSAL_NODES) return false;
        if (node.isVisibleToUser() && node.isSelected()) {
            String id = node.getViewIdResourceName();
            String label = extractTabLabel(node);
            if (instagram ? (id != null && id.endsWith(":id/clips_tab")) || label.equals("reels") || label.startsWith("reels,")
                    : (id != null && (id.endsWith(":id/shorts_tab") || id.endsWith(":id/reel_tab")))
                    || label.equals("shorts") || label.startsWith("shorts,")) return true;
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            if (isShortTabSelected(node.getChild(i), instagram, depth + 1, visited)) return true;
        }
        return false;
    }

    private String extractTabLabel(AccessibilityNodeInfo node) {
        if (node == null) return "";
        CharSequence desc = node.getContentDescription();
        if (desc != null && desc.length() > 0) {
            return desc.toString().trim().toLowerCase(Locale.US);
        }
        CharSequence text = node.getText();
        return text == null ? "" : text.toString().trim().toLowerCase(Locale.US);
    }

    private boolean hasShortTabLabel(AccessibilityNodeInfo node, boolean instagram, int depth) {
        if (node == null || depth > 2) return false;
        String label = extractTabLabel(node);
        String expected = instagram ? "reels" : "shorts";
        if (label.equals(expected) || label.startsWith(expected + ",")) return true;
        for (int i = 0; i < node.getChildCount(); i++) {
            if (hasShortTabLabel(node.getChild(i), instagram, depth + 1)) return true;
        }
        return false;
    }

    private boolean isAnyTabSelected(
            AccessibilityNodeInfo rootNode,
            String packageName,
            List<String> tabIds
    ) {
        for (String tabId : tabIds) {
            if (isTabSelected(rootNode, packageName, tabId)) {
                return true;
            }
        }
        return false;
    }

    private boolean isTabSelected(
            AccessibilityNodeInfo rootNode,
            String packageName,
            String tabId
    ) {
        String fullId = packageName + ":id/" + tabId;
        try {
            List<AccessibilityNodeInfo> found = rootNode.findAccessibilityNodeInfosByViewId(fullId);
            if (found != null) {
                for (AccessibilityNodeInfo node : found) {
                    if (node != null && node.isVisibleToUser() && node.isSelected()) {
                        return true;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private boolean hasAnyVisibleViewId(
            AccessibilityNodeInfo rootNode,
            String packageName,
            List<String> idNames,
            boolean requireFullscreen
    ) {
        for (String idName : idNames) {
            String fullId = packageName + ":id/" + idName;
            try {
                List<AccessibilityNodeInfo> found =
                        rootNode.findAccessibilityNodeInfosByViewId(fullId);
                if (found != null && !found.isEmpty()) {
                    for (AccessibilityNodeInfo node : found) {
                        if (node != null && node.isVisibleToUser()) {
                            if (!requireFullscreen || isNodeFullscreen(node, 0.80f, 0.65f)) {
                                return true;
                            }
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return containsIdSuffixInTree(rootNode, idNames, requireFullscreen, 0, new int[]{0});
    }

    private boolean containsIdSuffixInTree(
            AccessibilityNodeInfo node,
            List<String> idNames,
            boolean requireFullscreen,
            int depth,
            int[] visitedCount
    ) {
        if (node == null || depth > MAX_TRAVERSAL_DEPTH || visitedCount[0] >= MAX_TRAVERSAL_NODES) {
            return false;
        }
        visitedCount[0]++;

        String viewId = node.getViewIdResourceName();
        if (viewId != null && node.isVisibleToUser()) {
            for (String idName : idNames) {
                if (viewId.endsWith(":id/" + idName) || viewId.endsWith("/" + idName)) {
                    if (!requireFullscreen || isNodeFullscreen(node, 0.80f, 0.65f)) {
                        return true;
                    }
                }
            }
        }

        int childCount = node.getChildCount();
        for (int i = 0; i < childCount; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                if (containsIdSuffixInTree(child, idNames, requireFullscreen, depth + 1, visitedCount)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean hasFullscreenViewPager2(AccessibilityNodeInfo rootNode) {
        return findFullscreenViewPager2(rootNode, 0, new int[]{0});
    }

    private boolean findFullscreenViewPager2(
            AccessibilityNodeInfo node,
            int depth,
            int[] visitedCount
    ) {
        if (node == null || depth > MAX_TRAVERSAL_DEPTH || visitedCount[0] >= MAX_TRAVERSAL_NODES) {
            return false;
        }
        visitedCount[0]++;

        CharSequence classNameCs = node.getClassName();
        String className = classNameCs != null ? classNameCs.toString() : "";
        if (node.isVisibleToUser()
                && node.isScrollable()
                && className.contains("ViewPager2")
                && isNodeFullscreen(node, 0.80f, 0.65f)) {
            return true;
        }

        int childCount = node.getChildCount();
        for (int i = 0; i < childCount; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                if (findFullscreenViewPager2(child, depth + 1, visitedCount)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Evaluates whether a scroll event represents moving to a NEW Reel/Short page,
     * preventing duplicate counts from settle animations, micro-scrolls, or repeated events.
     *
     * @return the updated tracked index if this event should be counted, or Integer.MIN_VALUE to skip.
     */
    private int evaluateNewScrollIndex(AccessibilityEvent event, int lastTrackedIndex) {
        int fromIndex = event.getFromIndex();
        int toIndex = event.getToIndex();
        int dy = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                ? Math.abs(event.getScrollDeltaY())
                : -1;

        if (fromIndex >= 0 && toIndex >= 0) {
            // Initial layout settle on first Reel/Short (index 0) when entering player
            if (lastTrackedIndex == -1) {
                if (fromIndex == 0 && toIndex == 0 && dy <= 0) {
                    return -(fromIndex + 1000); // record index 0 without counting as a swipe
                }
                return toIndex;
            }

            // Still on the exact same page (settle animation / jitter / finger wobble)
            if (fromIndex == lastTrackedIndex && toIndex == lastTrackedIndex) {
                return Integer.MIN_VALUE;
            }

            // Moved to a new page
            return (toIndex != lastTrackedIndex) ? toIndex : fromIndex;
        }

        // Fallback when adapter indices are not reported (-1)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && dy > 0 && dy < MIN_VERTICAL_SCROLL_DELTA_PX) {
            return Integer.MIN_VALUE;
        }
        return lastTrackedIndex;
    }

    private void handleInstagramScroll(AccessibilityEvent event) {
        int evaluated = evaluateNewScrollIndex(event, lastInstagramIndex);
        if (evaluated == Integer.MIN_VALUE) {
            return;
        }
        if (evaluated <= -1000) {
            lastInstagramIndex = -(evaluated + 1000);
            return;
        }

        long now = SystemClock.elapsedRealtime();
        if (now - lastInstagramCountTime < COOLDOWN_MS) {
            return;
        }
        lastInstagramCountTime = now;
        lastInstagramIndex = evaluated;

        String today = AppDatabase.getTodayDateString();
        if (prefsHelper.isDebugModeEnabled()) {
            Log.d(DEBUG_TAG, "Counted Instagram Reel scroll (" + today
                    + ") idx=" + lastInstagramIndex
                    + " from=" + event.getFromIndex()
                    + " to=" + event.getToIndex());
        }

        AppDatabase.databaseWriteExecutor.execute(() -> {
            dailyCountDao.incrementInstagram(today);
            prefsHelper.recordHourlyScroll();
            checkDailyLimitAndNotify(today, true);
        });
    }

    private static final List<String> YOUTUBE_TITLE_IDS = Arrays.asList(
            "reel_player_title", "reel_video_title", "shorts_video_title", "shorts_title", "reel_title", "video_title");

    private void observeYoutubePage(AccessibilityNodeInfo root) {
        String identity = extractYoutubePageIdentity(root);
        if (youtubeTracker.observe(identity, SystemClock.elapsedRealtime())) recordYoutubePage();
        mainHandler.removeCallbacks(settleYoutube);
        if (youtubeTracker.hasPending()) {
            mainHandler.postDelayed(settleYoutube, youtubeTracker.remaining(SystemClock.elapsedRealtime()));
        }
    }

    private void settleYoutubePage() {
        if (!PACKAGE_YOUTUBE.equals(activeShortPackage)) return;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || root.getPackageName() == null
                || !PACKAGE_YOUTUBE.contentEquals(root.getPackageName()) || !isInsideYoutubeShorts(root)) {
            reconcileWindow(root);
            return;
        }
        observeYoutubePage(root);
    }

    // Only the centered video's title is used. Likes, comments, captions and other changing
    // UI text cannot create a page transition. Some YouTube versions expose no stable title.
    private String extractYoutubePageIdentity(AccessibilityNodeInfo root) {
        String best = "";
        int bestDistance = Integer.MAX_VALUE;
        int titleY = (int) (getResources().getDisplayMetrics().heightPixels * .78f);
        Rect bounds = new Rect();
        for (String id : YOUTUBE_TITLE_IDS) {
            List<AccessibilityNodeInfo> nodes = root.findAccessibilityNodeInfosByViewId(PACKAGE_YOUTUBE + ":id/" + id);
            if (nodes == null) continue;
            for (AccessibilityNodeInfo node : nodes) {
                if (node == null || !node.isVisibleToUser()) continue;
                node.getBoundsInScreen(bounds);
                if (bounds.isEmpty() || bounds.bottom <= 0
                        || bounds.top >= getResources().getDisplayMetrics().heightPixels) continue;
                CharSequence text = node.getText();
                if (text == null || text.length() == 0) text = node.getContentDescription();
                if (text == null) continue;
                String title = text.toString().trim();
                int distance = Math.abs(bounds.centerY() - titleY);
                if (!title.isEmpty() && distance < bestDistance) {
                    best = title;
                    bestDistance = distance;
                }
            }
        }
        if (!best.isEmpty()) {
            return best;
        }
        // Fallback for modern Litho/Compose YouTube builds where legacy XML title IDs are absent:
        // collect stable lower-screen creator handle (@...) and title text while ignoring counters/buttons.
        return extractYoutubeStableLowerText(root);
    }

    private String extractYoutubeStableLowerText(AccessibilityNodeInfo root) {
        if (root == null) return "";
        int screenH = getResources().getDisplayMetrics().heightPixels;
        int minY = (int) (screenH * 0.45f);
        int maxY = (int) (screenH * 0.94f);
        StringBuilder sb = new StringBuilder();
        collectYoutubeLowerIdentity(root, minY, maxY, new Rect(), sb, 0, new int[]{0});
        return sb.toString();
    }

    private void collectYoutubeLowerIdentity(
            AccessibilityNodeInfo node,
            int minY,
            int maxY,
            Rect bounds,
            StringBuilder out,
            int depth,
            int[] visited
    ) {
        if (node == null || depth > 26 || visited[0]++ >= 420 || out.length() >= 140) return;
        if (node.isVisibleToUser()) {
            CharSequence textCs = node.getText();
            CharSequence descCs = node.getContentDescription();
            String candidate = null;
            if (textCs != null && textCs.length() >= 3
                    && com.scrollbuddy.app.utils.MindfulLogic.isStableYoutubeShortIdentityText(textCs.toString())) {
                candidate = textCs.toString().trim();
            } else if (descCs != null && descCs.length() >= 3
                    && com.scrollbuddy.app.utils.MindfulLogic.isStableYoutubeShortIdentityText(descCs.toString())) {
                candidate = descCs.toString().trim();
            }
            if (candidate != null) {
                node.getBoundsInScreen(bounds);
                int cy = bounds.centerY();
                if (!bounds.isEmpty() && cy >= minY && cy <= maxY) {
                    out.append(candidate).append('|');
                }
            }
        }
        int childCount = node.getChildCount();
        for (int i = 0; i < childCount && out.length() < 140; i++) {
            collectYoutubeLowerIdentity(node.getChild(i), minY, maxY, bounds, out, depth + 1, visited);
        }
    }

    private void handleYoutubeScroll(AccessibilityEvent event, AccessibilityNodeInfo rootNode) {
        long now = SystemClock.elapsedRealtime();
        if (now - lastYoutubeCountTime < COOLDOWN_MS) {
            return;
        }

        int fromIndex = event.getFromIndex();
        int toIndex = event.getToIndex();
        int dy = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                ? Math.abs(event.getScrollDeltaY())
                : -1;

        boolean indexChanged = false;
        int nextIndex = lastYoutubeIndex;
        if (fromIndex >= 0 && toIndex >= 0) {
            if (lastYoutubeIndex == -1) {
                nextIndex = toIndex;
                indexChanged = (fromIndex != 0 || toIndex != 0);
            } else if (fromIndex != lastYoutubeIndex || toIndex != lastYoutubeIndex) {
                nextIndex = (toIndex != lastYoutubeIndex) ? toIndex : fromIndex;
                indexChanged = true;
            }
        }

        // YouTube Shorts recycles a single-item viewport so fromIndex/toIndex often stays 0->0.
        // Accept a real vertical swipe (dy >= 35px) or a changed visible Short identity (text or contentDesc).
        boolean realVerticalSwipe = (dy >= MIN_VERTICAL_SCROLL_DELTA_PX);
        String currentSignature = extractYoutubePageIdentity(rootNode);
        if (currentSignature.isEmpty()) {
            currentSignature = extractYoutubeShortSignature(rootNode);
        }
        boolean contentChanged = !currentSignature.isEmpty()
                && !lastYoutubeSignature.isEmpty()
                && !currentSignature.equals(lastYoutubeSignature);

        if (!indexChanged && !realVerticalSwipe && !contentChanged) {
            if (lastYoutubeIndex == -1 && fromIndex >= 0) {
                lastYoutubeIndex = toIndex;
            }
            if (lastYoutubeSignature.isEmpty() && !currentSignature.isEmpty()) {
                lastYoutubeSignature = currentSignature;
            }
            return;
        }

        lastYoutubeCountTime = now;
        lastYoutubeIndex = nextIndex;
        if (!currentSignature.isEmpty()) {
            lastYoutubeSignature = currentSignature;
            youtubeTracker.observe(currentSignature, now);
        }

        if (prefsHelper.isDebugModeEnabled()) {
            Log.d(DEBUG_TAG, "Counted YouTube Short scroll idx=" + lastYoutubeIndex
                    + " from=" + fromIndex
                    + " to=" + toIndex
                    + " dy=" + dy
                    + " indexChanged=" + indexChanged
                    + " realSwipe=" + realVerticalSwipe
                    + " contentChanged=" + contentChanged);
        }
        recordYoutubePageInternal();
    }

    private String extractYoutubeShortSignature(AccessibilityNodeInfo rootNode) {
        if (rootNode == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        collectYoutubeTextSignature(rootNode, sb, 0, new int[]{0});
        return sb.toString();
    }

    private void collectYoutubeTextSignature(
            AccessibilityNodeInfo node,
            StringBuilder out,
            int depth,
            int[] visitedCount
    ) {
        if (node == null || depth > 24 || visitedCount[0] >= 320 || out.length() >= 140) {
            return;
        }
        visitedCount[0]++;

        if (node.isVisibleToUser()) {
            CharSequence text = node.getText();
            CharSequence desc = node.getContentDescription();
            if (text != null && com.scrollbuddy.app.utils.MindfulLogic.isStableYoutubeShortIdentityText(text.toString())) {
                out.append(text.toString().trim()).append('|');
            } else if (desc != null && com.scrollbuddy.app.utils.MindfulLogic.isStableYoutubeShortIdentityText(desc.toString())) {
                out.append(desc.toString().trim()).append('|');
            }
        }

        int childCount = node.getChildCount();
        for (int i = 0; i < childCount && out.length() < 140; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                collectYoutubeTextSignature(child, out, depth + 1, visitedCount);
            }
        }
    }

    private void recordYoutubePage() {
        long now = SystemClock.elapsedRealtime();
        if (now - lastYoutubeCountTime < COOLDOWN_MS) {
            return;
        }
        lastYoutubeCountTime = now;
        recordYoutubePageInternal();
    }

    private void recordYoutubePageInternal() {
        String today = AppDatabase.getTodayDateString();
        AppDatabase.databaseWriteExecutor.execute(() -> {
            dailyCountDao.incrementYoutube(today);
            prefsHelper.recordHourlyScroll();
            checkDailyLimitAndNotify(today, false);
        });
    }

    private void checkDailyLimitAndNotify(String today, boolean isInstagram) {
        DailyCount updated = dailyCountDao.getTodayCountSync(today);
        if (updated == null) {
            return;
        }
        int dailyLimit = prefsHelper.getDailyLimit();
        int total = updated.getTotalCount();
        cachedDate = today;
        cachedIgCount = updated.instagramCount;
        cachedYtCount = updated.youtubeCount;
        cachedTodayTotal = total;

        ScrollBuddyWidgetProvider.requestUpdate(getApplicationContext());

        // Track rapid scrolling within the 2-minute velocity window (Burst A: 5/30s, Burst B: 10/2m)
        long now = SystemClock.elapsedRealtime();
        recordDwellWatchIfQualified(now);
        lastClipStartElapsedMs = now;
        recentScrollTimestamps.addLast(now);
        while (!recentScrollTimestamps.isEmpty() && now - recentScrollTimestamps.peekFirst() > 120_000L) {
            recentScrollTimestamps.removeFirst();
        }

        // Milestone micro speech bubbles & crisp tactile haptics
        int halfPoint = Math.max(1, dailyLimit / 2);
        int warnPoint = Math.max(1, (int) Math.ceil(dailyLimit * 0.80f));
        if (dailyLimit >= 6 && total == halfPoint) {
            vibratePattern();
            mainHandler.post(() -> FloatingOverlayService.showMicroBubble(
                    getApplicationContext(), "halfway there"));
        } else if (dailyLimit >= 6 && total == warnPoint && total < dailyLimit) {
            vibratePattern();
            mainHandler.post(() -> FloatingOverlayService.showMicroBubble(
                    getApplicationContext(), (dailyLimit - total) + " Reels left in today's budget"));
        } else if (total == dailyLimit && dailyLimit > 0) {
            // Swipe-boundary priming + 3-minute looping final-clip failsafe (§4.3)
            com.scrollbuddy.app.utils.HapticHelper.vibrateLowTick(this, prefsHelper, 0.7f);
            mainHandler.post(() -> {
                FloatingOverlayService.showMicroBubble(
                        getApplicationContext(), total + "/" + dailyLimit + " — Last one!");
                mainHandler.removeCallbacks(finalClipFailsafeRunnable);
                mainHandler.postDelayed(finalClipFailsafeRunnable,
                        com.scrollbuddy.app.utils.MindfulLogic.FINAL_CLIP_LOOP_FAILSAFE_MS);
            });
        } else if (com.scrollbuddy.app.utils.MindfulLogic.isFastSwipeBurst(
                new java.util.ArrayList<>(recentScrollTimestamps), now)
                && now - lastRapidNudgeTime > com.scrollbuddy.app.utils.MindfulLogic.BURST_NUDGE_SUPPRESSION_MS) {
            lastRapidNudgeTime = now;
            prefsHelper.recordBurstActiveNow(System.currentTimeMillis());
            com.scrollbuddy.app.utils.HapticHelper.vibrateLowTick(this, prefsHelper, 0.6f);
            mainHandler.post(() -> FloatingOverlayService.triggerBurstInterrupt(
                    getApplicationContext(), "Fast-forwarding clips — anything worth watching?"));
        }

        int appLimit = isInstagram ? prefsHelper.getInstagramLimit() : prefsHelper.getYoutubeLimit();
        int appCount = isInstagram ? cachedIgCount : cachedYtCount;
        int timeLimitMin = prefsHelper.getDailyTimeLimitMinutes();
        int watchedSec = prefsHelper.getWatchSeconds(today);
        boolean hitTimeLimit = timeLimitMin > 0 && watchedSec >= (timeLimitMin * 60);
        // Fire shield cleanly on the swipe PAST the final budgeted reel (total > limit) or watch-time cap
        boolean hitAppLimit = appLimit > 0 && appCount > appLimit;
        boolean hitCombinedLimit = dailyLimit > 0 && total > dailyLimit;

        if (dailyLimit > 0 && total >= dailyLimit) {
            if (!today.equals(prefsHelper.getLastNotifiedDate())) {
                prefsHelper.setLastNotifiedDate(today);
                NotificationHelper.showDailyLimitNotification(
                        getApplicationContext(), total, dailyLimit);
            }
        }

        // The current clip is included in the grant. Consume it when swiping away.
        if (prefsHelper.isSnoozeActive()) {
            int remaining = prefsHelper.consumeSnoozeReel();
            if (remaining > 0) {
                if (remaining == 1) {
                    com.scrollbuddy.app.utils.HapticHelper.vibrateFinalReelDoublePulse(this, prefsHelper);
                    mainHandler.post(() -> FloatingOverlayService.showMicroBubble(
                            getApplicationContext(), "Last clip · Shield on next swipe"));
                }
                return;
            }
            prefsHelper.setLimitShieldSnoozeUntil(0L);
            prefsHelper.setActiveVeilMode(0);
            if (prefsHelper.isFocusOrBedtimeActiveNow()) {
                mainHandler.post(() -> triggerShieldImmediatelyIfBlocked(isInstagram));
                return;
            }
        }

        if (hitTimeLimit || hitAppLimit || hitCombinedLimit) {
            if (prefsHelper.isLimitShieldEnabled()
                    && PermissionHelper.canDrawOverlays(this)
                    && System.currentTimeMillis() >= prefsHelper.getLimitShieldSnoozeUntil()) {
                vibratePattern();
                lastShieldTriggerTime = SystemClock.elapsedRealtime();
                int displayCount = hitAppLimit ? appCount : total;
                int displayLimit = hitAppLimit ? appLimit : dailyLimit;
                mainHandler.post(() -> {
                    String expected = isInstagram ? PACKAGE_INSTAGRAM : PACKAGE_YOUTUBE;
                    if (!expected.equals(activeShortPackage)) return;
                    isShieldCurrentlyShown = true;
                    setPillVisible(false);
                    FloatingOverlayService.showLimitShield(
                            getApplicationContext(), displayCount, displayLimit, false);
                });
            }
        }
    }

    private void vibrateTick() {
        VibrationEffect effect = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                ? VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
                : VibrationEffect.createOneShot(22L, 120);
        performVibration(effect);
    }

    private void vibratePattern() {
        long[] timings = new long[]{0L, 45L, 65L, 55L};
        int[] amplitudes = new int[]{0, 210, 0, 230};
        performVibration(VibrationEffect.createWaveform(timings, amplitudes, -1));
    }

    private void performVibration(VibrationEffect effect) {
        if (prefsHelper == null || !prefsHelper.isHapticsEnabled()) {
            return;
        }
        try {
            Vibrator vibrator;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager vm = (VibratorManager) getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                vibrator = vm != null ? vm.getDefaultVibrator() : null;
            } else {
                vibrator = getSystemService(Vibrator.class);
            }
            if (vibrator == null || !vibrator.hasVibrator()) {
                return;
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                VibrationAttributes attrs = new VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_ACCESSIBILITY)
                        .build();
                vibrator.vibrate(effect, attrs);
            } else {
                vibrator.vibrate(effect);
            }
        } catch (Exception ignored) {
        }
    }

    private void logDebugViewIds(
            String packageName,
            AccessibilityEvent event,
            AccessibilityNodeInfo rootNode
    ) {
        long now = SystemClock.elapsedRealtime();
        if (now - lastDebugLogTime < DEBUG_LOG_COOLDOWN_MS) {
            return;
        }
        lastDebugLogTime = now;

        String eventTypeName = AccessibilityEvent.eventTypeToString(event.getEventType());
        AccessibilityNodeInfo source = event.getSource();
        String sourceId = source != null ? String.valueOf(source.getViewIdResourceName()) : "null";
        String sourceClass = source != null ? String.valueOf(source.getClassName()) : "null";

        Set<String> collectedIds = new LinkedHashSet<>();
        if (rootNode != null) {
            collectViewIds(rootNode, collectedIds, 0, new int[]{0});
        }

        Log.d(DEBUG_TAG, "pkg=" + packageName
                + " | event=" + eventTypeName
                + " | from=" + event.getFromIndex()
                + " | to=" + event.getToIndex()
                + " | sourceId=" + sourceId
                + " | sourceClass=" + sourceClass
                + " | viewIds=" + collectedIds);
    }

    private void collectViewIds(
            AccessibilityNodeInfo node,
            Set<String> outIds,
            int depth,
            int[] visitedCount
    ) {
        if (node == null || depth > MAX_TRAVERSAL_DEPTH || visitedCount[0] >= MAX_DEBUG_NODES) {
            return;
        }
        visitedCount[0]++;

        String viewId = node.getViewIdResourceName();
        if (viewId != null && !viewId.isEmpty()) {
            outIds.add(viewId);
        }

        int childCount = node.getChildCount();
        for (int i = 0; i < childCount; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                collectViewIds(child, outIds, depth + 1, visitedCount);
            }
        }
    }

    @Override
    public void onInterrupt() {
        isTargetAppForeground = false;
        isShieldCurrentlyShown = false;
        lastInstagramIndex = -1;
        lastYoutubeIndex = -1;
        youtubeTracker.reset();
        activeShortPackage = "";
        pillVisible = false;
        if (mainHandler != null) {
            mainHandler.removeCallbacksAndMessages(null);
        }
        FloatingOverlayService.notifyTargetAppActive(this, false);
        FloatingOverlayService.hideLimitShield(this);
    }

    @Override
    public void onDestroy() {
        activeInstance = null;
        super.onDestroy();
        isTargetAppForeground = false;
        isShieldCurrentlyShown = false;
        lastInstagramIndex = -1;
        lastYoutubeIndex = -1;
        youtubeTracker.reset();
        activeShortPackage = "";
        pillVisible = false;
        if (mainHandler != null) {
            mainHandler.removeCallbacksAndMessages(null);
        }
        FloatingOverlayService.notifyTargetAppActive(this, false);
        FloatingOverlayService.hideLimitShield(this);
    }
}
