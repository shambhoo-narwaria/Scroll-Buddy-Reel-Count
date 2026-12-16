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
    private static final String PACKAGE_SYSTEM_UI = "com.android.systemui";

    private static final String DEBUG_TAG = "ScrollBuddyDebug";
    private static final long COOLDOWN_MS = 1200L;
    private static final long FOREGROUND_CHECK_INTERVAL_MS = 1500L;
    private static final long DEBUG_LOG_COOLDOWN_MS = 500L;
    private static final int MAX_TRAVERSAL_NODES = 300;
    private static final int MAX_DEBUG_NODES = 160;
    private static final int MAX_TRAVERSAL_DEPTH = 24;
    private static final int MIN_VERTICAL_SCROLL_DELTA_PX = 35;

    // Strict full-screen Instagram Reels viewer container IDs (excludes inline feed clips_video_container)
    private static final List<String> INSTAGRAM_REELS_VIEWER_IDS = Arrays.asList(
            "clips_viewer_view_pager",
            "clips_viewer_root",
            "clips_swipe_refresh_container",
            "clips_viewer_video_layout"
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

    // YouTube Shorts player / overlay ID substrings (matched only when Home/Watch feeds are absent)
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

    private PrefsHelper prefsHelper;
    private DailyCountDao dailyCountDao;
    private Handler mainHandler;

    private long lastInstagramCountTime = 0L;
    private long lastYoutubeCountTime = 0L;
    private int lastInstagramIndex = -1;
    private int lastYoutubeIndex = -1;
    private String lastYoutubeSignature = "";

    private long lastDebugLogTime = 0L;
    private long lastShieldTriggerTime = 0L;
    private long lastRapidNudgeTime = 0L;
    private long lastSeenResetVersion = -1L;
    private long shortFormTickMs = 0L;
    private boolean isInShortFormSession = false;
    private boolean isTargetAppForeground = false;
    private boolean isShieldCurrentlyShown = false;
    private volatile int cachedTodayTotal = 0;
    private volatile int cachedIgCount = 0;
    private volatile int cachedYtCount = 0;
    private volatile String cachedDate = "";
    private final Deque<Long> recentScrollTimestamps = new ArrayDeque<>();

    private final Runnable foregroundWatcher = new Runnable() {
        @Override
        public void run() {
            if (!isTargetAppForeground) {
                return;
            }
            AccessibilityNodeInfo root = getRootInActiveWindow();
            String activePkg = null;
            if (root != null && root.getPackageName() != null) {
                activePkg = root.getPackageName().toString();
            }

            if (PACKAGE_INSTAGRAM.equals(activePkg)
                    || PACKAGE_YOUTUBE.equals(activePkg)
                    || PACKAGE_SYSTEM_UI.equals(activePkg)
                    || getPackageName().equals(activePkg)) {
                boolean shieldOpen = FloatingOverlayService.isShieldVisible;
                if (root != null
                        && (PACKAGE_INSTAGRAM.equals(activePkg) || PACKAGE_YOUTUBE.equals(activePkg))) {
                    boolean isIg = PACKAGE_INSTAGRAM.equals(activePkg);
                    if (shieldOpen) {
                        // While shield covers the video area, ONLY hide if user switched to a non-short-form tab
                        if (hasUserSwitchedAwayFromShortForm(isIg, root)) {
                            isShieldCurrentlyShown = false;
                            FloatingOverlayService.hideLimitShield(ScrollCounterAccessibilityService.this);
                        }
                    } else {
                        boolean inShortForm = isIg
                                ? isInsideInstagramReels(root)
                                : isInsideYoutubeShorts(root);
                        updateWatchTimeSession(inShortForm);
                        if (inShortForm) {
                            syncLimitShieldForCurrentTab(isIg, root);
                        }
                    }
                }
                mainHandler.postDelayed(this, FOREGROUND_CHECK_INTERVAL_MS);
            } else {
                updateWatchTimeSession(false);
                isTargetAppForeground = false;
                isShieldCurrentlyShown = false;
                lastInstagramIndex = -1;
                lastYoutubeIndex = -1;
                lastYoutubeSignature = "";
                FloatingOverlayService.notifyTargetAppActive(
                        ScrollCounterAccessibilityService.this, false);
            }
        }
    };

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        prefsHelper = new PrefsHelper(this);
        dailyCountDao = AppDatabase.getInstance(this).dailyCountDao();
        mainHandler = new Handler(Looper.getMainLooper());
        NotificationHelper.createNotificationChannel(this);
        refreshCachedTodayCount();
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
        if (event == null || event.getPackageName() == null) {
            return;
        }

        if (prefsHelper == null) {
            prefsHelper = new PrefsHelper(this);
        }
        if (dailyCountDao == null) {
            dailyCountDao = AppDatabase.getInstance(this).dailyCountDao();
        }
        if (mainHandler == null) {
            mainHandler = new Handler(Looper.getMainLooper());
        }

        String packageName = event.getPackageName().toString();
        boolean isInstagram = PACKAGE_INSTAGRAM.equals(packageName);
        boolean isYoutube = PACKAGE_YOUTUBE.equals(packageName);

        if (!isInstagram && !isYoutube) {
            return;
        }

        int eventType = event.getEventType();
        if (eventType != AccessibilityEvent.TYPE_VIEW_SCROLLED
                && eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                && eventType != AccessibilityEvent.TYPE_VIEW_CLICKED) {
            return;
        }

        markTargetAppForeground();

        AccessibilityNodeInfo rootNode = getRootInActiveWindow();
        if (prefsHelper.isDebugModeEnabled() && eventType != AccessibilityEvent.TYPE_VIEW_CLICKED) {
            logDebugViewIds(packageName, event, rootNode);
        }

        if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                || eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                if (isInstagram) {
                    lastInstagramIndex = -1;
                } else {
                    lastYoutubeIndex = -1;
                    lastYoutubeSignature = "";
                }
            }
            if (eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
                if (FloatingOverlayService.isShieldVisible
                        && isClickOnNonShortFormTab(isInstagram, event)) {
                    isShieldCurrentlyShown = false;
                    FloatingOverlayService.hideLimitShield(this);
                    return;
                }
                if (!FloatingOverlayService.isShieldVisible
                        && isClickOnShortFormTab(isInstagram, event)) {
                    triggerShieldImmediatelyIfBlocked(isInstagram);
                    return;
                }
            }
            if (rootNode != null) {
                syncLimitShieldForCurrentTab(isInstagram, rootNode);
            }
            Runnable recheck = () -> {
                AccessibilityNodeInfo delayedRoot = getRootInActiveWindow();
                if (delayedRoot != null && delayedRoot.getPackageName() != null) {
                    String pkg = delayedRoot.getPackageName().toString();
                    if (PACKAGE_INSTAGRAM.equals(pkg)) {
                        syncLimitShieldForCurrentTab(true, delayedRoot);
                    } else if (PACKAGE_YOUTUBE.equals(pkg)) {
                        syncLimitShieldForCurrentTab(false, delayedRoot);
                    }
                }
            };
            mainHandler.postDelayed(recheck, 180L);
            mainHandler.postDelayed(recheck, 500L);
            return;
        }

        if (rootNode == null) {
            return;
        }

        if (isIgnoredScrollEvent(event)) {
            return;
        }

        if (isInstagram) {
            if (isInsideInstagramReels(rootNode)) {
                syncLimitShieldForCurrentTab(true, rootNode);
                if (isValidInstagramScrollSource(event)) {
                    handleInstagramScroll(event);
                }
            } else {
                lastInstagramIndex = -1;
                if (isShieldCurrentlyShown) {
                    isShieldCurrentlyShown = false;
                    FloatingOverlayService.hideLimitShield(this);
                }
            }
        } else {
            if (isInsideYoutubeShorts(rootNode)) {
                syncLimitShieldForCurrentTab(false, rootNode);
                if (isValidYoutubeScrollSource(event)) {
                    handleYoutubeScroll(event, rootNode);
                }
            } else {
                lastYoutubeIndex = -1;
                lastYoutubeSignature = "";
                if (isShieldCurrentlyShown) {
                    isShieldCurrentlyShown = false;
                    FloatingOverlayService.hideLimitShield(this);
                }
            }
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
        if (System.currentTimeMillis() < prefsHelper.getLimitShieldSnoozeUntil()) {
            return;
        }
        if (prefsHelper.isFocusOrBedtimeActiveNow()) {
            lastShieldTriggerTime = SystemClock.elapsedRealtime();
            isShieldCurrentlyShown = true;
            vibratePattern();
            FloatingOverlayService.showLimitShield(this, cachedTodayTotal, prefsHelper.getDailyLimit(), true);
            return;
        }
        if (!prefsHelper.isLimitShieldEnabled()) {
            return;
        }
        String today = AppDatabase.getTodayDateString();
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
        if (node.isSelected()) {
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

    private void syncLimitShieldForCurrentTab(boolean isInstagram, AccessibilityNodeInfo rootNode) {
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

        boolean inShortForm = isInstagram
                ? isInsideInstagramReels(rootNode)
                : isInsideYoutubeShorts(rootNode);

        updateWatchTimeSession(inShortForm);

        // Optional: show top pill ONLY when inside Reels/Shorts
        if (prefsHelper.isFloatingOverlayEnabled() && prefsHelper.isPillOnlyInShortForm()) {
            FloatingOverlayService.notifyTargetAppActive(this, inShortForm);
        }

        if (!inShortForm) {
            isShieldCurrentlyShown = false;
            return;
        }

        if (System.currentTimeMillis() < prefsHelper.getLimitShieldSnoozeUntil()) {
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

    private void markTargetAppForeground() {
        if (!prefsHelper.isFloatingOverlayEnabled() || !PermissionHelper.canDrawOverlays(this)) {
            if (isTargetAppForeground) {
                isTargetAppForeground = false;
                mainHandler.removeCallbacks(foregroundWatcher);
            }
            return;
        }

        if (!isTargetAppForeground) {
            isTargetAppForeground = true;
            if (!prefsHelper.isPillOnlyInShortForm()) {
                FloatingOverlayService.notifyTargetAppActive(this, true);
            }
        }
        mainHandler.removeCallbacks(foregroundWatcher);
        mainHandler.postDelayed(foregroundWatcher, FOREGROUND_CHECK_INTERVAL_MS);
    }

    private boolean isIgnoredScrollEvent(AccessibilityEvent event) {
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
            String lowerId = sourceId.toLowerCase(Locale.US);
            for (String keyword : YOUTUBE_SHORTS_ID_KEYWORDS) {
                if (lowerId.contains(keyword)) {
                    return isNodeFullscreen(source, 0.75f, 0.55f);
                }
            }
        }

        return isNodeFullscreen(source, 0.75f, 0.55f);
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

    private boolean isInsideInstagramReels(AccessibilityNodeInfo rootNode) {
        if (hasAnyVisibleViewId(rootNode, PACKAGE_INSTAGRAM, INSTAGRAM_HOME_INDICATOR_IDS, false)) {
            return false;
        }

        if (hasAnyVisibleViewId(rootNode, PACKAGE_INSTAGRAM, INSTAGRAM_REELS_VIEWER_IDS, true)) {
            return true;
        }

        if (isAnyTabSelected(rootNode, PACKAGE_INSTAGRAM, INSTAGRAM_NON_REELS_TABS)) {
            return false;
        }

        return isTabSelected(rootNode, PACKAGE_INSTAGRAM, "clips_tab")
                && hasFullscreenViewPager2(rootNode);
    }

    private boolean isInsideYoutubeShorts(AccessibilityNodeInfo rootNode) {
        // 1. Reject YouTube Home / Search / Subscriptions feed or regular video player
        if (hasAnyVisibleViewId(rootNode, PACKAGE_YOUTUBE, YOUTUBE_NON_SHORTS_IDS, false)) {
            return false;
        }

        // 2. Check for any visible YouTube Shorts player/overlay ID keyword in the tree
        if (containsAnyIdKeywordInTree(rootNode, YOUTUBE_SHORTS_ID_KEYWORDS, 0, new int[]{0})) {
            return true;
        }

        // 3. Fallback for newer YouTube builds with obfuscated IDs:
        //    Shorts bottom tab is selected OR Shorts-specific "Remix" action is visible
        return hasYoutubeShortsAccessibilityMarkers(rootNode, 0, new int[]{0});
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
            if (child != null) {
                if (containsAnyIdKeywordInTree(child, keywords, depth + 1, visitedCount)) {
                    return true;
                }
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
            if (child != null) {
                if (hasYoutubeShortsAccessibilityMarkers(child, depth + 1, visitedCount)) {
                    return true;
                }
            }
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
        // Accept a real vertical swipe (dy >= 35px) or a changed visible Short text signature.
        boolean realVerticalSwipe = (dy >= MIN_VERTICAL_SCROLL_DELTA_PX);
        String currentSignature = extractYoutubeShortSignature(rootNode);
        boolean contentChanged = !currentSignature.isEmpty()
                && !lastYoutubeSignature.isEmpty()
                && !currentSignature.equals(lastYoutubeSignature);

        if (!indexChanged && !realVerticalSwipe && !contentChanged) {
            // Initialize baseline on first settle event without counting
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
        }

        String today = AppDatabase.getTodayDateString();
        if (prefsHelper.isDebugModeEnabled()) {
            Log.d(DEBUG_TAG, "Counted YouTube Short scroll (" + today
                    + ") idx=" + lastYoutubeIndex
                    + " from=" + fromIndex
                    + " to=" + toIndex
                    + " dy=" + dy
                    + " indexChanged=" + indexChanged
                    + " realSwipe=" + realVerticalSwipe
                    + " contentChanged=" + contentChanged);
        }

        AppDatabase.databaseWriteExecutor.execute(() -> {
            dailyCountDao.incrementYoutube(today);
            prefsHelper.recordHourlyScroll();
            checkDailyLimitAndNotify(today, false);
        });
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
        if (node == null || depth > 14 || visitedCount[0] >= 100 || out.length() >= 120) {
            return;
        }
        visitedCount[0]++;

        if (node.isVisibleToUser()) {
            CharSequence text = node.getText();
            if (text != null) {
                String t = text.toString().trim();
                if (t.length() >= 3 && !t.equalsIgnoreCase("Shorts")
                        && !t.equalsIgnoreCase("Subscribe")
                        && !t.equalsIgnoreCase("Subscribed")) {
                    out.append(t).append('|');
                }
            }
        }

        int childCount = node.getChildCount();
        for (int i = 0; i < childCount && out.length() < 120; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                collectYoutubeTextSignature(child, out, depth + 1, visitedCount);
            }
        }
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

        // Track rapid scrolling (4+ scrolls within 14 seconds)
        long now = SystemClock.elapsedRealtime();
        recentScrollTimestamps.addLast(now);
        while (!recentScrollTimestamps.isEmpty() && now - recentScrollTimestamps.peekFirst() > 14_000L) {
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
                    getApplicationContext(), "almost at your limit"));
        } else if (dailyLimit - total == 5 && dailyLimit > 10) {
            vibrateTick();
            mainHandler.post(() -> FloatingOverlayService.showMicroBubble(
                    getApplicationContext(), "only 5 scrolls left"));
        } else if (recentScrollTimestamps.size() >= 4 && now - lastRapidNudgeTime > 25_000L) {
            lastRapidNudgeTime = now;
            vibratePattern();
            mainHandler.post(() -> FloatingOverlayService.showMicroBubble(
                    getApplicationContext(), "whoa slow down!"));
        } else {
            vibrateTick();
        }

        int appLimit = isInstagram ? prefsHelper.getInstagramLimit() : prefsHelper.getYoutubeLimit();
        int appCount = isInstagram ? cachedIgCount : cachedYtCount;
        boolean hitAppLimit = appLimit > 0 && appCount >= appLimit;
        boolean hitCombinedLimit = dailyLimit > 0 && total >= dailyLimit;

        if (hitCombinedLimit) {
            if (!today.equals(prefsHelper.getLastNotifiedDate())) {
                prefsHelper.setLastNotifiedDate(today);
                NotificationHelper.showDailyLimitNotification(
                        getApplicationContext(), total, dailyLimit);
            }
        }

        if (hitAppLimit || hitCombinedLimit) {
            vibratePattern();
            if (prefsHelper.isLimitShieldEnabled()
                    && PermissionHelper.canDrawOverlays(this)
                    && System.currentTimeMillis() >= prefsHelper.getLimitShieldSnoozeUntil()) {
                lastShieldTriggerTime = SystemClock.elapsedRealtime();
                isShieldCurrentlyShown = true;
                int displayCount = hitAppLimit ? appCount : total;
                int displayLimit = hitAppLimit ? appLimit : dailyLimit;
                mainHandler.post(() -> FloatingOverlayService.showLimitShield(
                        getApplicationContext(), displayCount, displayLimit, false));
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
                vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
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
        lastInstagramIndex = -1;
        lastYoutubeIndex = -1;
        if (mainHandler != null) {
            mainHandler.removeCallbacks(foregroundWatcher);
        }
        FloatingOverlayService.notifyTargetAppActive(this, false);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        isTargetAppForeground = false;
        lastInstagramIndex = -1;
        lastYoutubeIndex = -1;
        if (mainHandler != null) {
            mainHandler.removeCallbacks(foregroundWatcher);
        }
        FloatingOverlayService.notifyTargetAppActive(this, false);
    }
}
