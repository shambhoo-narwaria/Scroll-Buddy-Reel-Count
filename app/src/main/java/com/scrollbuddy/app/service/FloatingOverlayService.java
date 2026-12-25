package com.scrollbuddy.app.service;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.WindowMetrics;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;

import com.scrollbuddy.app.R;
import com.scrollbuddy.app.data.AppDatabase;
import com.scrollbuddy.app.data.DailyCount;
import com.scrollbuddy.app.ui.CuteBotView;
import com.scrollbuddy.app.ui.ParachuteBotView;
import com.scrollbuddy.app.ui.MainActivity;
import com.scrollbuddy.app.utils.PermissionHelper;
import com.scrollbuddy.app.utils.PrefsHelper;
import com.scrollbuddy.app.utils.AppearanceManager;

import java.util.Locale;

public class FloatingOverlayService extends Service {

    private static volatile FloatingOverlayService instance;
    private Context appearanceContext;

    private LayoutInflater appearanceInflater() { return LayoutInflater.from(appearanceContext); }
    private int appearanceColor(int resource) { return appearanceContext.getColor(resource); }

    /** Refresh the floating pill when the setting changes while the service is running. */
    public static void refreshAppearance() {
        FloatingOverlayService service = instance;
        if (service == null) return;
        new Handler(Looper.getMainLooper()).post(() -> {
            if (instance != service) return;
            service.appearanceContext = AppearanceManager.themedContext(service);
            if (service.accentAnimator != null) service.accentAnimator.cancel();
            if (service.windowManager != null && service.isOverlayAdded && service.overlayView != null) {
                try { service.windowManager.removeView(service.overlayView); } catch (IllegalArgumentException ignored) { }
                service.isOverlayAdded = false;
            }
            service.overlayView = null;
            service.accentTier = -1;
            service.lastWasPillShown = false;
            service.setupOverlayView();
            service.updateOverlayVisibility();
        });
    }

    public static final String ACTION_START = "com.scrollbuddy.app.action.OVERLAY_START";
    public static final String ACTION_STOP = "com.scrollbuddy.app.action.OVERLAY_STOP";
    public static final String ACTION_SHOW_TARGET_APP = "com.scrollbuddy.app.action.OVERLAY_SHOW_TARGET_APP";
    public static final String ACTION_HIDE_TARGET_APP = "com.scrollbuddy.app.action.OVERLAY_HIDE_TARGET_APP";
    public static final String ACTION_SHOW_LIMIT_SHIELD = "com.scrollbuddy.app.action.SHOW_LIMIT_SHIELD";
    public static final String ACTION_HIDE_LIMIT_SHIELD = "com.scrollbuddy.app.action.HIDE_LIMIT_SHIELD";
    public static final String ACTION_SHOW_MICRO_BUBBLE = "com.scrollbuddy.app.action.SHOW_MICRO_BUBBLE";
    public static final String ACTION_BURST_INTERRUPT = "com.scrollbuddy.app.action.BURST_INTERRUPT";
    public static final String ACTION_REFRESH_STYLE = "com.scrollbuddy.app.action.REFRESH_STYLE";
    private static final String ACTION_SHORT_SESSION = "com.scrollbuddy.app.action.SHORT_SESSION";
    private static final String EXTRA_SESSION = "session_active";
    private static final String ACTION_SHOW_PRE_ENTRY = "com.scrollbuddy.app.action.SHOW_PRE_ENTRY";
    private static final String ACTION_DISMISS_PRE_ENTRY = "com.scrollbuddy.app.action.DISMISS_PRE_ENTRY";
    private static final String EXTRA_PRE_ENTRY_REASON = "extra_pre_entry_reason";
    private static final String EXTRA_PRE_ENTRY_LATE_NIGHT = "extra_pre_entry_late_night";

    private static final String EXTRA_TOTAL_COUNT = "extra_total_count";
    private static final String EXTRA_DAILY_LIMIT = "extra_daily_limit";
    private static final String EXTRA_IS_FOCUS_MODE = "extra_is_focus_mode";
    private static final String EXTRA_BUBBLE_TEXT = "extra_bubble_text";
    private static final long SNOOZE_DURATION_MS = 5 * 60 * 1000L;

    private static final String[][] SHIELD_PROMPTS = new String[][]{
            {
                    "Hey friend, your eyes deserve a breather",
                    "You've already scrolled %d Reels & Shorts today. The feed will still be here later — your peace of mind comes first.",
                    "Drink a full glass of water and stretch your shoulders for 30 seconds."
            },
            {
                    "Your cute scroll buddy is getting sleepy",
                    "That's %d clips watched today! Let's give your brain a quiet moment to recharge.",
                    "20-20-20 rule: Look at something 20 feet away for 20 seconds to relax your eyes."
            },
            {
                    "Pause & reclaim your next 10 minutes",
                    "You hit your %d-scroll limit (%d today). Future-you will be so proud you stopped right here.",
                    "Stand up, walk around the room, or step outside for a breath of fresh air."
            },
            {
                    "Plot twist: real life has better resolution",
                    "%d short videos in — your attention is too valuable to spend on autoplay.",
                    "Send a quick voice note or text to a friend you haven't talked to lately."
            },
            {
                    "Your brain just whispered \"thank you\"",
                    "Stopping at %d/%d is a superpower. Let's trade endless swipes for something that actually feels good.",
                    "Read 2 pages of a book, or listen to one favorite song with your eyes closed."
            },
            {
                    "Whoa, you reached today's mindful limit!",
                    "No guilt — just a gentle nudge from your scroll buddy. You set this %d-scroll limit for a reason!",
                    "Take 5 slow, deep breaths: inhale 4 seconds, hold 4, exhale 6."
            },
            {
                    "Let's save some dopamine for tomorrow",
                    "%d clips is plenty for one day. Stepping away now makes tomorrow feel sharper and calmer.",
                    "Write down one small thing you want to finish or enjoy next."
            },
            {
                    "Tiny break, big energy boost",
                    "You've crossed %d/%d today. Close the loop and do one small thing for yourself right now.",
                    "Tidy one tiny spot around your desk or grab a healthy snack."
            }
    };

    private WindowManager windowManager;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    // Top Floating Pill views
    private View overlayView;
    private CuteBotView cuteBotView;
    private TextView igCountText;
    private TextView ytCountText;
    private TextView limitChipText;
    private TextView microBubbleText;
    private WindowManager.LayoutParams layoutParams;
    private ValueAnimator accentAnimator;
    private int accentColor = 0x663F506C, accentTier = -1;
    private boolean shortSession;

    // Roaming "Focus-Breaker" CuteBot overlay state
    private View roamingView;
    private CuteBotView roamingBotView;
    private TextView roamingBubbleText;
    private View roamingActionsView;
    private WindowManager.LayoutParams roamingParams;
    private boolean isRoamingAdded = false;
    private boolean isRoamingActive = false;
    private int lastRoamRoutine = -1;
    private long roamCooldownUntil = 0L;
    private long snoozeStartedAtMs = 0L;
    private final java.util.Random roamRandom = new java.util.Random();
    private ValueAnimator roamMoveAnimator;
    private ValueAnimator parachuteAnimator;
    private ValueAnimator roamPuffAnimator;
    private int roamBaseSizeDp = 72;
    private int routinesSinceReturn = 0;
    private boolean isBotOutside = false;
    private boolean catchHold = false;
    private final Runnable chainRunnable = this::runChainedRoutine;
    private final Runnable roamCatchTimeoutRunnable = this::forceReturnBotToIsland;
    private final Runnable roamScheduler = this::maybeStartRoamingRoutine;
    private final Runnable breakTicker = new Runnable() {
        @Override public void run() {
            if (limitChipText == null || !isOverlayAdded) return;
            long now = System.currentTimeMillis();
            int breakSec = com.scrollbuddy.app.utils.MindfulLogic.secondsRemaining(prefsHelper.getMindfulBreakEnd(), now);
            if (breakSec > 0) {
                limitChipText.setText(String.format(Locale.getDefault(), "%d:%02d break", breakSec / 60, breakSec % 60));
                limitChipText.setTextColor(appearanceColor(R.color.panel_success));
                mainHandler.postDelayed(this, 1000L);
                return;
            }
            prefsHelper.settleMindfulBreak(now);
            boolean snoozeOn = prefsHelper.isSnoozeActive();
            int reelsLeft = snoozeOn ? prefsHelper.getSnoozeReelsRemaining() : 0;
            if (snoozeOn) {
                limitChipText.setText(reelsLeft == 1 ? "Last clip · 1 left" : reelsLeft + " clips left");
                limitChipText.setTextColor(appearanceColor(R.color.panel_warning));
                mainHandler.postDelayed(this, 1000L);
                return;
            }
            hideSensoryVeil();
            int snoozeSec = com.scrollbuddy.app.utils.MindfulLogic.secondsRemaining(prefsHelper.getLimitShieldSnoozeUntil(), now);
            if (snoozeSec > 0) {
                limitChipText.setText(String.format(Locale.getDefault(), "%d:%02d snooze", snoozeSec / 60, snoozeSec % 60));
                limitChipText.setTextColor(appearanceColor(R.color.panel_warning));
                mainHandler.postDelayed(this, 1000L);
                return;
            }
            snoozeStartedAtMs = 0L;
            int total = Math.max(0, lastIgCount) + Math.max(0, lastYtCount);
            int limit = Math.max(1, prefsHelper.getDailyLimit());
            limitChipText.setText(total + "/" + limit);
            float ratio = (float) total / limit;
            limitChipText.setTextColor(ratio >= 1.0f ? appearanceColor(R.color.panel_danger) : ratio >= 0.80f ? appearanceColor(R.color.panel_warning) : appearanceColor(R.color.panel_muted));
        }
    };

    public static volatile boolean isShieldVisible = false;
    public static volatile boolean isPillCurrentlyVisible = false;
    public static volatile boolean isPreEntryVisible = false;
    public static volatile long lastPreEntryCompletedElapsedMs = 0L;

    // Mindful Limit Shield views
    private View shieldView;
    private WindowManager.LayoutParams shieldParams;
    private CuteBotView shieldBotView;
    private View shieldRing;
    private com.scrollbuddy.app.ui.SighProgressRingView sighProgressRing;
    private TextView sighTimerLabel;
    private View exitAfterHoldBtn;
    private ValueAnimator breathingAnimator;
    private ValueAnimator holdUnlockAnimator;
    private ValueAnimator emergencyHoldAnimator;
    private Runnable shieldBreakTicker;
    private Runnable shieldCooldownTicker;
    private boolean strictBreathCompleted;
    private final Runnable resetDizzyRunnable = this::resetDizzyExpression;
    private boolean shieldInCooldownWall = false;
    private boolean lastWasPillShown = false;

    private void resetDizzyExpression() {
        if (cuteBotView != null && prefsHelper != null) {
            int limit = Math.max(1, prefsHelper.getDailyLimit());
            int total = Math.max(0, lastIgCount) + Math.max(0, lastYtCount);
            float ratio = (float) total / limit;
            cuteBotView.setExpression(com.scrollbuddy.app.utils.MindfulLogic.selectContextExpression(
                    ratio, false, java.time.LocalTime.now().getHour(), 0));
        }
    }
    private String pendingSnoozeLabel = "Unlock a few more reels";

    // Stage 0 Pre-Entry Card & Localized Sensory Dampening Veil
    private View preEntryView;
    private boolean isPreEntryAdded = false;
    private Runnable preEntryUnlockRunnable;
    private View sensoryVeilView;
    private boolean isVeilAdded = false;
    private final android.content.BroadcastReceiver screenReceiver = new android.content.BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction()) && breathingAnimator != null) {
                breathingAnimator.cancel();
            }
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                cancelRoamingImmediately();
                hideSensoryVeil();
                dismissPreEntryOverlay();
                if (accentAnimator != null) accentAnimator.cancel();
            } else if (Intent.ACTION_SCREEN_ON.equals(intent.getAction())) {
                scheduleNextRoamCheck(currentRoamInitialDelayMs());
            }
        }
    };
    private boolean isShieldAdded = false;

    private PrefsHelper prefsHelper;
    private AppDatabase database;
    private LiveData<DailyCount> todayLiveData;
    private String observedDate;

    private int lastIgCount = -1;
    private int lastYtCount = -1;

    private boolean isTargetAppActive = false;
    private boolean isOverlayAdded = false;

    private final Runnable hideBubbleRunnable = () -> {
        if (microBubbleText != null && microBubbleText.getVisibility() == View.VISIBLE) {
            microBubbleText.animate()
                    .alpha(0f)
                    .setDuration(220L)
                    .withEndAction(() -> microBubbleText.setVisibility(View.GONE))
                    .start();
        }
    };

    private final Observer<DailyCount> countObserver = dailyCount -> {
        int ig = dailyCount != null ? dailyCount.instagramCount : 0;
        int yt = dailyCount != null ? dailyCount.youtubeCount : 0;

        boolean igIncreased = lastIgCount >= 0 && ig > lastIgCount;
        boolean ytIncreased = lastYtCount >= 0 && yt > lastYtCount;

        lastIgCount = ig;
        lastYtCount = yt;

        if (igCountText != null) {
            igCountText.setText(String.valueOf(ig));
            if (igIncreased) {
                animateCountPop(igCountText);
            }
        }
        if (ytCountText != null) {
            ytCountText.setText(String.valueOf(yt));
            if (ytIncreased) {
                animateCountPop(ytCountText);
            }
        }

        if (cuteBotView != null && prefsHelper != null) {
            int limit = Math.max(1, prefsHelper.getDailyLimit());
            int total = ig + yt;
            float ratio = (float) total / limit;
            int snoozeLeftNow = prefsHelper.isSnoozeActive() ? prefsHelper.getSnoozeReelsRemaining() : 0;
            cuteBotView.setBotStyle(prefsHelper.getBotStyle());
            cuteBotView.setAccessory(prefsHelper.getBotAccessory());
            cuteBotView.setNightCapAuto(prefsHelper.isInNightWindowNow());
            cuteBotView.setFinalReelFlag(total == limit || snoozeLeftNow == 1);
            cuteBotView.setLimitProgress(ratio);
            updatePillAccent(ratio);
            if (limitChipText != null) {
                long nowMs = System.currentTimeMillis();
                boolean snoozeActive = prefsHelper.isSnoozeActive();
                int reelsLeft = snoozeActive ? prefsHelper.getSnoozeReelsRemaining() : 0;
                if (snoozeActive) {
                    limitChipText.setText(reelsLeft == 1 ? "Last clip · 1 left" : reelsLeft + " clips left");
                    limitChipText.setTextColor(appearanceColor(R.color.panel_warning));
                } else if (prefsHelper.getMindfulBreakEnd() <= nowMs && prefsHelper.getLimitShieldSnoozeUntil() <= nowMs) {
                    limitChipText.setText(total + "/" + limit);
                    if (ratio >= 1.0f) {
                        limitChipText.setTextColor(appearanceColor(R.color.panel_danger));
                    } else if (ratio >= 0.80f) {
                        limitChipText.setTextColor(appearanceColor(R.color.panel_warning));
                    } else {
                        limitChipText.setTextColor(appearanceColor(R.color.panel_muted));
                    }
                }
            }
            if (igIncreased || ytIncreased) {
                cuteBotView.reactToScroll();
                if (isOverLimitNow() || isSnoozedNow()) {
                    scheduleNextRoamCheck(3500L);
                }
            }
        }
    };

    public static void startOverlay(Context context) {
        sendAction(context, ACTION_START);
    }

    public static void setShortSession(Context context, boolean active) {
        Intent intent = new Intent(context, FloatingOverlayService.class)
                .setAction(ACTION_SHORT_SESSION).putExtra(EXTRA_SESSION, active);
        try { context.startService(intent); } catch (IllegalStateException | SecurityException ignored) {}
    }

    public static void showPreEntryCard(Context context, String reason, boolean lateNight) {
        if (!PermissionHelper.canDrawOverlays(context)) return;
        Intent intent = new Intent(context, FloatingOverlayService.class)
                .setAction(ACTION_SHOW_PRE_ENTRY)
                .putExtra(EXTRA_PRE_ENTRY_REASON, reason)
                .putExtra(EXTRA_PRE_ENTRY_LATE_NIGHT, lateNight);
        try { context.startService(intent); } catch (IllegalStateException | SecurityException ignored) {}
    }

    public static void dismissPreEntryCard(Context context) {
        sendAction(context, ACTION_DISMISS_PRE_ENTRY);
    }

    public static void stopOverlay(Context context) {
        Intent intent = new Intent(context, FloatingOverlayService.class);
        intent.setAction(ACTION_STOP);
        try {
            context.startService(intent);
        } catch (Exception ignored) {
            try {
                context.stopService(intent);
            } catch (Exception ignoredAgain) {
            }
        }
    }

    public static void notifyTargetAppActive(Context context, boolean active) {
        PrefsHelper prefs = new PrefsHelper(context);
        if (!PermissionHelper.canDrawOverlays(context)) {
            return;
        }
        if (!prefs.isFloatingOverlayEnabled() && active) {
            return;
        }
        sendAction(context, active ? ACTION_SHOW_TARGET_APP : ACTION_HIDE_TARGET_APP);
    }

    public static void showMicroBubble(Context context, String message) {
        PrefsHelper prefs = new PrefsHelper(context);
        if (!prefs.isFloatingOverlayEnabled() || !PermissionHelper.canDrawOverlays(context)) {
            return;
        }
        Intent intent = new Intent(context, FloatingOverlayService.class);
        intent.setAction(ACTION_SHOW_MICRO_BUBBLE);
        intent.putExtra(EXTRA_BUBBLE_TEXT, message);
        try {
            context.startService(intent);
        } catch (IllegalStateException | SecurityException ignored) {
        }
    }

    public static void refreshStyle(Context context) {
        if (!PermissionHelper.canDrawOverlays(context)) {
            return;
        }
        PrefsHelper prefs = new PrefsHelper(context);
        if (!prefs.isFloatingOverlayEnabled()) {
            return;
        }
        sendAction(context, ACTION_REFRESH_STYLE);
    }

    public static void showLimitShield(Context context, int totalCount, int dailyLimit, boolean isFocusMode) {
        PrefsHelper prefs = new PrefsHelper(context);
        if (!PermissionHelper.canDrawOverlays(context)) {
            return;
        }
        if (!isFocusMode && !prefs.isLimitShieldEnabled()) {
            return;
        }
        Intent intent = new Intent(context, FloatingOverlayService.class);
        intent.setAction(ACTION_SHOW_LIMIT_SHIELD);
        intent.putExtra(EXTRA_TOTAL_COUNT, totalCount);
        intent.putExtra(EXTRA_DAILY_LIMIT, dailyLimit);
        intent.putExtra(EXTRA_IS_FOCUS_MODE, isFocusMode);
        try {
            context.startService(intent);
        } catch (IllegalStateException | SecurityException ignored) {
        }
    }

    public static void hideLimitShield(Context context) {
        sendAction(context, ACTION_HIDE_LIMIT_SHIELD);
    }

    /** Stage 1 non-blocking velocity burst cue: 3s Dizzy CuteBot + wobble + bubble. */
    public static void triggerBurstInterrupt(Context context, String message) {
        PrefsHelper prefs = new PrefsHelper(context);
        if (!prefs.isFloatingOverlayEnabled() || !PermissionHelper.canDrawOverlays(context)) {
            return;
        }
        Intent intent = new Intent(context, FloatingOverlayService.class);
        intent.setAction(ACTION_BURST_INTERRUPT);
        intent.putExtra(EXTRA_BUBBLE_TEXT, message);
        try {
            context.startService(intent);
        } catch (IllegalStateException | SecurityException ignored) {
        }
    }

    private static void sendAction(Context context, String action) {
        Intent intent = new Intent(context, FloatingOverlayService.class);
        intent.setAction(action);
        try {
            context.startService(intent);
        } catch (IllegalStateException | SecurityException ignored) {
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        appearanceContext = AppearanceManager.themedContext(this);
        android.content.IntentFilter screenFilter = new android.content.IntentFilter(Intent.ACTION_SCREEN_OFF);
        screenFilter.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(screenReceiver, screenFilter);
        prefsHelper = new PrefsHelper(this);
        database = AppDatabase.getInstance(this);
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        setupOverlayView();
        bindTodayLiveData();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!PermissionHelper.canDrawOverlays(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }

        ensureTodayDateObserved();

        String action = intent != null ? intent.getAction() : ACTION_START;
        if (ACTION_SHORT_SESSION.equals(action)) {
            boolean active = intent.getBooleanExtra(EXTRA_SESSION, false);
            shortSession = active;
            if (!active) {
                cancelRoamingImmediately();
                hideSensoryVeil();
                dismissPreEntryOverlay();
            } else {
                scheduleNextRoamCheck(currentRoamInitialDelayMs());
                if (isSnoozedNow() && prefsHelper.getActiveVeilMode() > 0) {
                    showSensoryVeil(prefsHelper.getActiveVeilMode());
                }
            }
            return START_STICKY;
        }
        if (ACTION_SHOW_PRE_ENTRY.equals(action)) {
            String reason = intent.getStringExtra(EXTRA_PRE_ENTRY_REASON);
            boolean lateNight = intent.getBooleanExtra(EXTRA_PRE_ENTRY_LATE_NIGHT, false);
            presentPreEntryOverlay(reason, lateNight);
            return START_STICKY;
        }
        if (ACTION_DISMISS_PRE_ENTRY.equals(action)) {
            dismissPreEntryOverlay();
            return START_STICKY;
        }

        if (ACTION_STOP.equals(action)) {
            isTargetAppActive = false;
            updateOverlayVisibility();
            if (!isShieldAdded) {
                stopSelf();
                return START_NOT_STICKY;
            }
            return START_NOT_STICKY;
        } else if (ACTION_REFRESH_STYLE.equals(action)) {
            if (!isAnyRoamingEnabled()) {
                cancelRoamingImmediately();
            } else {
                scheduleNextRoamCheck(currentRoamInitialDelayMs());
            }
            if (cuteBotView != null) {
                cuteBotView.setBotStyle(prefsHelper.getBotStyle());
                cuteBotView.setAccessory(prefsHelper.getBotAccessory());
            }
            if (shieldBotView != null) {
                shieldBotView.setBotStyle(prefsHelper.getBotStyle());
                shieldBotView.setAccessory(prefsHelper.getBotAccessory());
            }
            if (roamingBotView != null) {
                roamingBotView.setBotStyle(prefsHelper.getBotStyle());
                roamingBotView.setAccessory(prefsHelper.getBotAccessory());
            }
            return START_STICKY;
        } else if (ACTION_BURST_INTERRUPT.equals(action)) {
            String msg = intent != null ? intent.getStringExtra(EXTRA_BUBBLE_TEXT) : null;
            if (isTargetAppActive) {
                if (cuteBotView != null) {
                    cuteBotView.setExpression(com.scrollbuddy.app.utils.MindfulLogic.EXPR_DIZZY);
                    cuteBotView.reactToScroll();
                    mainHandler.removeCallbacks(resetDizzyRunnable);
                    mainHandler.postDelayed(resetDizzyRunnable, 3000L);
                }
                if (msg != null && !msg.isEmpty()) {
                    displayMicroBubble(msg, 3000L);
                }
            }
            return START_STICKY;
        } else if (ACTION_SHOW_MICRO_BUBBLE.equals(action)) {
            String msg = intent != null ? intent.getStringExtra(EXTRA_BUBBLE_TEXT) : null;
            if (msg != null && !msg.isEmpty() && isTargetAppActive) {
                displayMicroBubble(msg);
            }
            return START_STICKY;
        } else if (ACTION_SHOW_LIMIT_SHIELD.equals(action)) {
            int total = intent.getIntExtra(EXTRA_TOTAL_COUNT, Math.max(0, lastIgCount + lastYtCount));
            int limit = intent.getIntExtra(EXTRA_DAILY_LIMIT, prefsHelper.getDailyLimit());
            boolean isFocusMode = intent.getBooleanExtra(EXTRA_IS_FOCUS_MODE, false);
            presentLimitShield(total, limit, isFocusMode);
            return START_STICKY;
        } else if (ACTION_HIDE_LIMIT_SHIELD.equals(action)) {
            dismissLimitShield();
            if (!prefsHelper.isFloatingOverlayEnabled()) {
                stopSelf();
                return START_NOT_STICKY;
            }
            return START_STICKY;
        } else if (ACTION_SHOW_TARGET_APP.equals(action)) {
            isTargetAppActive = true;
            updateOverlayVisibility();
        } else if (ACTION_HIDE_TARGET_APP.equals(action)) {
            isTargetAppActive = false;
            updateOverlayVisibility();
            if (!prefsHelper.isFloatingOverlayEnabled() && !isShieldAdded) {
                stopSelf();
                return START_NOT_STICKY;
            }
        } else {
            updateOverlayVisibility();
        }

        if (!prefsHelper.isFloatingOverlayEnabled() && !isShieldAdded) {
            stopSelf();
            return START_NOT_STICKY;
        }

        return START_STICKY;
    }

    private void displayMicroBubble(String message) {
        displayMicroBubble(message, 2600L);
    }

    private void displayMicroBubble(String message, long durationMs) {
        if (microBubbleText == null || overlayView == null || overlayView.getVisibility() != View.VISIBLE) {
            return;
        }
        mainHandler.removeCallbacks(hideBubbleRunnable);
        microBubbleText.animate().cancel();
        microBubbleText.setText(message);
        microBubbleText.setAlpha(0f);
        microBubbleText.setVisibility(View.VISIBLE);
        microBubbleText.animate().alpha(1f).setDuration(180L).start();
        mainHandler.postDelayed(hideBubbleRunnable, Math.max(1200L, durationMs));
    }

    // ==================== Roaming "Focus-Breaker" CuteBot Engine ====================

    private boolean isOverLimitNow() {
        if (prefsHelper == null) return false;
        int total = Math.max(0, lastIgCount) + Math.max(0, lastYtCount);
        int dailyLimit = prefsHelper.getDailyLimit();
        if (dailyLimit > 0 && total >= dailyLimit) return true;
        int igLimit = prefsHelper.getInstagramLimit();
        if (igLimit > 0 && lastIgCount >= igLimit) return true;
        int ytLimit = prefsHelper.getYoutubeLimit();
        if (ytLimit > 0 && lastYtCount >= ytLimit) return true;
        int timeLimitMin = prefsHelper.getDailyTimeLimitMinutes();
        if (timeLimitMin > 0) {
            int watched = prefsHelper.getWatchSeconds(AppDatabase.getTodayDateString());
            if (watched >= timeLimitMin * 60) return true;
        }
        return false;
    }

    private boolean isSnoozedNow() {
        return prefsHelper != null && prefsHelper.isSnoozeActive();
    }

    private boolean isAnyRoamingEnabled() {
        return prefsHelper != null
                && (prefsHelper.isBotRoamingEnabled() || prefsHelper.isBotRoamingBeforeLimitEnabled());
    }

    private long currentRoamInitialDelayMs() {
        return com.scrollbuddy.app.utils.MindfulLogic.roamInitialDelayMs(isOverLimitNow() || isSnoozedNow());
    }

    private long currentRoamIntervalMs() {
        return com.scrollbuddy.app.utils.MindfulLogic.randomRoamIntervalMs(
                isOverLimitNow() || isSnoozedNow(), currentRoamEscalationTier(), roamRandom);
    }

    private void scheduleNextRoamCheck(long delayMs) {
        mainHandler.removeCallbacks(roamScheduler);
        if (!isAnyRoamingEnabled()) return;
        if (!shortSession || !isTargetAppActive || isShieldAdded || isShieldVisible) return;
        if (isRoamingActive) return;
        mainHandler.postDelayed(roamScheduler, Math.max(1000L, delayMs));
    }

    private void maybeStartRoamingRoutine() {
        if (prefsHelper == null || windowManager == null || !PermissionHelper.canDrawOverlays(this)) return;
        if (isRoamingActive) return;
        android.os.PowerManager power = getSystemService(android.os.PowerManager.class);
        if (power != null && !power.isInteractive()) return;

        long now = android.os.SystemClock.elapsedRealtime();
        boolean shouldRoam = com.scrollbuddy.app.utils.MindfulLogic.shouldRoamOnScreen(
                shortSession && isTargetAppActive,
                isOverLimitNow(),
                isSnoozedNow(),
                isShieldAdded || isShieldVisible,
                prefsHelper.isBotRoamingEnabled(),
                prefsHelper.isBotRoamingBeforeLimitEnabled(),
                now,
                roamCooldownUntil
        );
        if (!shouldRoam) {
            if (shortSession && isTargetAppActive && !isShieldAdded && isAnyRoamingEnabled()) {
                long retry = roamCooldownUntil > now ? Math.min(15_000L, roamCooldownUntil - now + 200L) : 10_000L;
                scheduleNextRoamCheck(retry);
            }
            return;
        }

        routinesSinceReturn = 0;
        catchHold = false;
        lastRoamRoutine = pickRoamRoutineWithFlight();
        prepareRoamSize();
        switch (lastRoamRoutine) {
            case 0:
                runEscapeBottomWalkRoutine();
                break;
            case 1:
                runEdgePeekRoutine();
                break;
            case 2:
                runCenterHopRoutine();
                break;
            case 3:
                runParachuteGlideRoutine();
                break;
            case 4:
                runPuffAlmostBurstRoutine();
                break;
            case 5:
                runSpinZoomiesRoutine();
                break;
            case 6:
                runWaveSignRoutine();
                break;
            case 8:
                runParachuteGlideRoutine();
                break;
            default:
                runCornerSneakPeekRoutine();
                break;
        }
    }

    private boolean ensureRoamingOverlayAdded() {
        if (windowManager == null || !PermissionHelper.canDrawOverlays(this)) return false;
        if (isRoamingAdded && roamingView != null && roamingParams != null) {
            if (roamingBotView != null && prefsHelper != null) {
                roamingBotView.setBotStyle(prefsHelper.getBotStyle());
                roamingBotView.setAccessory(prefsHelper.getBotAccessory());
                roamingBotView.setLimitProgress(1.0f);
            }
            return true;
        }

        roamingView = appearanceInflater().inflate(R.layout.layout_roaming_bot, null);
        roamingBotView = roamingView.findViewById(R.id.cute_bot_roaming);
        roamingBubbleText = roamingView.findViewById(R.id.tv_roaming_bubble);
        roamingActionsView = roamingView.findViewById(R.id.roaming_actions);

        if (prefsHelper != null) {
            roamingBotView.setBotStyle(prefsHelper.getBotStyle());
            roamingBotView.setAccessory(prefsHelper.getBotAccessory());
        }
        roamingBotView.setLimitProgress(1.0f);

        roamingBotView.setOnClickListener(v -> {
            if (!isRoamingActive) return;
            foldParachuteImmediately();
            com.scrollbuddy.app.utils.HapticHelper.vibrateCatchTap(this, prefsHelper);
            roamingBotView.reactToTap();
            roamingBotView.setWalkingMode(false, 0f);
            roamingBotView.setPeekMode(false, true);
            roamingBotView.setPuffTension(0f);
            roamingBotView.setZoomiesSpin(false);
            if (roamMoveAnimator != null) roamMoveAnimator.cancel();
            if (roamPuffAnimator != null) roamPuffAnimator.cancel();
            mainHandler.removeCallbacks(roamScheduler);
            mainHandler.removeCallbacks(chainRunnable);
            catchHold = true;
            setRoamingBubble("Caught me! Ready for a break?");
            if (roamingActionsView != null) {
                roamingActionsView.setVisibility(View.VISIBLE);
            }
            // Auto-return to island if user doesn't tap an action within 6s
            mainHandler.removeCallbacks(roamCatchTimeoutRunnable);
            mainHandler.postDelayed(roamCatchTimeoutRunnable, 6000L);
        });

        roamingView.findViewById(R.id.btn_roam_done).setOnClickListener(v -> {
            mainHandler.removeCallbacks(roamCatchTimeoutRunnable);
            rewardMindfulExit(AppDatabase.getTodayDateString());
            cancelRoamingImmediately();
            Intent homeIntent = new Intent(Intent.ACTION_MAIN);
            homeIntent.addCategory(Intent.CATEGORY_HOME);
            homeIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                startActivity(homeIntent);
            } catch (Exception ignored) {
            }
        });

        roamingView.findViewById(R.id.btn_roam_back).setOnClickListener(v -> {
            mainHandler.removeCallbacks(roamCatchTimeoutRunnable);
            roamCooldownUntil = android.os.SystemClock.elapsedRealtime() + 45_000L;
            forceReturnBotToIsland();
        });

        roamingParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
        );
        roamingParams.gravity = Gravity.TOP | Gravity.START;
        roamingParams.x = layoutParams != null ? layoutParams.x : 0;
        roamingParams.y = layoutParams != null ? layoutParams.y : 120;
        roamingView.setVisibility(View.GONE);

        try {
            windowManager.addView(roamingView, roamingParams);
            isRoamingAdded = true;
            return true;
        } catch (Exception ignored) {
            isRoamingAdded = false;
            roamingView = null;
            return false;
        }
    }

    private void removeRoamingOverlay() {
        if (windowManager != null && roamingView != null && isRoamingAdded) {
            try {
                windowManager.removeView(roamingView);
            } catch (IllegalArgumentException ignored) {
            }
        }
        isRoamingAdded = false;
        roamingView = null;
        roamingBotView = null;
        roamingBubbleText = null;
        roamingActionsView = null;
    }

    private int getStatusBarHeightPx() {
        int resId = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return resId > 0 ? getResources().getDimensionPixelSize(resId) : Math.round(28 * getResources().getDisplayMetrics().density);
    }

    private int getBottomSafeMarginPx() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int navH = 0;
        int resId = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        if (resId > 0) navH = getResources().getDimensionPixelSize(resId);
        return navH + Math.round(112 * dm.density);
    }

    private void setIslandBotEscaped(boolean escaped) {
        if (cuteBotView == null) return;
        cuteBotView.animate().cancel();
        cuteBotView.animate()
                .scaleX(escaped ? 0.25f : 1f)
                .scaleY(escaped ? 0.25f : 1f)
                .alpha(escaped ? 0.22f : 1f)
                .setDuration(220L)
                .start();
    }

    private void setRoamingBubble(String text) {
        if (roamingBubbleText == null) return;
        if (text == null || text.isEmpty()) {
            roamingBubbleText.setVisibility(View.GONE);
        } else {
            roamingBubbleText.setText(text);
            roamingBubbleText.setVisibility(View.VISIBLE);
        }
    }

    private int currentRoamEscalationTier() {
        int total = Math.max(0, lastIgCount) + Math.max(0, lastYtCount);
        int limit = prefsHelper != null ? Math.max(1, prefsHelper.getDailyLimit()) : 50;
        int overLimit = Math.max(0, total - limit);
        long snoozeElapsed = (isSnoozedNow() && snoozeStartedAtMs > 0L)
                ? Math.max(0L, System.currentTimeMillis() - snoozeStartedAtMs)
                : 0L;
        return com.scrollbuddy.app.utils.MindfulLogic.roamEscalationTier(overLimit, snoozeElapsed);
    }

    private void popOutOfIsland(String initialBubble) {
        final boolean alreadyOutside = isBotOutside;
        isBotOutside = true;
        isRoamingActive = true;
        setIslandBotEscaped(true);
        if (roamingActionsView != null) roamingActionsView.setVisibility(View.GONE);
        setRoamingBubble(initialBubble);

        // Defocus mode uses a much bigger CuteBot; size was rolled by prepareRoamSize().
        if (roamingBotView != null) {
            if (alreadyOutside) {
                float dens = getResources().getDisplayMetrics().density;
                int currentDp = Math.round(roamingBotView.getLayoutParams().width / dens);
                animateRoamingBotSizeDp(currentDp, roamBaseSizeDp, 320L,
                        new android.view.animation.OvershootInterpolator(1.3f), null);
            } else {
                setRoamingBotSizeDp(roamBaseSizeDp);
            }
        }

        if (alreadyOutside) {
            com.scrollbuddy.app.utils.HapticHelper.vibrateHopBounce(this, prefsHelper);
            roamingBotView.resumeAnimations();
            return;
        }
        com.scrollbuddy.app.utils.HapticHelper.vibratePopOut(this, prefsHelper);

        int startX = layoutParams != null ? layoutParams.x : 0;
        int startY = layoutParams != null ? layoutParams.y : getStatusBarHeightPx() + 20;
        roamingParams.x = startX;
        roamingParams.y = startY;
        roamingView.setVisibility(View.VISIBLE);
        roamingView.setAlpha(0f);
        roamingView.setScaleX(0.55f);
        roamingView.setScaleY(0.55f);
        try {
            updateRoamingWindowPosition();
        } catch (IllegalArgumentException ignored) {
        }
        roamingBotView.resumeAnimations();
        roamingView.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(240L).start();
    }

    private void animateRoamingPath(
            int fromX, int fromY,
            int toX, int toY,
            float arcHeightPx,
            long durationMs,
            Runnable onEnd
    ) {
        if (!isRoamingActive || roamingView == null || roamingParams == null || windowManager == null) return;
        // Every translation starts with a deployed canopy, including the trip home.
        if (roamingBotView instanceof ParachuteBotView) {
            ParachuteBotView pilot = (ParachuteBotView) roamingBotView;
            if (pilot.getFlightDeployment() < 0.99f) {
                expandParachuteBounds();
                animateParachute(1f, 360L, () -> animateRoamingPath(
                        fromX, fromY, toX, toY, arcHeightPx, durationMs, onEnd));
                return;
            }
        }
        if (roamMoveAnimator != null) roamMoveAnimator.cancel();

        roamMoveAnimator = ValueAnimator.ofFloat(0f, 1f);
        roamMoveAnimator.setDuration(durationMs);
        roamMoveAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        roamMoveAnimator.addUpdateListener(anim -> {
            if (!isRoamingActive || !isRoamingAdded || roamingView == null) {
                anim.cancel();
                return;
            }
            float t = (float) anim.getAnimatedValue();
            if (roamingBotView instanceof ParachuteBotView) {
                ParachuteBotView pilot = (ParachuteBotView) roamingBotView;
                if (pilot.getFlightDeployment() > 0f) {
                    float wind = (float) Math.sin(t * Math.PI * 3) * .35f;
                    float bank = Integer.compare(toX, fromX) * .55f * (float) Math.sin(t * Math.PI);
                    pilot.setFlightState(pilot.getFlightDeployment(), wind + bank);
                }
            }
            int curX = Math.round(fromX + (toX - fromX) * t);
            int linearY = Math.round(fromY + (toY - fromY) * t);
            int arcOffset = Math.round((float) (Math.sin(t * Math.PI) * arcHeightPx));
            roamingParams.x = curX;
            roamingParams.y = linearY - arcOffset;
            try {
                updateRoamingWindowPosition();
            } catch (IllegalArgumentException ignored) {
            }
        });
        roamMoveAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
            private boolean cancelled = false;

            @Override
            public void onAnimationCancel(android.animation.Animator animation) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (!cancelled && isRoamingActive && onEnd != null) {
                    onEnd.run();
                }
            }
        });
        roamMoveAnimator.start();
    }

    /** Routine 0: Hop out of Dynamic Island -> walk across bottom area -> hop back into Island. */
    private void runEscapeBottomWalkRoutine() {
        if (!ensureRoamingOverlayAdded()) return;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        float d = dm.density;
        int botPx = roamBotBoxPx();
        int topSafe = getStatusBarHeightPx() + Math.round(12 * d);
        int bottomSafe = getBottomSafeMarginPx();
        int walkY = com.scrollbuddy.app.utils.MindfulLogic.clampRoamingY(
                Math.round(dm.heightPixels * 0.68f), botPx, dm.heightPixels, topSafe, bottomSafe);
        int leftX = Math.round(18 * d);
        int rightX = Math.max(leftX + 40, dm.widthPixels - Math.round(170 * d));

        popOutOfIsland("I escaped the island! 👀");
        roamingBotView.setWalkingMode(true, -1f);

        animateRoamingPath(roamingParams.x, roamingParams.y, leftX, walkY, 26 * d, 950L, () -> {
            setRoamingBubble("Hey! Look at me instead ✨");
            roamingBotView.setWalkingMode(true, 1f);
            com.scrollbuddy.app.utils.HapticHelper.vibrateWalkStep(this, prefsHelper);
            mainHandler.postDelayed(() -> {
                if (isRoamingActive) {
                    com.scrollbuddy.app.utils.HapticHelper.vibrateWalkStep(this, prefsHelper);
                }
            }, 1250L);
            animateRoamingPath(leftX, walkY, rightX, walkY, 12 * d, 2600L, () -> {
                roamingBotView.setWalkingMode(false, 0f);
                roamingBotView.reactToTap();
                setRoamingBubble("Snooze is ticking — take a breather?");
                mainHandler.postDelayed(this::returnBotToIsland, 1800L);
            });
        });
    }

    /** Routine 1: Peek-a-boo from left screen edge, dash to right edge, then return to Island. */
    private void runEdgePeekRoutine() {
        if (!ensureRoamingOverlayAdded()) return;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        float d = dm.density;
        int botPx = roamBotBoxPx();
        int topSafe = getStatusBarHeightPx() + Math.round(12 * d);
        int bottomSafe = getBottomSafeMarginPx();
        int peekY = com.scrollbuddy.app.utils.MindfulLogic.clampRoamingY(
                Math.round(dm.heightPixels * 0.42f), botPx, dm.heightPixels, topSafe, bottomSafe);
        int leftEdgeX = Math.round(6 * d);
        int rightEdgeX = Math.max(leftEdgeX + 40, dm.widthPixels - Math.round((roamBaseSizeDp + 20) * d));

        popOutOfIsland("Psst... still watching?");
        roamingBotView.setWalkingMode(true, -1f);

        animateRoamingPath(roamingParams.x, roamingParams.y, leftEdgeX, peekY, 20 * d, 850L, () -> {
            roamingBotView.setPeekMode(true, true);
            roamingBotView.triggerBlink(true);
            com.scrollbuddy.app.utils.HapticHelper.vibrateEdgeKnock(this, prefsHelper);
            mainHandler.postDelayed(() -> {
                if (!isRoamingActive) return;
                setRoamingBubble("Blink break! Look over here 👀");
                roamingBotView.setWalkingMode(true, 1f);
                animateRoamingPath(leftEdgeX, peekY, rightEdgeX, peekY + Math.round(48 * d), 34 * d, 1400L, () -> {
                    roamingBotView.setPeekMode(true, false);
                    roamingBotView.reactToTap();
                    com.scrollbuddy.app.utils.HapticHelper.vibrateEdgeKnock(this, prefsHelper);
                    mainHandler.postDelayed(this::returnBotToIsland, 1600L);
                });
            }, 1300L);
        });
    }

    /** Routine 2: Playful zigzag hop across the screen with sparkles, then return to Island. */
    private void runCenterHopRoutine() {
        if (!ensureRoamingOverlayAdded()) return;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        float d = dm.density;
        int botPx = roamBotBoxPx();
        int topSafe = getStatusBarHeightPx() + Math.round(12 * d);
        int bottomSafe = getBottomSafeMarginPx();
        int midY = com.scrollbuddy.app.utils.MindfulLogic.clampRoamingY(
                Math.round(dm.heightPixels * 0.34f), botPx, dm.heightPixels, topSafe, bottomSafe);
        int lowY = com.scrollbuddy.app.utils.MindfulLogic.clampRoamingY(
                Math.round(dm.heightPixels * 0.56f), botPx, dm.heightPixels, topSafe, bottomSafe);
        int centerX = Math.max(16, (dm.widthPixels - Math.round(150 * d)) / 2);
        int sideX = Math.round(24 * d);

        popOutOfIsland("Boing! Come back to real life ✨");
        roamingBotView.setWalkingMode(true, 1f);

        animateRoamingPath(roamingParams.x, roamingParams.y, centerX, midY, 44 * d, 900L, () -> {
            roamingBotView.reactToTap();
            com.scrollbuddy.app.utils.HapticHelper.vibrateHopBounce(this, prefsHelper);
            animateRoamingPath(centerX, midY, sideX, lowY, 52 * d, 1000L, () -> {
                roamingBotView.setWalkingMode(false, 0f);
                roamingBotView.reactToTap();
                com.scrollbuddy.app.utils.HapticHelper.vibrateHopBounce(this, prefsHelper);
                setRoamingBubble("Tap me when you're ready to stop!");
                mainHandler.postDelayed(this::returnBotToIsland, 1900L);
            });
        });
    }

    /** Deploy a canopy, glide across the screen in three turns, then fold it for the return. */
    /** A longer flight across the screen. Coordinates describe the bot's square body. */
    private void runParachuteGlideRoutine() {
        if (!ensureRoamingOverlayAdded()) return;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        float d = dm.density;
        popOutOfIsland(null);
        if (!isRoamingActive || roamingParams == null) return;
        roamingBotView.setWalkingMode(false, 0f);
        roamingBotView.setPeekMode(false, true);
        roamingBotView.setPuffTension(0f);
        roamingBotView.setZoomiesSpin(false);
        int body = roamBotBoxPx();
        int top = getStatusBarHeightPx() + Math.round(20 * d) + Math.round(body * .68f);
        int bottom = Math.max(top, dm.heightPixels - getBottomSafeMarginPx() - body);
        int left = Math.round(12 * d);
        int right = Math.max(left, dm.widthPixels - body - Math.round(20 * d));
        int firstX = roamingParams.x < (left + right) / 2 ? right : left;
        int secondX = firstX == right ? left : right;
        int firstY = Math.max(top, Math.min(bottom, Math.round(dm.heightPixels * .30f)));
        int secondY = Math.max(top, Math.min(bottom, Math.round(dm.heightPixels * .48f)));
        int finalY = Math.max(top, Math.min(bottom, Math.round(dm.heightPixels * .63f)));
        int centerX = (left + right) / 2;
        animateRoamingPath(roamingParams.x, roamingParams.y, firstX, firstY, 8 * d, 1800L, () ->
                animateRoamingPath(firstX, firstY, secondX, secondY, 12 * d, 2400L, () ->
                        animateRoamingPath(secondX, secondY, centerX, finalY, 8 * d, 1500L, () ->
                                mainHandler.postDelayed(this::returnBotToIsland, 900L))));
    }

    /** Keep logical coordinates at the bot body while the canopy occupies space above it. */
    private void updateRoamingWindowPosition() {
        if (windowManager == null || roamingView == null || roamingParams == null) return;
        WindowManager.LayoutParams window = new WindowManager.LayoutParams();
        window.copyFrom(roamingParams);
        android.view.ViewGroup.LayoutParams body = roamingBotView != null ? roamingBotView.getLayoutParams() : null;
        if (body != null) window.y = Math.max(0, window.y - Math.max(0, body.height - body.width));
        windowManager.updateViewLayout(roamingView, window);
    }

    private void expandParachuteBounds() {
        if (roamingBotView == null) return;
        android.view.ViewGroup.LayoutParams body = roamingBotView.getLayoutParams();
        if (body == null || body.width <= 0) return;
        body.height = body.width + Math.round(body.width * .68f);
        roamingBotView.setLayoutParams(body);
        try { updateRoamingWindowPosition(); } catch (IllegalArgumentException ignored) { }
    }
    private void animateParachute(float target, long duration, Runnable onEnd) {
        if (!(roamingBotView instanceof ParachuteBotView)) return;
        ParachuteBotView pilot = (ParachuteBotView) roamingBotView;
        if (parachuteAnimator != null) {
            parachuteAnimator.removeAllListeners();
            parachuteAnimator.cancel();
        }
        parachuteAnimator = ValueAnimator.ofFloat(pilot.getFlightDeployment(), target);
        parachuteAnimator.setDuration(duration);
        parachuteAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        parachuteAnimator.addUpdateListener(a -> pilot.setFlightState((float) a.getAnimatedValue(), 0f));
        parachuteAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                parachuteAnimator = null;
                if (isRoamingActive && !catchHold && onEnd != null) onEnd.run();
            }
        });
        parachuteAnimator.start();
    }

    /** Restore square bounds when flight is interrupted or the overlay is removed. */
    private void foldParachuteImmediately() {
        if (parachuteAnimator != null) {
            parachuteAnimator.removeAllListeners();
            parachuteAnimator.cancel();
            parachuteAnimator = null;
        }
        if (!(roamingBotView instanceof ParachuteBotView)) return;
        ParachuteBotView pilot = (ParachuteBotView) roamingBotView;
        pilot.setFlightState(0f, 0f);
        android.view.ViewGroup.LayoutParams body = pilot.getLayoutParams();
        if (body == null || body.height <= body.width) return;
        body.height = body.width;
        pilot.setLayoutParams(body);
        try { updateRoamingWindowPosition(); } catch (IllegalArgumentException ignored) { }
    }
    private void setRoamingBotSizeDp(int sizeDp) {
        if (roamingBotView == null) return;
        int sizePx = Math.round(sizeDp * getResources().getDisplayMetrics().density);
        android.view.ViewGroup.LayoutParams lp = roamingBotView.getLayoutParams();
        if (lp != null && (lp.width != sizePx || lp.height != sizePx)) {
            boolean flying = lp.height > lp.width;
            lp.width = sizePx;
            lp.height = sizePx + (flying ? Math.round(sizePx * .68f) : 0);
            roamingBotView.setLayoutParams(lp);
            try { updateRoamingWindowPosition(); } catch (IllegalArgumentException ignored) { }
        }
    }

    private void animateRoamingBotSizeDp(
            int fromDp,
            int toDp,
            long durationMs,
            android.view.animation.Interpolator interpolator,
            Runnable onEnd
    ) {
        if (!isRoamingActive || roamingBotView == null) return;
        if (roamPuffAnimator != null) roamPuffAnimator.cancel();
        float d = getResources().getDisplayMetrics().density;
        int fromPx = Math.round(fromDp * d);
        int toPx = Math.round(toDp * d);
        roamPuffAnimator = ValueAnimator.ofInt(fromPx, toPx);
        roamPuffAnimator.setDuration(durationMs);
        if (interpolator != null) roamPuffAnimator.setInterpolator(interpolator);
        roamPuffAnimator.addUpdateListener(anim -> {
            if (!isRoamingActive || roamingBotView == null) {
                anim.cancel();
                return;
            }
            int px = (int) anim.getAnimatedValue();
            android.view.ViewGroup.LayoutParams lp = roamingBotView.getLayoutParams();
            if (lp != null) {
                boolean flying = lp.height > lp.width;
                lp.width = px;
                lp.height = px + (flying ? Math.round(px * .68f) : 0);
                roamingBotView.setLayoutParams(lp);
                try { updateRoamingWindowPosition(); } catch (IllegalArgumentException ignored) { }
            }
        });
        roamPuffAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
            private boolean cancelled = false;

            @Override
            public void onAnimationCancel(android.animation.Animator animation) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (!cancelled && isRoamingActive && onEnd != null) {
                    onEnd.run();
                }
            }
        });
        roamPuffAnimator.start();
    }

    /**
     * Routine 4 ("Puff-Up / Almost-Burst"): CuteBot inflates in 3 tense trembling puffs
     * (64dp -> 92dp -> 124dp) like it's about to pop, then playfully whoosh-deflates back
     * to normal size without bursting!
     */
    private void runPuffAlmostBurstRoutine() {
        if (!ensureRoamingOverlayAdded()) return;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        float d = dm.density;
        final int base = roamBaseSizeDp;
        final int s1 = Math.min(Math.round(base * 1.2f), 170);
        final int s2 = Math.min(Math.round(base * 1.45f), 188);
        final int s3 = Math.min(Math.round(base * 1.7f), 204);
        int maxBotPx = Math.round((s3 + 40) * d);
        int topSafe = getStatusBarHeightPx() + Math.round(16 * d);
        int bottomSafe = getBottomSafeMarginPx();
        int targetY = com.scrollbuddy.app.utils.MindfulLogic.clampRoamingY(
                Math.round(dm.heightPixels * 0.30f), maxBotPx, dm.heightPixels, topSafe, bottomSafe);
        int centerX = Math.max(16, (dm.widthPixels - Math.round((s3 + 16) * d)) / 2);

        popOutOfIsland("Uh-oh... too many reels 🎈");
        setRoamingBotSizeDp(base);
        roamingBotView.setWalkingMode(true, 0f);

        animateRoamingPath(roamingParams.x, roamingParams.y, centerX, targetY, 32 * d, 750L, () -> {
            // Puff stage 1: 64dp -> 86dp
            roamingBotView.setPuffTension(0.35f);
            com.scrollbuddy.app.utils.HapticHelper.vibratePuffTension(this, prefsHelper, 1);
            animateRoamingBotSizeDp(base, s1, 520L, new android.view.animation.OvershootInterpolator(1.2f), () -> {
                // Puff stage 2: 86dp -> 108dp
                setRoamingBubble("Whoa... I'm puffing up!!");
                roamingBotView.setPuffTension(0.70f);
                com.scrollbuddy.app.utils.HapticHelper.vibratePuffTension(this, prefsHelper, 2);
                animateRoamingBotSizeDp(s1, s2, 560L, new android.view.animation.OvershootInterpolator(1.4f), () -> {
                    // Puff stage 3 (almost-burst peak!):
                    setRoamingBubble("WAIT—I'M GONNA POP!! 🎈💥");
                    roamingBotView.setExpression(com.scrollbuddy.app.utils.MindfulLogic.EXPR_PLEADING);
                    roamingBotView.setPuffTension(1.0f);
                    com.scrollbuddy.app.utils.HapticHelper.vibratePuffTension(this, prefsHelper, 3);
                    animateRoamingBotSizeDp(s2, s3, 620L, new android.view.animation.OvershootInterpolator(1.5f), () -> {
                        // Hold tense for a beat, then WHOOSH deflate (no burst!)
                        mainHandler.postDelayed(() -> {
                            if (!isRoamingActive) return;
                            roamingBotView.setPuffTension(0f);
                            com.scrollbuddy.app.utils.HapticHelper.vibratePuffDeflate(this, prefsHelper);
                            setRoamingBubble("Phew!! Close one — take a breather? ✨");
                            animateRoamingBotSizeDp(s3, base, 480L,
                                    new android.view.animation.OvershootInterpolator(2.1f), () -> {
                                        roamingBotView.reactToTap();
                                        mainHandler.postDelayed(this::returnBotToIsland, 1700L);
                                    });
                        }, 650L);
                    });
                });
            });
        });
    }

    /**
     * Routine 5 ("Spin-Dash / Zoomies"): CuteBot spins rapidly while zipping around the
     * screen edges in a wide loop, lands dizzy, then hops back to the Dynamic Island.
     */
    private void runSpinZoomiesRoutine() {
        if (!ensureRoamingOverlayAdded()) return;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        float d = dm.density;
        int botPx = roamBotBoxPx();
        int topSafe = getStatusBarHeightPx() + Math.round(14 * d);
        int bottomSafe = getBottomSafeMarginPx();
        int topY = com.scrollbuddy.app.utils.MindfulLogic.clampRoamingY(
                Math.round(dm.heightPixels * 0.22f), botPx, dm.heightPixels, topSafe, bottomSafe);
        int lowY = com.scrollbuddy.app.utils.MindfulLogic.clampRoamingY(
                Math.round(dm.heightPixels * 0.62f), botPx, dm.heightPixels, topSafe, bottomSafe);
        int leftX = Math.round(18 * d);
        int rightX = Math.max(leftX + 40, dm.widthPixels - Math.round(160 * d));
        int centerX = Math.max(16, (dm.widthPixels - Math.round(160 * d)) / 2);

        popOutOfIsland("Zoomies!! Catch me 🌀");
        roamingBotView.setZoomiesSpin(true);
        com.scrollbuddy.app.utils.HapticHelper.vibrateZoomiesZip(this, prefsHelper);

        animateRoamingPath(roamingParams.x, roamingParams.y, rightX, topY, 20 * d, 520L, () -> {
            animateRoamingPath(rightX, topY, rightX, lowY, 16 * d, 520L, () -> {
                com.scrollbuddy.app.utils.HapticHelper.vibrateHopBounce(this, prefsHelper);
                animateRoamingPath(rightX, lowY, leftX, lowY, 28 * d, 620L, () -> {
                    animateRoamingPath(leftX, lowY, centerX, topY + Math.round(60 * d), 34 * d, 600L, () -> {
                        roamingBotView.setZoomiesSpin(false);
                        roamingBotView.setExpression(com.scrollbuddy.app.utils.MindfulLogic.EXPR_DIZZY);
                        roamingBotView.reactToTap();
                        setRoamingBubble("Whoa, dizzy from all that scrolling! 😵‍💫");
                        mainHandler.postDelayed(this::returnBotToIsland, 1750L);
                    });
                });
            });
        });
    }

    private int roamBotBoxPx() {
        return Math.round((roamBaseSizeDp + 44) * getResources().getDisplayMetrics().density);
    }

    private boolean isDefocusNow() {
        return isOverLimitNow() || isSnoozedNow();
    }

    /** Rolls the next routine's bot size (much bigger in defocus mode). */
    private void prepareRoamSize() {
        if (!ensureRoamingOverlayAdded()) return;
        roamBaseSizeDp = com.scrollbuddy.app.utils.MindfulLogic.randomRoamBotSizeDp(
                isDefocusNow(), currentRoamEscalationTier(), roamRandom);
    }

    private boolean shouldChainOutside() {
        return !catchHold
                && prefsHelper != null
                && prefsHelper.isBotRoamingEnabled()
                && shortSession && isTargetAppActive
                && !isShieldAdded && !isShieldVisible
                && com.scrollbuddy.app.utils.MindfulLogic.shouldStayOutside(
                        isDefocusNow(), routinesSinceReturn);
    }

    private int pickRoamRoutineWithFlight() {
        // Give the new flight routine regular screen time without repeating it back to back.
        if (lastRoamRoutine != 8 && roamRandom.nextFloat() < 0.45f) return 8;
        return com.scrollbuddy.app.utils.MindfulLogic.pickRandomRoamRoutine(lastRoamRoutine, roamRandom);
    }

    private void runRoutine(int routine) {
        switch (routine) {
            case 0: runEscapeBottomWalkRoutine(); break;
            case 1: runEdgePeekRoutine(); break;
            case 2: runCenterHopRoutine(); break;
            case 3: runParachuteGlideRoutine(); break;
            case 4: runPuffAlmostBurstRoutine(); break;
            case 5: runSpinZoomiesRoutine(); break;
            case 6: runWaveSignRoutine(); break;
            case 8: runParachuteGlideRoutine(); break;
            default: runCornerSneakPeekRoutine(); break;
        }
    }

    /**
     * Routine 6 ("Wave & Sign"): CuteBot hops to upper-center with pleading/proud eyes,
     * pulses a calm heartbeat haptic, and holds up a friendly stretch/water reminder sign.
     */
    private void runWaveSignRoutine() {
        if (!ensureRoamingOverlayAdded()) return;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        float d = dm.density;
        int botPx = roamBotBoxPx();
        int topSafe = getStatusBarHeightPx() + Math.round(16 * d);
        int bottomSafe = getBottomSafeMarginPx();
        int signY = com.scrollbuddy.app.utils.MindfulLogic.clampRoamingY(
                Math.round(dm.heightPixels * 0.28f), botPx, dm.heightPixels, topSafe, bottomSafe);
        int centerX = Math.max(16, (dm.widthPixels - Math.round((roamBaseSizeDp + 64) * d)) / 2);

        String[] signs = {
                "📋 Stretch your shoulders! ✨",
                "💧 Sip some water right now!",
                "👀 Look 20ft away for 10s!",
                "🌿 Real life is waiting for you!"
        };
        popOutOfIsland(signs[roamRandom.nextInt(signs.length)]);
        roamingBotView.setExpression(com.scrollbuddy.app.utils.MindfulLogic.EXPR_PLEADING);
        roamingBotView.setWalkingMode(true, 0f);

        animateRoamingPath(roamingParams.x, roamingParams.y, centerX, signY, 34 * d, 820L, () -> {
            roamingBotView.setWalkingMode(false, 0f);
            roamingBotView.reactToTap();
            com.scrollbuddy.app.utils.HapticHelper.vibrateHeartbeat(this, prefsHelper);
            mainHandler.postDelayed(() -> {
                if (!isRoamingActive) return;
                roamingBotView.setExpression(com.scrollbuddy.app.utils.MindfulLogic.EXPR_PROUD);
                roamingBotView.reactToTap();
                mainHandler.postDelayed(this::returnBotToIsland, 1600L);
            }, 1500L);
        });
    }

    /**
     * Routine 7 ("Corner Sneak Peek"): CuteBot sneaks into a bottom corner with curious eyes,
     * peeks inward, then darts across to the opposite bottom corner!
     */
    private void runCornerSneakPeekRoutine() {
        if (!ensureRoamingOverlayAdded()) return;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        float d = dm.density;
        int botPx = roamBotBoxPx();
        int topSafe = getStatusBarHeightPx() + Math.round(14 * d);
        int bottomSafe = getBottomSafeMarginPx();
        int cornerY = com.scrollbuddy.app.utils.MindfulLogic.clampRoamingY(
                Math.round(dm.heightPixels * 0.72f), botPx, dm.heightPixels, topSafe, bottomSafe);
        int leftX = Math.round(8 * d);
        int rightX = Math.max(leftX + 40, dm.widthPixels - Math.round((roamBaseSizeDp + 24) * d));

        popOutOfIsland("Psst... I see you scrolling 👀");
        roamingBotView.setExpression(com.scrollbuddy.app.utils.MindfulLogic.EXPR_CURIOUS);
        roamingBotView.setWalkingMode(true, -1f);

        animateRoamingPath(roamingParams.x, roamingParams.y, leftX, cornerY, 22 * d, 820L, () -> {
            roamingBotView.setPeekMode(true, true);
            com.scrollbuddy.app.utils.HapticHelper.vibrateEdgeKnock(this, prefsHelper);
            mainHandler.postDelayed(() -> {
                if (!isRoamingActive) return;
                setRoamingBubble("Over here too! Take a breather? ✨");
                roamingBotView.setExpression(com.scrollbuddy.app.utils.MindfulLogic.EXPR_SMUG);
                roamingBotView.setWalkingMode(true, 1f);
                animateRoamingPath(leftX, cornerY, rightX, cornerY, 40 * d, 1150L, () -> {
                    roamingBotView.setPeekMode(true, false);
                    roamingBotView.setExpression(com.scrollbuddy.app.utils.MindfulLogic.EXPR_PLEADING);
                    com.scrollbuddy.app.utils.HapticHelper.vibrateEdgeKnock(this, prefsHelper);
                    mainHandler.postDelayed(this::returnBotToIsland, 1650L);
                });
            }, 1350L);
        });
    }

    private void chainNextRoutineWhileOutside() {
        if (roamingBotView != null) {
            roamingBotView.setWalkingMode(false, 0f);
            roamingBotView.setPuffTension(0f);
            roamingBotView.setZoomiesSpin(false);
            roamingBotView.setPeekMode(false, true);
        }
        String[] idle = {"Still here 👀", "Look at me, not the reel!", "Psst... over here", "One more trick!"};
        setRoamingBubble(idle[roamRandom.nextInt(idle.length)]);
        mainHandler.removeCallbacks(chainRunnable);
        mainHandler.postDelayed(chainRunnable,
                com.scrollbuddy.app.utils.MindfulLogic.randomOutsideGapMs(roamRandom));
    }

    private void runChainedRoutine() {
        if (!isRoamingActive || !isRoamingAdded || roamingView == null) return;
        if (catchHold) return;
        if (!isDefocusNow() || !shortSession || !isTargetAppActive || isShieldAdded || isShieldVisible) {
            forceReturnBotToIsland();
            return;
        }
        int next = pickRoamRoutineWithFlight();
        if (next == 3) {
            next = com.scrollbuddy.app.utils.MindfulLogic.pickRandomRoamRoutine(3, roamRandom);
        }
        lastRoamRoutine = next;
        prepareRoamSize();
        runRoutine(next);
    }

    /**
     * Called when a routine ends. In defocus mode CuteBot stays outside and chains the next
     * routine after a short gap; it only rests in the island after a few routines.
     */
    private void returnBotToIsland() {
        if (isRoamingActive && isRoamingAdded && roamingView != null && shouldChainOutside()) {
            routinesSinceReturn++;
            chainNextRoutineWhileOutside();
            return;
        }
        forceReturnBotToIsland();
    }

    private void forceReturnBotToIsland() {
        mainHandler.removeCallbacks(chainRunnable);
        mainHandler.removeCallbacks(roamCatchTimeoutRunnable);
        catchHold = false;
        if (!isRoamingActive || !isRoamingAdded || roamingView == null || roamingParams == null) {
            cancelRoamingImmediately();
            return;
        }
        if (roamingActionsView != null) roamingActionsView.setVisibility(View.GONE);
        setRoamingBubble("Back to the island!");
        if (roamingBotView != null) {
            roamingBotView.setPeekMode(false, true);
            roamingBotView.setPuffTension(0f);
            roamingBotView.setZoomiesSpin(false);
            roamingBotView.setWalkingMode(true, 0f);
        }
        int targetX = layoutParams != null ? layoutParams.x : 0;
        int targetY = layoutParams != null ? layoutParams.y : getStatusBarHeightPx() + 20;
        float arc = 28 * getResources().getDisplayMetrics().density;

        animateRoamingPath(roamingParams.x, roamingParams.y, targetX, targetY, arc, 780L, () -> {
            if (roamingBotView != null) {
                roamingBotView.setWalkingMode(false, 0f);
                roamingBotView.pauseAnimations();
            }
            foldParachuteImmediately();
            if (roamingView != null) {
                roamingView.setVisibility(View.GONE);
            }
            setIslandBotEscaped(false);
            if (cuteBotView != null) cuteBotView.reactToTap();
            isRoamingActive = false;
            isBotOutside = false;
            routinesSinceReturn = 0;
            long nextCheck = isDefocusNow()
                    ? 2_500L + roamRandom.nextInt(2_001)
                    : currentRoamIntervalMs();
            scheduleNextRoamCheck(nextCheck);
        });
    }

    private void cancelRoamingImmediately() {
        foldParachuteImmediately();
        mainHandler.removeCallbacks(roamScheduler);
        mainHandler.removeCallbacks(chainRunnable);
        mainHandler.removeCallbacks(roamCatchTimeoutRunnable);
        isBotOutside = false;
        catchHold = false;
        routinesSinceReturn = 0;
        isRoamingActive = false;
        if (roamMoveAnimator != null) {
            roamMoveAnimator.cancel();
            roamMoveAnimator = null;
        }
        if (roamPuffAnimator != null) {
            roamPuffAnimator.cancel();
            roamPuffAnimator = null;
        }
        if (roamingBotView != null) {
            roamingBotView.setWalkingMode(false, 0f);
            roamingBotView.setPeekMode(false, true);
            roamingBotView.setPuffTension(0f);
            roamingBotView.setZoomiesSpin(false);
            roamingBotView.setExpression(com.scrollbuddy.app.utils.MindfulLogic.EXPR_NEUTRAL);
            roamingBotView.pauseAnimations();
        }
        if (roamingActionsView != null) {
            roamingActionsView.setVisibility(View.GONE);
        }
        if (roamingBubbleText != null) {
            roamingBubbleText.setVisibility(View.GONE);
        }
        if (roamingView != null) {
            roamingView.animate().cancel();
            roamingView.setVisibility(View.GONE);
        }
        if (cuteBotView != null) {
            cuteBotView.setWalkingMode(false, 0f);
            setIslandBotEscaped(false);
        }
    }

    private void presentLimitShield(int totalCount, int dailyLimit, boolean isFocusMode) {
        if (windowManager == null || !PermissionHelper.canDrawOverlays(this) || isShieldAdded) {
            return;
        }

        shieldView = appearanceInflater().inflate(R.layout.layout_limit_shield, null);
        View card = shieldView.findViewById(R.id.shield_card);
        shieldBotView = shieldView.findViewById(R.id.cute_bot_shield);
        shieldRing = shieldView.findViewById(R.id.shield_breath_ring);
        sighProgressRing = shieldView.findViewById(R.id.sigh_progress_ring);
        sighTimerLabel = shieldView.findViewById(R.id.tv_sigh_timer_label);
        exitAfterHoldBtn = shieldView.findViewById(R.id.btn_challenge_exit_after_hold);
        TextView explainBanner = shieldView.findViewById(R.id.tv_shield_explain_banner);
        TextView countChip = shieldView.findViewById(R.id.tv_shield_count_chip);
        TextView energyChip = shieldView.findViewById(R.id.tv_shield_energy_chip);
        TextView titleView = shieldView.findViewById(R.id.tv_shield_title);
        TextView messageView = shieldView.findViewById(R.id.tv_shield_message);
        TextView alternativeView = shieldView.findViewById(R.id.tv_shield_alternative);
        View takeBreakBtn = shieldView.findViewById(R.id.btn_shield_take_break);
        TextView breatheBtn = shieldView.findViewById(R.id.btn_shield_breathe);
        TextView snoozeBtn = shieldView.findViewById(R.id.btn_shield_snooze);
        View challengeBox = shieldView.findViewById(R.id.shield_snooze_challenge_box);
        TextView challengePrompt = shieldView.findViewById(R.id.tv_challenge_prompt);
        TextView holdUnlockBtn = shieldView.findViewById(R.id.btn_shield_hold_unlock);
        View typingContainer = shieldView.findViewById(R.id.challenge_typing_container);
        TextView typingTarget = shieldView.findViewById(R.id.tv_typing_target_phrase);
        android.widget.EditText typingInput = shieldView.findViewById(R.id.et_challenge_affirmation);
        View swipeContainer = shieldView.findViewById(R.id.challenge_swipe_container);
        TextView swipeLabel = shieldView.findViewById(R.id.tv_swipe_commitment);
        android.widget.SeekBar swipeSeek = shieldView.findViewById(R.id.seek_challenge_swipe);
        View escapeValvesBox = shieldView.findViewById(R.id.shield_escape_valves_box);
        TextView specificPassBtn = shieldView.findViewById(R.id.btn_specific_reel_pass);
        TextView emergencyHoldBtn = shieldView.findViewById(R.id.btn_emergency_hold_30s);
        TextView[] challengeOpts = new TextView[]{
                shieldView.findViewById(R.id.btn_challenge_opt_1),
                shieldView.findViewById(R.id.btn_challenge_opt_2),
                shieldView.findViewById(R.id.btn_challenge_opt_3),
                shieldView.findViewById(R.id.btn_challenge_opt_4)
        };

        // 5:00 AM logical day key stops midnight reset gaming; nightWindowKey spans midnight-to-wake
        String logicalDay = prefsHelper.getLogicalDayKey();
        String today = AppDatabase.getTodayDateString();
        int botEnergy = prefsHelper.getBotEnergy(today);
        int snoozesUsed = prefsHelper.getSnoozesUsedToday(logicalDay);
        int hourNow = java.time.LocalTime.now().getHour();
        boolean lateNight = prefsHelper.isInNightWindowNow();
        String nightKey = prefsHelper.getCurrentNightWindowKey();
        prefsHelper.recordInterventionShown();
        if (explainBanner != null) {
            if (lateNight) {
                explainBanner.setText(String.format(Locale.getDefault(),
                        "%02d:%02d · Wind-Down Mode active", hourNow, java.time.LocalTime.now().getMinute()));
                explainBanner.setVisibility(View.VISIBLE);
            } else if (snoozesUsed > 0) {
                explainBanner.setText(String.format(Locale.getDefault(),
                        "Snooze %d of %d used · %d visits today",
                        snoozesUsed, com.scrollbuddy.app.utils.MindfulLogic.MAX_DAILY_SNOOZES,
                        Math.max(1, prefsHelper.getShortVisitsToday(logicalDay))));
                explainBanner.setVisibility(View.VISIBLE);
            }
        }
        if (energyChip != null) {
            energyChip.setText(String.format(Locale.getDefault(),
                    "⚡ %d%% · %d/%d unlocks",
                    botEnergy, snoozesUsed, com.scrollbuddy.app.utils.MindfulLogic.MAX_DAILY_SNOOZES));
            energyChip.setTextColor(botEnergy <= 40 ? appearanceColor(R.color.panel_danger) : botEnergy <= 70 ? appearanceColor(R.color.panel_warning) : appearanceColor(R.color.panel_success));
        }

        int safeLimit = Math.max(1, dailyLimit);
        int idx = prefsHelper.nextShieldMessageIndex(SHIELD_PROMPTS.length);
        String[] prompt = SHIELD_PROMPTS[idx];

        boolean breakActive = prefsHelper.isMindfulBreakActive(System.currentTimeMillis());
        if (breakActive) {
            int remSec = com.scrollbuddy.app.utils.MindfulLogic.secondsRemaining(
                    prefsHelper.getMindfulBreakEnd(), System.currentTimeMillis());
            countChip.setText(String.format(Locale.getDefault(),
                    "⏳ Break lock · %d:%02d left", remSec / 60, remSec % 60));
            countChip.setTextColor(appearanceColor(R.color.panel_success));
            titleView.setText("Real-world break in progress 🌿");
            messageView.setText("Instagram & YouTube are locked until your break finishes. Enjoy the moment — CuteBot recharges +20% ⚡ when done!");
            ((TextView) takeBreakBtn).setText("Return Home & Finish Break ✨");
            takeBreakBtn.setBackgroundResource(R.drawable.bg_shield_primary_btn);
            ((TextView) takeBreakBtn).setTextColor(0xFFFFFFFF);
            shieldView.findViewById(R.id.btn_shield_timed_break).setVisibility(View.GONE);
            shieldView.findViewById(R.id.btn_shield_short_break).setVisibility(View.GONE);
            snoozeBtn.setVisibility(View.GONE);
            challengeBox.setVisibility(View.GONE);
            breatheBtn.setVisibility(View.GONE);
            shieldBreakTicker = new Runnable() {
                @Override public void run() {
                    if (!isShieldAdded || shieldView == null) return;
                    long now = System.currentTimeMillis();
                    int left = com.scrollbuddy.app.utils.MindfulLogic.secondsRemaining(
                            prefsHelper.getMindfulBreakEnd(), now);
                    if (left > 0) {
                        countChip.setText(String.format(Locale.getDefault(),
                                "⏳ Break lock · %d:%02d left", left / 60, left % 60));
                        mainHandler.postDelayed(this, 1000L);
                    } else {
                        prefsHelper.settleMindfulBreak(now);
                        dismissLimitShield();
                    }
                }
            };
            mainHandler.postDelayed(shieldBreakTicker, 1000L);
        } else if (isFocusMode) {
            countChip.setText("Focus / Bedtime Shield Active");
            titleView.setText("Focus time — Reels & Shorts are resting");
            messageView.setText("Your Focus or Bedtime schedule is active right now. Switch tabs to use other parts of the app, or take a mindful break.");
        } else {
            countChip.setText(String.format(Locale.getDefault(), "%d / %d today", totalCount, safeLimit));
            titleView.setText(prompt[0]);
            String myWhy = prefsHelper.getMyWhy();
            if (!myWhy.isEmpty()) {
                messageView.setText("Quick breath for " + myWhy + ". Want a 2-minute reset instead?");
            } else {
                messageView.setText(formatShieldMessage(idx, prompt[1], totalCount, safeLimit));
            }
        }

        String customAlt = prefsHelper.getCustomAlternative();
        View altBox = shieldView.findViewById(R.id.shield_alternative_box);
        TextView openReplacementBtn = shieldView.findViewById(R.id.btn_shield_open_replacement);
        TextView openReplacementBtn2 = shieldView.findViewById(R.id.btn_shield_open_replacement_2);
        if (!customAlt.isEmpty()) {
            alternativeView.setText(customAlt);
            if (openReplacementBtn != null) openReplacementBtn.setVisibility(View.GONE);
            if (openReplacementBtn2 != null) openReplacementBtn2.setVisibility(View.GONE);
            if (altBox != null) altBox.setOnTouchListener(null);
        } else {
            final com.scrollbuddy.app.utils.ReplacementBandit bandit =
                    new com.scrollbuddy.app.utils.ReplacementBandit(this);
            final String triggerCat = com.scrollbuddy.app.utils.ReplacementCatalog.inferTriggerCategory(
                    hourNow, prefsHelper.getLastSnoozeReason());
            final boolean onlineNow = com.scrollbuddy.app.utils.ReplacementCatalog.isOnline(this);
            final java.util.List<com.scrollbuddy.app.utils.ReplacementCatalog.Item> eligible =
                    com.scrollbuddy.app.utils.ReplacementCatalog.getEligiblePool(triggerCat, lateNight, onlineNow);
            final java.util.List<com.scrollbuddy.app.utils.ReplacementCatalog.Item> picked =
                    bandit.pickTopTwo(triggerCat, eligible, true);
            prefsHelper.recordReplacementImpression();
            if (!picked.isEmpty()) {
                final com.scrollbuddy.app.utils.ReplacementCatalog.Item primary = picked.get(0);
                alternativeView.setText(primary.emoji + " " + primary.title + "\n" + primary.subtitle);
                if (openReplacementBtn != null) {
                    openReplacementBtn.setText(primary.actionLabel);
                    openReplacementBtn.setVisibility(View.VISIBLE);
                    openReplacementBtn.setOnClickListener(v -> {
                        prefsHelper.recordReplacementTap(triggerCat, primary.id);
                        if (!breakActive) {
                            prefsHelper.recordImmediateExit();
                            rewardMindfulExit(today);
                        }
                        dismissLimitShield();
                        com.scrollbuddy.app.utils.ReplacementCatalog.launch(this, primary);
                    });
                }
                if (openReplacementBtn2 != null) {
                    if (picked.size() > 1) {
                        final com.scrollbuddy.app.utils.ReplacementCatalog.Item secondary = picked.get(1);
                        openReplacementBtn2.setText(secondary.emoji + " " + secondary.actionLabel.replace(" →", ""));
                        openReplacementBtn2.setVisibility(View.VISIBLE);
                        openReplacementBtn2.setOnClickListener(v -> {
                            prefsHelper.recordReplacementTap(triggerCat, secondary.id);
                            if (!breakActive) {
                                prefsHelper.recordImmediateExit();
                                rewardMindfulExit(today);
                            }
                            dismissLimitShield();
                            com.scrollbuddy.app.utils.ReplacementCatalog.launch(this, secondary);
                        });
                    } else {
                        openReplacementBtn2.setVisibility(View.GONE);
                    }
                }
                if (altBox != null) {
                    final int touchSlop = android.view.ViewConfiguration.get(this).getScaledTouchSlop();
                    final float minSwipePx = 90f * getResources().getDisplayMetrics().density;
                    altBox.setTranslationX(0f);
                    altBox.setAlpha(1f);
                    altBox.setOnTouchListener(new View.OnTouchListener() {
                        private float downX, downY;
                        private boolean swiping;
                        private boolean hidden;

                        @Override
                        public boolean onTouch(View v, MotionEvent ev) {
                            if (hidden) return false;
                            switch (ev.getActionMasked()) {
                                case MotionEvent.ACTION_DOWN:
                                    downX = ev.getRawX();
                                    downY = ev.getRawY();
                                    swiping = false;
                                    v.animate().cancel();
                                    return true;
                                case MotionEvent.ACTION_MOVE: {
                                    float dx = ev.getRawX() - downX;
                                    float dy = ev.getRawY() - downY;
                                    if (!swiping && dx > touchSlop && dx > Math.abs(dy) * 1.2f) {
                                        swiping = true;
                                        if (v.getParent() != null) {
                                            v.getParent().requestDisallowInterceptTouchEvent(true);
                                        }
                                    }
                                    if (swiping) {
                                        float clampedDx = Math.max(0f, dx);
                                        float w = Math.max(1f, v.getWidth());
                                        v.setTranslationX(clampedDx);
                                        v.setAlpha(Math.max(0.25f, 1f - (clampedDx / (w * 0.75f))));
                                        return true;
                                    }
                                    return false;
                                }
                                case MotionEvent.ACTION_UP: {
                                    float dx = ev.getRawX() - downX;
                                    if (swiping) {
                                        float threshold = Math.max(minSwipePx, v.getWidth() * 0.35f);
                                        if (dx >= threshold) {
                                            hidden = true;
                                            bandit.optOut(primary.id);
                                            v.animate()
                                                    .translationX(v.getWidth())
                                                    .alpha(0f)
                                                    .setDuration(180L)
                                                    .withEndAction(() -> {
                                                        if (openReplacementBtn != null) openReplacementBtn.setVisibility(View.GONE);
                                                        alternativeView.setText("Hidden — fresh idea next time ✨");
                                                        v.setTranslationX(0f);
                                                        v.animate().alpha(1f).setDuration(180L).start();
                                                    })
                                                    .start();
                                        } else {
                                            v.animate().translationX(0f).alpha(1f).setDuration(160L).start();
                                        }
                                        swiping = false;
                                        return true;
                                    }
                                    return false;
                                }
                                case MotionEvent.ACTION_CANCEL:
                                    swiping = false;
                                    v.animate().translationX(0f).alpha(1f).setDuration(160L).start();
                                    return false;
                                default:
                                    return false;
                            }
                        }
                    });
                }
            } else {
                alternativeView.setText(prompt[2]);
            }
        }

        shieldBotView.setBotStyle(prefsHelper.getBotStyle());
        shieldBotView.setAccessory(prefsHelper.getBotAccessory());
        shieldBotView.setNightCapAuto(lateNight);
        shieldBotView.setChargingDockMode(false);
        shieldBotView.setLimitProgress(1.0f);
        shieldBotView.setExpression(botEnergy <= 40
                ? com.scrollbuddy.app.utils.MindfulLogic.EXPR_SLEEPY
                : com.scrollbuddy.app.utils.MindfulLogic.EXPR_PLEADING);
        shieldBotView.setOnClickListener(v -> shieldBotView.reactToTap());

        boolean strictMode = prefsHelper.isStrictModeEnabled();
        strictBreathCompleted = false;

        breatheBtn.setOnClickListener(v -> startGuidedBreathing(breatheBtn, snoozeBtn));
        shieldView.findViewById(R.id.btn_shield_timed_break).setOnClickListener(v -> startTimedBreak(SNOOZE_DURATION_MS));
        shieldView.findViewById(R.id.btn_shield_short_break).setOnClickListener(v -> startTimedBreak(60_000L));

        takeBreakBtn.setOnClickListener(v -> {
            if (!breakActive) {
                prefsHelper.recordImmediateExit();
                rewardMindfulExit(today);
            }
            dismissLimitShield();
            ScrollCounterAccessibilityService.requestSafeBackExit(this);
        });

        // Escalating Friction Ladder (only when not in a hard real-world Break Lock)
        if (!breakActive) {
            configureEscalatingSnoozeUi(
                    today, logicalDay, nightKey, snoozesUsed, lateNight, strictMode, snoozeBtn, breatheBtn,
                    challengeBox, challengePrompt, holdUnlockBtn, challengeOpts,
                    typingContainer, typingTarget, typingInput,
                    swipeContainer, swipeLabel, swipeSeek,
                    escapeValvesBox, specificPassBtn, emergencyHoldBtn);
            View cancelChallenge = shieldView.findViewById(R.id.btn_challenge_cancel);
            if (cancelChallenge != null) {
                cancelChallenge.setOnClickListener(v -> setChallengeMode(false));
            }
            snoozeBtn.setVisibility(View.VISIBLE);
            snoozeBtn.setAlpha(1f);
        }

        int shieldHeight = breakActive
                ? WindowManager.LayoutParams.MATCH_PARENT
                : computeShieldHeightPx();

        shieldParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                shieldHeight,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
        );
        shieldParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        shieldParams.y = 0;

        try {
            hideSensoryVeil();
            dismissPreEntryOverlay();
            windowManager.addView(shieldView, shieldParams);
            isShieldAdded = true;
            isShieldVisible = true;
            if (shieldInCooldownWall) {
                startShieldCooldownTicker(snoozeBtn, totalCount, dailyLimit, isFocusMode);
            }
            cancelRoamingImmediately();
            shieldBotView.resumeAnimations();

            shieldView.setAlpha(0f);
            card.setScaleX(0.92f);
            card.setScaleY(0.92f);
            shieldView.animate().alpha(1f).setDuration(220L).start();
            card.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(260L)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        } catch (Exception ignored) {
            isShieldAdded = false;
            isShieldVisible = false;
            shieldView = null;
        }
    }

    /**
     * Focused challenge mode: while a friction task is running, hide the break buttons and info
     * so exactly ONE task is on screen (no competing taps). Cancel restores everything.
     */
    private void setChallengeMode(boolean on) {
        if (shieldView == null) return;
        if (on) {
            if (breathingAnimator != null && breathingAnimator.isRunning()) {
                breathingAnimator.cancel();
            }
        }
        View actions = shieldView.findViewById(R.id.shield_actions_group);
        View info = shieldView.findViewById(R.id.shield_info_group);
        View box = shieldView.findViewById(R.id.shield_snooze_challenge_box);
        View snooze = shieldView.findViewById(R.id.btn_shield_snooze);
        if (actions != null) actions.setVisibility(on ? View.GONE : View.VISIBLE);
        if (info != null) info.setVisibility(on ? View.GONE : View.VISIBLE);
        if (box != null) box.setVisibility(on ? View.VISIBLE : View.GONE);
        android.widget.ScrollView shieldScroll = shieldView.findViewById(R.id.shield_scroll);
        if (shieldScroll != null) {
            shieldScroll.post(() -> shieldScroll.smoothScrollTo(0, on && box != null ? box.getTop() : 0));
        }
        if (snooze != null) {
            snooze.setVisibility(on ? View.GONE : View.VISIBLE);
            if (!on) snooze.setAlpha(1f);
        }
        if (!on) {
            if (holdUnlockAnimator != null) holdUnlockAnimator.cancel();
            if (shieldRing != null) {
                shieldRing.setScaleX(1f);
                shieldRing.setScaleY(1f);
            }
            if (sighProgressRing != null) {
                sighProgressRing.reset();
                sighProgressRing.setVisibility(View.GONE);
            }
            if (sighTimerLabel != null) sighTimerLabel.setVisibility(View.GONE);
            if (exitAfterHoldBtn != null) exitAfterHoldBtn.setVisibility(View.GONE);
            setShieldFocusableForTyping(false);
            int[] hide = {R.id.btn_shield_hold_unlock, R.id.challenge_typing_container,
                    R.id.challenge_swipe_container, R.id.btn_challenge_accessible_hold};
            for (int id : hide) {
                View v = shieldView.findViewById(id);
                if (v != null) v.setVisibility(View.GONE);
            }
        }
    }

    private void setShieldFocusableForTyping(boolean focusable) {
        if (!isShieldAdded || shieldView == null || shieldParams == null || windowManager == null) return;
        if (focusable) {
            shieldParams.flags &= ~WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
            shieldParams.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN;
        } else {
            shieldParams.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        }
        try {
            windowManager.updateViewLayout(shieldView, shieldParams);
        } catch (IllegalArgumentException ignored) {
        }
    }

    private void rewardMindfulExit(String today) {
        // Honest metrics: Spark is only paid after >= 3 minutes away (no 5-second bounce padding)
        prefsHelper.markPendingExit(System.currentTimeMillis());
        prefsHelper.setLastShortExitMs(System.currentTimeMillis());
        com.scrollbuddy.app.utils.HapticHelper.vibrateSparkExitChime(this, prefsHelper);
        android.widget.Toast.makeText(this,
                "Nice choice! +" + com.scrollbuddy.app.utils.MindfulLogic.SPARK_EXIT_REWARD
                        + " Spark arrives after 3 min away ✨",
                android.widget.Toast.LENGTH_SHORT).show();
    }

    private void startShieldCooldownTicker(TextView button, int total, int limit, boolean focusMode) {
        if (shieldCooldownTicker != null) mainHandler.removeCallbacks(shieldCooldownTicker);
        shieldCooldownTicker = new Runnable() {
            @Override public void run() {
                if (!isShieldAdded || shieldView == null || !shieldInCooldownWall) return;
                long now = System.currentTimeMillis();
                long until = prefsHelper.getSnoozeCooldownWallUntil();
                boolean nightLocked = prefsHelper.isInNightWindowNow()
                        && prefsHelper.isNightSnoozeUsed(prefsHelper.getCurrentNightWindowKey());
                boolean wallLocked = com.scrollbuddy.app.utils.MindfulLogic.snoozeFrictionStage(
                        prefsHelper.getSnoozesUsedToday(prefsHelper.getLogicalDayKey())) >= 3 && until > now;
                if (!nightLocked && !wallLocked) {
                    dismissLimitShield();
                    presentLimitShield(total, limit, focusMode);
                    return;
                }
                button.setText(cooldownButtonLabel(until, now, nightLocked));
                mainHandler.postDelayed(this, 1000L);
            }
        };
        shieldCooldownTicker.run();
    }

    private String cooldownButtonLabel(long until, long now, boolean nightLocked) {
        if (until <= now) return "Night snooze used · View unlock options";
        long seconds = Math.max(1L, (until - now + 999L) / 1000L);
        return String.format(Locale.getDefault(), "Cooldown %d:%02d · View options", seconds / 60, seconds % 60);
    }

    @SuppressLint("ClickableViewAccessibility")
    private void configureEscalatingSnoozeUi(
            String today,
            String logicalDay,
            String nightKey,
            int snoozesUsed,
            boolean lateNight,
            boolean strictMode,
            TextView snoozeBtn,
            TextView breatheBtn,
            View challengeBox,
            TextView challengePrompt,
            TextView holdUnlockBtn,
            TextView[] challengeOpts,
            View typingContainer,
            TextView typingTarget,
            android.widget.EditText typingInput,
            View swipeContainer,
            TextView swipeLabel,
            android.widget.SeekBar swipeSeek,
            View escapeValvesBox,
            TextView specificPassBtn,
            TextView emergencyHoldBtn
    ) {
        long nowMs = System.currentTimeMillis();
        long wallUntil = prefsHelper.getSnoozeCooldownWallUntil();
        int stage = com.scrollbuddy.app.utils.MindfulLogic.snoozeFrictionStage(snoozesUsed);
        boolean nightExtensionExhausted = lateNight && prefsHelper.isNightSnoozeUsed(nightKey);

        if ((stage >= 3 && wallUntil > nowMs) || nightExtensionExhausted) {
            shieldInCooldownWall = true;
            if (shieldBotView != null) {
                shieldBotView.setChargingDockMode(true);
                shieldBotView.setExpression(com.scrollbuddy.app.utils.MindfulLogic.EXPR_SLEEPY);
            }
            snoozeBtn.setText(cooldownButtonLabel(wallUntil, nowMs, nightExtensionExhausted));
            snoozeBtn.setEnabled(true);
            snoozeBtn.setOnClickListener(v -> {
                if (escapeValvesBox != null) {
                    escapeValvesBox.post(() -> {
                        if (escapeValvesBox != null) escapeValvesBox.requestRectangleOnScreen(
                                new android.graphics.Rect(0, 0, escapeValvesBox.getWidth(), escapeValvesBox.getHeight()), true);
                    });
                }
            });
            com.scrollbuddy.app.utils.HapticHelper.vibrateSoftThud(this, prefsHelper);

            // Stage 5 Anti-Uninstall Escape Valves (Specific-Reel Pass 2x/wk + 30s Hold Override + explicit confirm)
            if (escapeValvesBox != null) {
                escapeValvesBox.setVisibility(View.VISIBLE);
                int passesUsed = prefsHelper.getSpecificReelPassesUsedThisWeek();
                int passesLeft = Math.max(0, com.scrollbuddy.app.utils.MindfulLogic.MAX_WEEKLY_SPECIFIC_REEL_PASSES - passesUsed);
                if (specificPassBtn != null) {
                    if (passesLeft > 0) {
                        specificPassBtn.setVisibility(View.VISIBLE);
                        specificPassBtn.setText("Friend sent 1 specific Reel (" + passesLeft + " left this week)");
                        specificPassBtn.setOnClickListener(v -> {
                            prefsHelper.incrementSpecificReelPassesUsedThisWeek();
                            grantMicroSnooze(today, logicalDay, nightKey, 1, 2, false, false, true, lateNight ? 3 : 1);
                        });
                    } else {
                        specificPassBtn.setVisibility(View.GONE);
                    }
                }
                if (emergencyHoldBtn != null) {
                    {
                        emergencyHoldBtn.setVisibility(View.VISIBLE);
                        final boolean[] overrideReady = {false};
                        emergencyHoldBtn.setOnTouchListener((v, ev) -> {
                            if (overrideReady[0]) {
                                if (ev.getActionMasked() == MotionEvent.ACTION_UP) {
                                    // Bounded 3-clip / 3-min override; preserves unexpired cooldown wall & snooze count!
                                    grantMicroSnooze(today, logicalDay, nightKey, 3, 1, false, false, true, lateNight ? 3 : 2);
                                }
                                return true;
                            }
                            switch (ev.getActionMasked()) {
                                case MotionEvent.ACTION_DOWN:
                                    if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(true);
                                    if (emergencyHoldAnimator != null) emergencyHoldAnimator.cancel();
                                    emergencyHoldAnimator = ValueAnimator.ofFloat(0f, 30f);
                                    emergencyHoldAnimator.setDuration(30_000L);
                                    emergencyHoldAnimator.setInterpolator(new android.view.animation.LinearInterpolator());
                                    emergencyHoldAnimator.addUpdateListener(a -> {
                                        float sec = (float) a.getAnimatedValue();
                                        int rem = Math.max(1, 30 - (int) sec);
                                        emergencyHoldBtn.setText("Holding override... " + rem + "s");
                                        if (sec >= 30f) {
                                            a.cancel();
                                            overrideReady[0] = true;
                                            com.scrollbuddy.app.utils.HapticHelper.vibrateSoftThud(this, prefsHelper);
                                            emergencyHoldBtn.setText("Release to unlock 3 clips");
                                            emergencyHoldBtn.setTextColor(appearanceColor(R.color.panel_success));
                                            emergencyHoldBtn.setAlpha(1f);
                                        }
                                    });
                                    emergencyHoldAnimator.start();
                                    return true;
                                case MotionEvent.ACTION_UP:
                                case MotionEvent.ACTION_CANCEL:
                                    if (emergencyHoldAnimator != null && emergencyHoldAnimator.isRunning()) {
                                        emergencyHoldAnimator.cancel();
                                        emergencyHoldBtn.setText("Override · Hold 30s for 3 clips");
                                    }
                                    return true;
                                default:
                                    return false;
                            }
                        });
                    }
                }
            }
            return;
        }

        // Spec §5 Stage 5: After a daytime cooldown expires, grant a fresh Snooze 1 -> Snooze 2 cycle
        // while keeping cooldown_breaches so the next cooldown escalates 15m -> 30m -> 60m.
        if (!lateNight && stage >= 3 && wallUntil <= nowMs) {
            prefsHelper.resetSnoozeCycleAfterCooldown(logicalDay);
            stage = 1;
        }

        // Late-Night JITAI skips stimulating cognitive typing -> straight to calming 10s Sigh (configurable reels)
        shieldInCooldownWall = false;
        final int effectiveStage = lateNight ? 1 : (stage >= 3 ? 2 : stage);
        final int grantReels = lateNight
                ? prefsHelper.getNightSnoozeReels()
                : (effectiveStage == 1
                        ? prefsHelper.getSnooze1Reels()
                        : prefsHelper.getSnooze2Reels());
        final long holdDurationMs = com.scrollbuddy.app.utils.MindfulLogic.firstSnoozeHoldDurationMs(
                !lateNight && prefsHelper.isDaytimeBurstActive(nowMs));
        final int holdSec = (int) (holdDurationMs / 1000L);

        final String snoozeLabel = effectiveStage == 1
                ? "Unlock " + grantReels + " Reels / Shorts · " + holdSec + "s hold"
                : "Unlock " + grantReels + " Reels / Shorts · Check-in";
        pendingSnoozeLabel = snoozeLabel;
        snoozeBtn.setEnabled(true);
        snoozeBtn.setText(strictMode ? "Breathe 10s to unlock " + grantReels + " Reels" : snoozeLabel);

        snoozeBtn.setOnClickListener(v -> {
            if (!snoozeBtn.isEnabled()) return;
            if (strictMode && !strictBreathCompleted) {
                startGuidedBreathing(breatheBtn, snoozeBtn);
                return;
            }
            prefsHelper.recordChallengeStarted();
            setChallengeMode(true);
            if (effectiveStage == 1) {
                setupStage1HoldAndReason(today, logicalDay, nightKey, grantReels, holdDurationMs, lateNight,
                        challengePrompt, holdUnlockBtn, challengeOpts, typingContainer, swipeContainer);
            } else {
                setupStage2SemanticChallenge(today, logicalDay, nightKey, grantReels,
                        challengePrompt, holdUnlockBtn, challengeOpts,
                        typingContainer, typingTarget, typingInput,
                        swipeContainer, swipeLabel, swipeSeek);
            }
        });
    }

    @SuppressLint("ClickableViewAccessibility")
    private void setupStage1HoldAndReason(
            String today,
            String logicalDay,
            String nightKey,
            int grantReels,
            long holdDurationMs,
            boolean lateNight,
            TextView prompt,
            TextView holdBtn,
            TextView[] opts,
            View typingContainer,
            View swipeContainer
    ) {
        if (typingContainer != null) typingContainer.setVisibility(View.GONE);
        if (swipeContainer != null) swipeContainer.setVisibility(View.GONE);
        if (exitAfterHoldBtn != null) exitAfterHoldBtn.setVisibility(View.GONE);
        View accessibleFallback = shieldView != null ? shieldView.findViewById(R.id.btn_challenge_accessible_hold) : null;
        if (accessibleFallback != null) accessibleFallback.setVisibility(View.GONE);

        final int totalSec = Math.max(10, (int) (holdDurationMs / 1000L));
        if (sighProgressRing != null) {
            sighProgressRing.reset();
            sighProgressRing.setVisibility(View.VISIBLE);
        }
        if (sighTimerLabel != null) {
            sighTimerLabel.setText(String.format(Locale.getDefault(), "0.0s / %ds", totalSec));
            sighTimerLabel.setVisibility(View.VISIBLE);
        }
        final String[] reasons = {"Bored", "Stressed", "Specific", "Habit"};
        prompt.setText("Pick your trigger, then HOLD for " + totalSec + "s"
                + (totalSec > 10 ? " (fast-swipe burst)" : ""));
        holdBtn.setVisibility(View.GONE);

        final boolean[] holdCompleted = {false};
        for (int i = 0; i < opts.length; i++) {
            final int idx = i;
            opts[i].setVisibility(View.VISIBLE);
            opts[i].setText(reasons[i]);
            opts[i].setAlpha(0.85f);
            opts[i].setOnClickListener(v -> {
                if (holdCompleted[0]) return;
                prefsHelper.recordSnoozeReason(reasons[idx]);
                for (int j = 0; j < opts.length; j++) {
                    opts[j].setAlpha(j == idx ? 1.0f : 0.45f);
                }
                holdBtn.setVisibility(View.VISIBLE);
                holdBtn.setText("PRESS & HOLD " + totalSec + "s (Inhale → Top-off → Exhale)");
            });
        }

        holdBtn.setOnTouchListener((v, event) -> {
            if (holdCompleted[0]) {
                if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                    prefsHelper.recordChallengeCompleted();
                    grantMicroSnooze(today, logicalDay, nightKey, grantReels, 1, lateNight, lateNight, false, lateNight ? 3 : 1);
                }
                return true;
            }
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(true);
                    if (holdUnlockAnimator != null) holdUnlockAnimator.cancel();
                    final boolean[] cuedInhale = {false};
                    final boolean[] cuedTopOff = {false};
                    holdUnlockAnimator = ValueAnimator.ofFloat(0f, (float) totalSec);
                    holdUnlockAnimator.setDuration(holdDurationMs);
                    holdUnlockAnimator.setInterpolator(new android.view.animation.LinearInterpolator());
                    holdUnlockAnimator.addUpdateListener(a -> {
                        float sec = (float) a.getAnimatedValue();
                        float frac = Math.min(1f, sec / (float) totalSec);
                        if (sighTimerLabel != null) {
                            sighTimerLabel.setText(String.format(Locale.getDefault(), "%.1fs / %ds", Math.min(sec, totalSec), totalSec));
                        }
                        if (sec < 3.0f) {
                            if (!cuedInhale[0]) {
                                cuedInhale[0] = true;
                                com.scrollbuddy.app.utils.HapticHelper.vibrateLowTick(this, prefsHelper, 0.45f);
                            }
                            if (sighProgressRing != null) sighProgressRing.setProgress(frac, 0xFF06B6D4);
                            holdBtn.setText("Inhale slowly... " + Math.max(1, 3 - (int) sec) + "s");
                            if (shieldRing != null) {
                                float s = 0.90f + 0.22f * (sec / 3.0f);
                                shieldRing.setScaleX(s);
                                shieldRing.setScaleY(s);
                            }
                        } else if (sec < 4.5f) {
                            if (!cuedTopOff[0]) {
                                cuedTopOff[0] = true;
                                com.scrollbuddy.app.utils.HapticHelper.vibrateSighTopOff(this, prefsHelper);
                            }
                            if (sighProgressRing != null) sighProgressRing.setProgress(frac, 0xFFF59E0B);
                            holdBtn.setText("Brief top-off inhale...");
                            if (shieldRing != null) {
                                shieldRing.setScaleX(1.18f);
                                shieldRing.setScaleY(1.18f);
                            }
                        } else if (sec < totalSec) {
                            int rem = Math.max(1, totalSec - (int) sec);
                            if (sighProgressRing != null) sighProgressRing.setProgress(frac, 0xFF10B981);
                            holdBtn.setText("Long calm exhale... " + rem + "s");
                            if (shieldRing != null) {
                                float p = (sec - 4.5f) / Math.max(1f, totalSec - 4.5f);
                                float s = 1.18f - 0.28f * p;
                                shieldRing.setScaleX(s);
                                shieldRing.setScaleY(s);
                            }
                        } else {
                            a.cancel();
                            holdCompleted[0] = true;
                            com.scrollbuddy.app.utils.HapticHelper.vibrateSoftThud(this, prefsHelper);
                            if (sighProgressRing != null) sighProgressRing.setProgress(1f, 0xFF10B981);
                            if (sighTimerLabel != null) sighTimerLabel.setText("Breath complete ✓");
                            if (shieldRing != null) {
                                shieldRing.setScaleX(1f);
                                shieldRing.setScaleY(1f);
                            }
                            if (exitAfterHoldBtn != null) {
                                exitAfterHoldBtn.setVisibility(View.VISIBLE);
                                exitAfterHoldBtn.setOnClickListener(ev -> {
                                    prefsHelper.recordImmediateExit();
                                    rewardMindfulExit(today);
                                    dismissLimitShield();
                                    ScrollCounterAccessibilityService.requestSafeBackExit(this);
                                });
                            }
                            holdBtn.setText("Release to unlock " + grantReels + " clips");
                        }
                    });
                    holdUnlockAnimator.start();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (holdUnlockAnimator != null && holdUnlockAnimator.isRunning()) {
                        holdUnlockAnimator.cancel();
                        if (sighProgressRing != null) sighProgressRing.reset();
                        if (sighTimerLabel != null) {
                            sighTimerLabel.setText(String.format(Locale.getDefault(), "0.0s / %ds", totalSec));
                        }
                        holdBtn.setText("Let go! Press & HOLD full " + totalSec + "s");
                        if (shieldRing != null) {
                            shieldRing.setScaleX(1f);
                            shieldRing.setScaleY(1f);
                        }
                    }
                    return true;
                default:
                    return false;
            }
        });
    }

    @SuppressLint("ClickableViewAccessibility")
    private void setupStage2SemanticChallenge(
            String today,
            String logicalDay,
            String nightKey,
            int grantReels,
            TextView prompt,
            TextView holdBtn,
            TextView[] opts,
            View typingContainer,
            TextView typingTarget,
            android.widget.EditText typingInput,
            View swipeContainer,
            TextView swipeLabel,
            android.widget.SeekBar swipeSeek
    ) {
        holdBtn.setVisibility(View.GONE);
        if (typingContainer != null) typingContainer.setVisibility(View.GONE);
        if (swipeContainer != null) swipeContainer.setVisibility(View.GONE);

        // Accessible hold-only alternative for Stage 4 (§5)
        View accessibleFallback = shieldView != null ? shieldView.findViewById(R.id.btn_challenge_accessible_hold) : null;
        if (accessibleFallback != null) {
            accessibleFallback.setVisibility(View.VISIBLE);
            accessibleFallback.setOnClickListener(v -> {
                setShieldFocusableForTyping(false);
                if (typingContainer != null) typingContainer.setVisibility(View.GONE);
                if (swipeContainer != null) swipeContainer.setVisibility(View.GONE);
                for (TextView b : opts) b.setVisibility(View.GONE);
                accessibleFallback.setVisibility(View.GONE);
                prompt.setText("Accessible mode: Hold for 12s, then tap to unlock " + grantReels + " dimmed clips");
                holdBtn.setVisibility(View.VISIBLE);
                holdBtn.setText("PRESS & HOLD 12s");
                final boolean[] done = {false};
                holdBtn.setOnTouchListener((hv, ev) -> {
                    if (done[0]) {
                        if (ev.getActionMasked() == MotionEvent.ACTION_UP) {
                            prefsHelper.recordChallengeCompleted();
                            grantMicroSnooze(today, logicalDay, nightKey, grantReels, 2, true, false, false, 2);
                        }
                        return true;
                    }
                    switch (ev.getActionMasked()) {
                        case MotionEvent.ACTION_DOWN:
                            if (hv.getParent() != null) hv.getParent().requestDisallowInterceptTouchEvent(true);
                            if (holdUnlockAnimator != null) holdUnlockAnimator.cancel();
                            holdUnlockAnimator = ValueAnimator.ofFloat(0f, 12f);
                            holdUnlockAnimator.setDuration(12_000L);
                            holdUnlockAnimator.setInterpolator(new android.view.animation.LinearInterpolator());
                            holdUnlockAnimator.addUpdateListener(a -> {
                                float sec = (float) a.getAnimatedValue();
                                if (sec < 12f) {
                                    holdBtn.setText("Holding calmly... " + Math.max(1, 12 - (int) sec) + "s");
                                } else {
                                    a.cancel();
                                    done[0] = true;
                                    com.scrollbuddy.app.utils.HapticHelper.vibrateSoftThud(this, prefsHelper);
                                    holdBtn.setText("✓ Tap to unlock " + grantReels + " dimmed clips");
                                }
                            });
                            holdUnlockAnimator.start();
                            return true;
                        case MotionEvent.ACTION_UP:
                        case MotionEvent.ACTION_CANCEL:
                            if (holdUnlockAnimator != null && holdUnlockAnimator.isRunning()) {
                                holdUnlockAnimator.cancel();
                                holdBtn.setText("Let go! Press & HOLD 12s");
                            }
                            return true;
                        default:
                            return false;
                    }
                });
            });
        }

        int mode = prefsHelper.nextSemanticMode();

        if (mode == 0 && typingContainer != null && typingTarget != null && typingInput != null) {
            // Mode A: Personal Value Affirmation Typing (TypeOut) with char progress, paste block & explicit confirm
            for (TextView b : opts) b.setVisibility(View.GONE);
            String phrase = prefsHelper.getAffirmationPhrase();
            String targetNorm = phrase.trim().toLowerCase(Locale.US);
            TextView typingProgress = shieldView != null ? shieldView.findViewById(R.id.tv_typing_progress) : null;
            TextView typingUnlockBtn = shieldView != null ? shieldView.findViewById(R.id.btn_typing_unlock_confirm) : null;
            prompt.setText("Type your reminder to unlock " + grantReels + " dimmed clips:");
            typingTarget.setText(phrase);
            typingInput.setText("");
            typingInput.setCustomSelectionActionModeCallback(new android.view.ActionMode.Callback() {
                @Override public boolean onCreateActionMode(android.view.ActionMode m, android.view.Menu menu) { return false; }
                @Override public boolean onPrepareActionMode(android.view.ActionMode m, android.view.Menu menu) { return false; }
                @Override public boolean onActionItemClicked(android.view.ActionMode m, android.view.MenuItem item) { return false; }
                @Override public void onDestroyActionMode(android.view.ActionMode m) {}
            });
            if (typingProgress != null) {
                typingProgress.setText("0 / " + targetNorm.length() + " characters matched");
                typingProgress.setTextColor(appearanceColor(R.color.panel_muted));
            }
            if (typingUnlockBtn != null) {
                typingUnlockBtn.setEnabled(false);
                typingUnlockBtn.setAlpha(0.45f);
                typingUnlockBtn.setText("Unlock " + grantReels + " dimmed clips");
                typingUnlockBtn.setOnClickListener(v -> {
                    if (!typingUnlockBtn.isEnabled()) return;
                    setShieldFocusableForTyping(false);
                    prefsHelper.recordChallengeCompleted();
                    grantMicroSnooze(today, logicalDay, nightKey, grantReels, 2, true, false, false, 2);
                });
            }
            typingContainer.setVisibility(View.VISIBLE);
            setShieldFocusableForTyping(true);
            typingInput.requestFocus();
            typingInput.postDelayed(() -> {
                android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager)
                        getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.showSoftInput(typingInput, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
                }
            }, 200L);
            Object oldWatcher = typingInput.getTag();
            if (oldWatcher instanceof android.text.TextWatcher) {
                typingInput.removeTextChangedListener((android.text.TextWatcher) oldWatcher);
            }
            android.text.TextWatcher watcher = new android.text.TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(android.text.Editable s) {
                    String typed = s != null ? s.toString().trim().toLowerCase(Locale.US) : "";
                    int matched = 0;
                    for (int i = 0; i < typed.length() && i < targetNorm.length(); i++) {
                        if (typed.charAt(i) == targetNorm.charAt(i)) matched++;
                        else break;
                    }
                    boolean exact = typed.equals(targetNorm);
                    if (typingProgress != null) {
                        typingProgress.setText(exact
                                ? "Exact match! Ready to confirm."
                                : matched + " / " + targetNorm.length() + " characters matched");
                        typingProgress.setTextColor(exact ? appearanceColor(R.color.panel_success) : appearanceColor(R.color.panel_muted));
                    }
                    if (typingUnlockBtn != null) {
                        typingUnlockBtn.setEnabled(exact);
                        typingUnlockBtn.setAlpha(exact ? 1f : 0.45f);
                        typingUnlockBtn.setBackgroundResource(exact
                                ? R.drawable.bg_shield_primary_btn
                                : R.drawable.bg_overlay_limit_chip);
                        typingUnlockBtn.setTextColor(exact ? 0xFFFFFFFF : appearanceColor(R.color.panel_text));
                    }
                }
            };
            typingInput.setTag(watcher);
            typingInput.addTextChangedListener(watcher);
        } else if (mode == 1 && swipeContainer != null && swipeLabel != null && swipeSeek != null) {
            // Mode B: Real-World Next-Action Swipe Attractor (MindPhone + Bravo-Lillo)
            final String[] actions = {"Drink water", "Back to work", "Stretch", "Walk"};
            final String[] selectedAction = {actions[0]};
            prompt.setText("What's next after " + grantReels + " clips? Pick & slide:");
            swipeContainer.setVisibility(View.VISIBLE);
            swipeSeek.setProgress(0);
            swipeLabel.setText("Slide to commit: " + grantReels + " clips, then " + selectedAction[0] + " → (0%)");
            for (int i = 0; i < opts.length; i++) {
                final int idx = i;
                opts[i].setVisibility(View.VISIBLE);
                opts[i].setText(actions[i]);
                opts[i].setAlpha(i == 0 ? 1.0f : 0.55f);
                opts[i].setOnClickListener(v -> {
                    selectedAction[0] = actions[idx];
                    for (int j = 0; j < opts.length; j++) opts[j].setAlpha(j == idx ? 1.0f : 0.55f);
                    swipeSeek.setProgress(0);
                    swipeLabel.setText("Slide to commit: " + grantReels + " clips, then " + selectedAction[0] + " → (0%)");
                });
            }
            swipeSeek.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(android.widget.SeekBar sb, int p, boolean fromUser) {
                    swipeLabel.setText("Slide to commit: " + grantReels + " clips, then " + selectedAction[0] + " → (" + p + "%)");
                    if (fromUser && p >= 92) {
                        prefsHelper.recordChallengeCompleted();
                        grantMicroSnooze(today, logicalDay, nightKey, grantReels, 2, true, false, false, 2);
                    }
                }
                @Override public void onStartTrackingTouch(android.widget.SeekBar sb) {
                    if (sb.getParent() != null) sb.getParent().requestDisallowInterceptTouchEvent(true);
                }
                @Override public void onStopTrackingTouch(android.widget.SeekBar sb) {
                    if (sb.getProgress() < 92) sb.setProgress(0);
                }
            });
        } else {
            // Mode C: Daily Attempt Mirror + 1->2->3 Path Trace
            int visits = Math.max(1, prefsHelper.getShortVisitsToday(logicalDay));
            int total = Math.max(0, lastIgCount) + Math.max(0, lastYtCount);
            String watchStr = PrefsHelper.formatWatchDuration(prefsHelper.getWatchSeconds(today));
            prompt.setText(total + " clips · " + visits + " visits · " + watchStr + " today\nTap 1 → 2 → 3");
            int[] nums = new int[]{1, 2, 3};
            for (int i = nums.length - 1; i > 0; i--) {
                int j = roamRandom.nextInt(i + 1);
                int tmp = nums[i];
                nums[i] = nums[j];
                nums[j] = tmp;
            }
            final int[] expected = {1};
            for (int i = 0; i < opts.length; i++) {
                final TextView btn = opts[i];
                if (i >= 3) {
                    btn.setVisibility(View.GONE);
                    continue;
                }
                final int val = nums[i];
                btn.setVisibility(View.VISIBLE);
                btn.setText(String.valueOf(val));
                btn.setAlpha(1f);
                btn.setOnClickListener(v -> {
                    if (val == expected[0]) {
                        btn.setAlpha(0.35f);
                        expected[0]++;
                        if (expected[0] > 3) {
                            prefsHelper.recordChallengeCompleted();
                            grantMicroSnooze(today, logicalDay, nightKey, grantReels, 2, true, false, false, 2);
                        }
                    } else {
                        com.scrollbuddy.app.utils.HapticHelper.vibrateEdgeKnock(this, prefsHelper);
                        expected[0] = 1;
                        for (int k = 0; k < 3; k++) opts[k].setAlpha(1f);
                    }
                });
            }
            return;
        }
    }

    private void grantMicroSnooze(
            String today,
            String logicalDay,
            String nightKey,
            int grantReels,
            int effectiveStage,
            boolean activateCooldownWall,
            boolean consumeNightGrant,
            boolean isException,
            int veilMode
    ) {
        if (!isShieldAdded) return;
        long nowMs = System.currentTimeMillis();
        snoozeStartedAtMs = nowMs;
        if (!isException) {
            prefsHelper.incrementSnoozesUsedToday(logicalDay);
        }
        if (consumeNightGrant && nightKey != null && !nightKey.isEmpty()) {
            prefsHelper.markNightSnoozeUsed(nightKey);
        }
        prefsHelper.drainBotEnergy(today, com.scrollbuddy.app.utils.MindfulLogic.ENERGY_SNOOZE_COST);
        prefsHelper.setSnoozeReelsRemaining(grantReels);
        // Spec §2: Night snooze ceiling is 2 min (same as Stage 2), Stage 1 daytime is 3 min
        long failsafeMs = com.scrollbuddy.app.utils.MindfulLogic.snoozeFailsafeMs(
                consumeNightGrant ? 2 : effectiveStage);
        prefsHelper.setLimitShieldSnoozeUntil(nowMs + failsafeMs);
        prefsHelper.setActiveVeilMode(veilMode);
        if (activateCooldownWall) {
            long wallMs;
            if (consumeNightGrant) {
                wallMs = com.scrollbuddy.app.utils.MindfulLogic.nightCooldownDurationMs(
                        java.time.LocalDateTime.now(), prefsHelper.getBedtimeEndHour());
            } else {
                int breaches = prefsHelper.incrementCooldownBreachesToday(logicalDay);
                wallMs = com.scrollbuddy.app.utils.MindfulLogic.cooldownWallDurationMs(breaches);
            }
            prefsHelper.setSnoozeCooldownWallUntil(nowMs + wallMs);
        }
        dismissLimitShield();
        if (veilMode > 0) showSensoryVeil(veilMode);
        mainHandler.removeCallbacks(breakTicker);
        mainHandler.post(breakTicker);
        roamCooldownUntil = 0L;
        scheduleNextRoamCheck(3500L);
    }

    // ==================== Stage 0 Pre-Entry Card & Localized Sensory Veil ====================

    private void presentPreEntryOverlay(String reason, boolean lateNight) {
        if (windowManager == null || !PermissionHelper.canDrawOverlays(this)
                || isPreEntryAdded || isShieldAdded) return;
        preEntryView = appearanceInflater().inflate(R.layout.layout_pre_entry_card, null);
        TextView reasonTv = preEntryView.findViewById(R.id.tv_pre_entry_reason);
        TextView titleTv = preEntryView.findViewById(R.id.tv_pre_entry_title);
        TextView subTv = preEntryView.findViewById(R.id.tv_pre_entry_subtitle);
        CuteBotView bot = preEntryView.findViewById(R.id.cute_bot_pre_entry);
        TextView closeBtn = preEntryView.findViewById(R.id.btn_pre_entry_close);
        TextView continueBtn = preEntryView.findViewById(R.id.btn_pre_entry_continue);

        reasonTv.setText(reason != null && !reason.isEmpty() ? reason : "Quick mindful pause");
        if (lateNight) {
            titleTv.setText("Tomorrow-you needs sleep");
            subTv.setText("Wind-Down Mode is active. Ready to call it a night?");
            closeBtn.setText("Goodnight — Close App ✨");
            bot.setExpression(com.scrollbuddy.app.utils.MindfulLogic.EXPR_SLEEPY);
        } else {
            bot.setExpression(com.scrollbuddy.app.utils.MindfulLogic.EXPR_CURIOUS);
        }
        bot.setBotStyle(prefsHelper.getBotStyle());
        bot.setAccessory(prefsHelper.getBotAccessory());

        closeBtn.setOnClickListener(v -> {
            prefsHelper.recordImmediateExit();
            rewardMindfulExit(AppDatabase.getTodayDateString());
            dismissPreEntryOverlay();
            ScrollCounterAccessibilityService.requestSafeBackExit(this);
        });

        int delaySec = prefsHelper.getPreEntryDelaySeconds();
        continueBtn.setEnabled(false);
        continueBtn.setAlpha(0.55f);
        continueBtn.setText(String.format(Locale.getDefault(), "Wait %ds before watching...", delaySec));
        continueBtn.setOnClickListener(v -> {
            if (!continueBtn.isEnabled()) return;
            lastPreEntryCompletedElapsedMs = android.os.SystemClock.elapsedRealtime();
            dismissPreEntryOverlay();
            updateOverlayVisibility();
        });

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                computeShieldHeightPx(),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        try {
            windowManager.addView(preEntryView, params);
            isPreEntryAdded = true;
            isPreEntryVisible = true;
            if (overlayView != null) {
                overlayView.setVisibility(View.GONE);
                isPillCurrentlyVisible = false;
            }
            bot.resumeAnimations();
            // Live second-by-second countdown before Continue unlocks (configurable, default 30s)
            if (preEntryUnlockRunnable != null) {
                mainHandler.removeCallbacks(preEntryUnlockRunnable);
            }
            final long unlockAtMs = android.os.SystemClock.elapsedRealtime() + (delaySec * 1000L);
            preEntryUnlockRunnable = new Runnable() {
                @Override public void run() {
                    if (!isPreEntryAdded || preEntryView == null) {
                        preEntryUnlockRunnable = null;
                        return;
                    }
                    long remMs = unlockAtMs - android.os.SystemClock.elapsedRealtime();
                    if (remMs > 0L) {
                        int remSec = (int) ((remMs + 999L) / 1000L);
                        continueBtn.setText(String.format(Locale.getDefault(), "Wait %ds before watching...", remSec));
                        mainHandler.postDelayed(this, Math.min(1000L, remMs));
                    } else {
                        preEntryUnlockRunnable = null;
                        continueBtn.setEnabled(true);
                        continueBtn.setText("Continue to Reels / Shorts");
                        continueBtn.animate().alpha(0.92f).setDuration(220L).start();
                    }
                }
            };
            mainHandler.postDelayed(preEntryUnlockRunnable, 1000L);
        } catch (Exception ignored) {
            isPreEntryAdded = false;
            isPreEntryVisible = false;
            preEntryView = null;
        }
    }

    private void dismissPreEntryOverlay() {
        if (preEntryUnlockRunnable != null) {
            mainHandler.removeCallbacks(preEntryUnlockRunnable);
            preEntryUnlockRunnable = null;
        }
        isPreEntryVisible = false;
        if (!isPreEntryAdded || preEntryView == null || windowManager == null) return;
        CuteBotView bot = preEntryView.findViewById(R.id.cute_bot_pre_entry);
        if (bot != null) bot.pauseAnimations();
        try {
            windowManager.removeView(preEntryView);
        } catch (IllegalArgumentException ignored) {
        }
        preEntryView = null;
        isPreEntryAdded = false;
    }

    /**
     * Snooze-only pass-through dampening veil strictly over Reels/Shorts viewport.
     * Enforces alpha <= 0.60f and never combines FLAG_DIM_BEHIND with FLAG_NOT_TOUCHABLE
     * so Android 12+ never drops underlying touches.
     */
    private void showSensoryVeil(int mode) {
        if (windowManager == null || !PermissionHelper.canDrawOverlays(this) || mode <= 0) return;
        hideSensoryVeil();
        sensoryVeilView = appearanceInflater().inflate(R.layout.layout_sensory_veil, null);
        int bgRes = mode == 3 ? R.drawable.bg_sensory_vignette_amber
                : (mode == 2 ? R.drawable.bg_sensory_vignette_dim : R.drawable.bg_sensory_vignette);
        sensoryVeilView.setBackgroundResource(bgRes);

        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
        WindowManager.LayoutParams vp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                computeShieldHeightPx(),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                flags,
                PixelFormat.TRANSLUCENT
        );
        vp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        vp.alpha = mode == 1 ? 0.30f : 0.58f; // strictly <= 0.60f (Android 12+ touch-safe)
        if (mode >= 2 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                if (windowManager.isCrossWindowBlurEnabled()) {
                    vp.flags |= WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
                    vp.setBlurBehindRadius(20);
                }
            } catch (Exception ignored) {
            }
        }
        try {
            windowManager.addView(sensoryVeilView, vp);
            isVeilAdded = true;
        } catch (Exception ignored) {
            isVeilAdded = false;
            sensoryVeilView = null;
        }
    }

    private void hideSensoryVeil() {
        if (!isVeilAdded || sensoryVeilView == null || windowManager == null) return;
        try {
            windowManager.removeView(sensoryVeilView);
        } catch (IllegalArgumentException ignored) {
        }
        sensoryVeilView = null;
        isVeilAdded = false;
    }

    private void startTimedBreak(long durationMs) {
        rewardMindfulExit(AppDatabase.getTodayDateString());
        prefsHelper.startMindfulBreak(System.currentTimeMillis() + durationMs);
        dismissLimitShield();
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { startActivity(home); } catch (Exception ignored) {}
    }

    /**
     * Computes shield height dynamically using WindowInsets (API 30+) or nav-bar dimension
     * fallback so Instagram/YouTube's bottom navigation bar stays cleanly uncovered on
     * both gesture-navigation and 3-button-navigation devices.
     */
    private int computeShieldHeightPx() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        float density = dm.density;
        int appBottomTabsPx = Math.round(88 * density);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && windowManager != null) {
            WindowMetrics metrics = windowManager.getCurrentWindowMetrics();
            int totalHeight = metrics.getBounds().height();
            int navBarBottom = metrics.getWindowInsets()
                    .getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars())
                    .bottom;
            return Math.max(Math.round(320 * density), totalHeight - navBarBottom - appBottomTabsPx);
        }

        int navBarHeight = 0;
        int resId = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        if (resId > 0) {
            navBarHeight = getResources().getDimensionPixelSize(resId);
        }
        return Math.max(Math.round(320 * density), dm.heightPixels - navBarHeight - appBottomTabsPx);
    }

    private void startGuidedBreathing(TextView breatheBtn, TextView snoozeBtn) {
        if (breathingAnimator != null && breathingAnimator.isRunning()) {
            return;
        }
        breatheBtn.setEnabled(false);
        final boolean showSnoozeProgress = prefsHelper.isStrictModeEnabled()
                && !shieldInCooldownWall && !strictBreathCompleted;
        final CharSequence previousSnoozeText = snoozeBtn.getText();
        if (showSnoozeProgress) snoozeBtn.setEnabled(false);

        // 10-second calm cycle: 0..4s Inhale, 4..6s Hold, 6..10s Exhale
        final boolean[] cancelled = {false};
        breathingAnimator = ValueAnimator.ofFloat(0f, 10f);
        breathingAnimator.setDuration(10_000L);
        breathingAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        breathingAnimator.addUpdateListener(anim -> {
            if (!isShieldAdded || shieldBotView == null) {
                anim.cancel();
                return;
            }
            float sec = (float) anim.getAnimatedValue();
            if (showSnoozeProgress) {
                snoozeBtn.setText("Breathing · " + Math.max(1, 10 - (int) sec) + "s left");
            }
            if (shieldRing != null) {
                float scale = sec < 4 ? .9f + .28f * sec / 4
                        : sec < 6 ? 1.18f : 1.18f - .28f * Math.min(1f, (sec - 6) / 4);
                shieldRing.setScaleX(scale);
                shieldRing.setScaleY(scale);
            }
            if (sec < 4f) {
                float p = sec / 4f;
                shieldBotView.setBreathingOverride(0.90f + p * 0.28f);
                breatheBtn.setText(String.format(Locale.getDefault(), "Inhale slowly... %ds", Math.max(1, 4 - (int) sec)));
            } else if (sec < 6f) {
                shieldBotView.setBreathingOverride(1.18f);
                breatheBtn.setText("Hold gently...");
            } else {
                float p = Math.min(1f, (sec - 6f) / 4f);
                shieldBotView.setBreathingOverride(1.18f - p * 0.28f);
                breatheBtn.setText(String.format(Locale.getDefault(), "Exhale slowly... %ds", Math.max(1, 10 - (int) sec)));
            }
        });
        breathingAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationCancel(android.animation.Animator animation) {
                cancelled[0] = true;
                if (shieldBotView != null) shieldBotView.clearBreathingOverride();
                if (shieldRing != null) { shieldRing.setScaleX(1); shieldRing.setScaleY(1); }
                breatheBtn.setText("Take one 10s calming breath");
                breatheBtn.setEnabled(true);
                if (showSnoozeProgress) {
                    snoozeBtn.setText(previousSnoozeText);
                    snoozeBtn.setEnabled(true);
                }
            }
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (cancelled[0] || !isShieldAdded || shieldView == null) return;
                if (shieldBotView != null) {
                    shieldBotView.clearBreathingOverride();
                    shieldBotView.reactToScroll();
                }
                if (shieldRing != null) { shieldRing.setScaleX(1); shieldRing.setScaleY(1); }
                breatheBtn.setText("Nice & calm — Ready!");
                breatheBtn.setEnabled(true);
                if (!shieldInCooldownWall) {
                    strictBreathCompleted = true;
                    snoozeBtn.setText(pendingSnoozeLabel);
                    snoozeBtn.setEnabled(true);
                    snoozeBtn.setVisibility(View.VISIBLE);
                    snoozeBtn.setAlpha(1f);
                }
            }
        });
        breathingAnimator.start();
    }

    private String formatShieldMessage(int index, String template, int total, int limit) {
        try {
            switch (index) {
                case 2:
                    return String.format(Locale.getDefault(), template, limit, total);
                case 4:
                case 7:
                    return String.format(Locale.getDefault(), template, total, limit);
                case 5:
                    return String.format(Locale.getDefault(), template, limit);
                default:
                    return String.format(Locale.getDefault(), template, total);
            }
        } catch (Exception e) {
            return template;
        }
    }

    private void dismissLimitShield() {
        if (shieldCooldownTicker != null) {
            mainHandler.removeCallbacks(shieldCooldownTicker);
            shieldCooldownTicker = null;
        }
        shieldInCooldownWall = false;
        if (shieldBreakTicker != null) {
            mainHandler.removeCallbacks(shieldBreakTicker);
            shieldBreakTicker = null;
        }
        if (breathingAnimator != null) {
            breathingAnimator.cancel();
            breathingAnimator = null;
        }
        if (holdUnlockAnimator != null) {
            holdUnlockAnimator.cancel();
            holdUnlockAnimator = null;
        }
        if (emergencyHoldAnimator != null) {
            emergencyHoldAnimator.cancel();
            emergencyHoldAnimator = null;
        }
        if (!isShieldAdded || shieldView == null || windowManager == null) {
            return;
        }
        if (shieldBotView != null) {
            shieldBotView.clearBreathingOverride();
            shieldBotView.pauseAnimations();
            shieldBotView = null;
        }
        try {
            windowManager.removeView(shieldView);
        } catch (IllegalArgumentException ignored) {
        }
        shieldView = null;
        isShieldAdded = false;
        isShieldVisible = false;
    }

    @SuppressLint("ClickableViewAccessibility")
    private void setupOverlayView() {
        if (windowManager == null || !PermissionHelper.canDrawOverlays(this)) {
            return;
        }

        overlayView = appearanceInflater().inflate(R.layout.layout_floating_overlay, null);
        cuteBotView = overlayView.findViewById(R.id.cute_bot_overlay);
        igCountText = overlayView.findViewById(R.id.tv_overlay_ig);
        ytCountText = overlayView.findViewById(R.id.tv_overlay_yt);
        limitChipText = overlayView.findViewById(R.id.tv_overlay_limit);
        microBubbleText = overlayView.findViewById(R.id.tv_overlay_bubble);

        cuteBotView.setBotStyle(prefsHelper.getBotStyle());
        cuteBotView.setAccessory(prefsHelper.getBotAccessory());

        DisplayMetrics dm = getResources().getDisplayMetrics();
        float density = dm.density;
        overlayView.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int defaultX = Math.max(0, (dm.widthPixels - overlayView.getMeasuredWidth()) / 2);
        int statusBarId = getResources().getIdentifier("status_bar_height", "dimen", "android");
        int statusBarHeight = statusBarId > 0 ? getResources().getDimensionPixelSize(statusBarId) : 0;
        int defaultY = statusBarHeight + Math.round(6 * density);

        layoutParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
        );
        layoutParams.gravity = Gravity.TOP | Gravity.START;
        layoutParams.x = prefsHelper.getOverlayX(defaultX);
        layoutParams.y = prefsHelper.getOverlayY(defaultY);
        overlayView.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (layoutParams == null || windowManager == null
                    || !isOverlayAdded || right - left == oldRight - oldLeft) return;
            int maxX = Math.max(0, getResources().getDisplayMetrics().widthPixels - (right - left));
            layoutParams.x = prefsHelper.hasOverlayPosition()
                    ? Math.max(0, Math.min(maxX, prefsHelper.getOverlayX(layoutParams.x))) : maxX / 2;
            try { windowManager.updateViewLayout(view, layoutParams); } catch (IllegalArgumentException ignored) {}
        });

        final int touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();

        overlayView.setOnTouchListener(new View.OnTouchListener() {
            private int initialX;
            private int initialY;
            private float initialTouchX;
            private float initialTouchY;
            private boolean isDragging;
            private long downTime;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (layoutParams == null || windowManager == null) {
                    return false;
                }
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:

                        downTime = android.os.SystemClock.uptimeMillis();
                        initialX = layoutParams.x;
                        initialY = layoutParams.y;
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        isDragging = false;
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - initialTouchX;
                        float dy = event.getRawY() - initialTouchY;
                        if (!isDragging && (Math.abs(dx) > touchSlop || Math.abs(dy) > touchSlop)) {
                            isDragging = true;
                        }
                        if (isDragging) {
                            DisplayMetrics metrics = getResources().getDisplayMetrics();
                            int maxX = Math.max(0, metrics.widthPixels - overlayView.getWidth());
                            int maxY = Math.max(0, metrics.heightPixels - overlayView.getHeight());
                            layoutParams.x = Math.max(0, Math.min(maxX, initialX + Math.round(dx)));
                            layoutParams.y = Math.max(0, Math.min(maxY, initialY + Math.round(dy)));
                            try {
                                windowManager.updateViewLayout(overlayView, layoutParams);
                            } catch (IllegalArgumentException ignored) {
                            }
                        }
                        return true;

                    case MotionEvent.ACTION_UP:
                        if (isDragging) {
                            prefsHelper.saveOverlayPosition(layoutParams.x, layoutParams.y);
                        } else {
                            if (android.os.SystemClock.uptimeMillis() - downTime > 600) {
                                Intent launchIntent = new Intent(FloatingOverlayService.this, MainActivity.class);
                                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                                startActivity(launchIntent);
                            } else {
                                if (cuteBotView != null) cuteBotView.reactToTap();
                            }
                        }
                        return true;

                    default:
                        return false;
                }
            }
        });

        overlayView.setVisibility(View.GONE);
        try {
            windowManager.addView(overlayView, layoutParams);
            isOverlayAdded = true;
        } catch (Exception ignored) {
            isOverlayAdded = false;
        }
        isPillCurrentlyVisible = false;
    }

    private void updatePillAccent(float ratio) {
        if (overlayView == null) return;
        int tier = ratio >= 1 ? 3 : ratio >= .8f ? 2 : ratio >= .5f ? 1 : 0;
        if (tier == accentTier) return;
        accentTier = tier;
        int target = new int[]{0x663F506C, 0xAA818CF8, 0xAAFBBF24, 0xDDFB7185}[tier];
        View pill = overlayView.findViewById(R.id.overlay_pill);
        if (!(pill.getBackground() instanceof android.graphics.drawable.GradientDrawable)) return;
        android.graphics.drawable.GradientDrawable background =
                (android.graphics.drawable.GradientDrawable) pill.getBackground().mutate();
        if (accentAnimator != null) accentAnimator.cancel();
        accentAnimator = ValueAnimator.ofArgb(accentColor, target);
        accentAnimator.setDuration(350);
        accentAnimator.addUpdateListener(a -> {
            accentColor = (int) a.getAnimatedValue();
            background.setStroke(Math.max(1, Math.round(getResources().getDisplayMetrics().density)), accentColor);
        });
        accentAnimator.start();
    }

    private void animateCountPop(View view) {
        view.animate().cancel();
        view.setScaleX(1f);
        view.setScaleY(1f);
        view.animate()
                .scaleX(1.24f)
                .scaleY(1.24f)
                .setDuration(120L)
                .withEndAction(() -> view.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(160L)
                        .start())
                .start();
    }

    private void updateOverlayVisibility() {
        if (overlayView == null || !isOverlayAdded) {
            return;
        }
        boolean shouldShow = prefsHelper.isFloatingOverlayEnabled()
                && PermissionHelper.canDrawOverlays(this)
                && isTargetAppActive;
        boolean justShown = shouldShow && !lastWasPillShown;
        lastWasPillShown = shouldShow;
        overlayView.setVisibility(shouldShow ? View.VISIBLE : View.GONE);
        isPillCurrentlyVisible = shouldShow;
        if (shouldShow) {
            scheduleNextRoamCheck(currentRoamInitialDelayMs());
            // Stage 0 normal entry: brief 1.5s ambient budget cue when entering Reels/Shorts below cap
            if (justShown && !isOverLimitNow() && !isSnoozedNow() && !isShieldAdded && !isPreEntryAdded) {
                int total = Math.max(0, lastIgCount) + Math.max(0, lastYtCount);
                int limit = Math.max(1, prefsHelper.getDailyLimit());
                displayMicroBubble(total + " / " + limit + " clips today", 1500L);
            }
        } else {
            cancelRoamingImmediately();
        }
        mainHandler.removeCallbacks(breakTicker);
        if (shouldShow && (prefsHelper.getMindfulBreakEnd() > 0 || isSnoozedNow())) {
            mainHandler.post(breakTicker);
        }
        if (!shouldShow && microBubbleText != null) {
            mainHandler.removeCallbacks(hideBubbleRunnable);
            microBubbleText.setVisibility(View.GONE);
        }
        if (cuteBotView != null) {
            if (shouldShow) {
                cuteBotView.setBotStyle(prefsHelper.getBotStyle());
                cuteBotView.resumeAnimations();
            } else {
                cuteBotView.pauseAnimations();
            }
        }
    }

    private void bindTodayLiveData() {
        observedDate = AppDatabase.getTodayDateString();
        lastIgCount = -1;
        lastYtCount = -1;
        todayLiveData = database.dailyCountDao().getTodayCount(observedDate);
        todayLiveData.observeForever(countObserver);
    }

    private void ensureTodayDateObserved() {
        String currentToday = AppDatabase.getTodayDateString();
        if (!currentToday.equals(observedDate)) {
            if (todayLiveData != null) {
                todayLiveData.removeObserver(countObserver);
            }
            bindTodayLiveData();
        }
    }

    @Override
    public void onDestroy() {
        if (instance == this) instance = null;
        unregisterReceiver(screenReceiver);
        super.onDestroy();
        mainHandler.removeCallbacksAndMessages(null);
        cancelRoamingImmediately();
        removeRoamingOverlay();
        hideSensoryVeil();
        dismissPreEntryOverlay();

        if (accentAnimator != null) accentAnimator.cancel();
        mainHandler.removeCallbacks(hideBubbleRunnable);
        dismissLimitShield();
        if (cuteBotView != null) {
            cuteBotView.pauseAnimations();
        }
        if (todayLiveData != null) {
            todayLiveData.removeObserver(countObserver);
            todayLiveData = null;
        }
        if (windowManager != null && overlayView != null && isOverlayAdded) {
            try {
                windowManager.removeView(overlayView);
            } catch (IllegalArgumentException ignored) {
            }
            isOverlayAdded = false;
        }
        isPillCurrentlyVisible = false;
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
