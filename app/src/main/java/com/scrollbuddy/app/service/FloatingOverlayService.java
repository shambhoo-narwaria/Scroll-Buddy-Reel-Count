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
import com.scrollbuddy.app.ui.MainActivity;
import com.scrollbuddy.app.utils.PermissionHelper;
import com.scrollbuddy.app.utils.PrefsHelper;

import java.util.Locale;

public class FloatingOverlayService extends Service {

    public static final String ACTION_START = "com.scrollbuddy.app.action.OVERLAY_START";
    public static final String ACTION_STOP = "com.scrollbuddy.app.action.OVERLAY_STOP";
    public static final String ACTION_SHOW_TARGET_APP = "com.scrollbuddy.app.action.OVERLAY_SHOW_TARGET_APP";
    public static final String ACTION_HIDE_TARGET_APP = "com.scrollbuddy.app.action.OVERLAY_HIDE_TARGET_APP";
    public static final String ACTION_SHOW_LIMIT_SHIELD = "com.scrollbuddy.app.action.SHOW_LIMIT_SHIELD";
    public static final String ACTION_HIDE_LIMIT_SHIELD = "com.scrollbuddy.app.action.HIDE_LIMIT_SHIELD";
    public static final String ACTION_SHOW_MICRO_BUBBLE = "com.scrollbuddy.app.action.SHOW_MICRO_BUBBLE";
    public static final String ACTION_REFRESH_STYLE = "com.scrollbuddy.app.action.REFRESH_STYLE";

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

    public static volatile boolean isShieldVisible = false;

    // Mindful Limit Shield views
    private View shieldView;
    private CuteBotView shieldBotView;
    private ValueAnimator breathingAnimator;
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
            cuteBotView.setBotStyle(prefsHelper.getBotStyle());
            cuteBotView.setLimitProgress(ratio);
            if (limitChipText != null) {
                limitChipText.setText(total + "/" + limit);
                if (ratio >= 1.0f) {
                    limitChipText.setTextColor(0xFFFCA5A5);
                } else if (ratio >= 0.80f) {
                    limitChipText.setTextColor(0xFFFCD34D);
                } else {
                    limitChipText.setTextColor(0xFFCBD5E1);
                }
            }
            if (igIncreased || ytIncreased) {
                cuteBotView.reactToScroll();
            }
        }
    };

    public static void startOverlay(Context context) {
        sendAction(context, ACTION_START);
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

        if (ACTION_STOP.equals(action)) {
            isTargetAppActive = false;
            updateOverlayVisibility();
            if (!isShieldAdded) {
                stopSelf();
                return START_NOT_STICKY;
            }
            return START_NOT_STICKY;
        } else if (ACTION_REFRESH_STYLE.equals(action)) {
            if (cuteBotView != null) {
                cuteBotView.setBotStyle(prefsHelper.getBotStyle());
            }
            if (shieldBotView != null) {
                shieldBotView.setBotStyle(prefsHelper.getBotStyle());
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
            dismissLimitShield();
            if (!prefsHelper.isFloatingOverlayEnabled()) {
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
        if (microBubbleText == null || overlayView == null || overlayView.getVisibility() != View.VISIBLE) {
            return;
        }
        mainHandler.removeCallbacks(hideBubbleRunnable);
        microBubbleText.animate().cancel();
        microBubbleText.setText(message);
        microBubbleText.setAlpha(0f);
        microBubbleText.setVisibility(View.VISIBLE);
        microBubbleText.animate().alpha(1f).setDuration(180L).start();
        mainHandler.postDelayed(hideBubbleRunnable, 2600L);
    }

    private void presentLimitShield(int totalCount, int dailyLimit, boolean isFocusMode) {
        if (windowManager == null || !PermissionHelper.canDrawOverlays(this) || isShieldAdded) {
            return;
        }

        shieldView = LayoutInflater.from(this).inflate(R.layout.layout_limit_shield, null);
        View card = shieldView.findViewById(R.id.shield_card);
        shieldBotView = shieldView.findViewById(R.id.cute_bot_shield);
        TextView countChip = shieldView.findViewById(R.id.tv_shield_count_chip);
        TextView titleView = shieldView.findViewById(R.id.tv_shield_title);
        TextView messageView = shieldView.findViewById(R.id.tv_shield_message);
        TextView alternativeView = shieldView.findViewById(R.id.tv_shield_alternative);
        View takeBreakBtn = shieldView.findViewById(R.id.btn_shield_take_break);
        TextView breatheBtn = shieldView.findViewById(R.id.btn_shield_breathe);
        TextView snoozeBtn = shieldView.findViewById(R.id.btn_shield_snooze);

        int safeLimit = Math.max(1, dailyLimit);
        int idx = prefsHelper.nextShieldMessageIndex(SHIELD_PROMPTS.length);
        String[] prompt = SHIELD_PROMPTS[idx];

        if (isFocusMode) {
            countChip.setText("Focus / Bedtime Shield Active");
            titleView.setText("Focus time — Reels & Shorts are resting");
            messageView.setText("Your Focus or Bedtime schedule is active right now. Switch tabs to use other parts of the app, or take a mindful break.");
        } else {
            countChip.setText(String.format(Locale.getDefault(), "%d / %d scrolls today", totalCount, safeLimit));
            titleView.setText(prompt[0]);
            messageView.setText(formatShieldMessage(idx, prompt[1], totalCount, safeLimit));
        }

        String customAlt = prefsHelper.getCustomAlternative();
        if (!customAlt.isEmpty()) {
            alternativeView.setText(customAlt);
        } else {
            alternativeView.setText(prompt[2]);
        }

        shieldBotView.setBotStyle(prefsHelper.getBotStyle());
        shieldBotView.setLimitProgress(1.0f);
        shieldBotView.setOnClickListener(v -> shieldBotView.reactToTap());

        boolean strictMode = prefsHelper.isStrictModeEnabled();
        if (strictMode) {
            snoozeBtn.setText("Complete 10s breath to unlock snooze");
            snoozeBtn.setEnabled(false);
            snoozeBtn.setAlpha(0.55f);
        }

        breatheBtn.setOnClickListener(v -> startGuidedBreathing(breatheBtn, snoozeBtn));

        takeBreakBtn.setOnClickListener(v -> {
            dismissLimitShield();
            Intent homeIntent = new Intent(Intent.ACTION_MAIN);
            homeIntent.addCategory(Intent.CATEGORY_HOME);
            homeIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                startActivity(homeIntent);
            } catch (Exception ignored) {
            }
        });

        snoozeBtn.setOnClickListener(v -> {
            if (!snoozeBtn.isEnabled()) {
                return;
            }
            prefsHelper.setLimitShieldSnoozeUntil(System.currentTimeMillis() + SNOOZE_DURATION_MS);
            dismissLimitShield();
        });

        int shieldHeight = computeShieldHeightPx();

        WindowManager.LayoutParams shieldParams = new WindowManager.LayoutParams(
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
            windowManager.addView(shieldView, shieldParams);
            isShieldAdded = true;
            isShieldVisible = true;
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

        // 10-second calm cycle: 0..4s Inhale, 4..6s Hold, 6..10s Exhale
        breathingAnimator = ValueAnimator.ofFloat(0f, 10f);
        breathingAnimator.setDuration(10_000L);
        breathingAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        breathingAnimator.addUpdateListener(anim -> {
            if (!isShieldAdded || shieldBotView == null) {
                anim.cancel();
                return;
            }
            float sec = (float) anim.getAnimatedValue();
            if (sec < 4f) {
                float p = sec / 4f;
                shieldBotView.setBreathingOverride(0.90f + p * 0.28f);
                breatheBtn.setText(String.format(Locale.getDefault(), "Inhale slowly... %ds", Math.max(1, 4 - (int) sec)));
            } else if (sec < 6f) {
                shieldBotView.setBreathingOverride(1.18f);
                breatheBtn.setText("Hold gently...");
            } else if (sec < 10f) {
                float p = (sec - 6f) / 4f;
                shieldBotView.setBreathingOverride(1.18f - p * 0.28f);
                breatheBtn.setText(String.format(Locale.getDefault(), "Exhale slowly... %ds", Math.max(1, 10 - (int) sec)));
            } else {
                shieldBotView.clearBreathingOverride();
                shieldBotView.reactToScroll();
                breatheBtn.setText("Nice & calm — Ready!");
                breatheBtn.setEnabled(true);
                snoozeBtn.setText("Snooze 5 min");
                snoozeBtn.setEnabled(true);
                snoozeBtn.setAlpha(1.0f);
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
        if (breathingAnimator != null) {
            breathingAnimator.cancel();
            breathingAnimator = null;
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

        overlayView = LayoutInflater.from(this).inflate(R.layout.layout_floating_overlay, null);
        cuteBotView = overlayView.findViewById(R.id.cute_bot_overlay);
        igCountText = overlayView.findViewById(R.id.tv_overlay_ig);
        ytCountText = overlayView.findViewById(R.id.tv_overlay_yt);
        limitChipText = overlayView.findViewById(R.id.tv_overlay_limit);
        microBubbleText = overlayView.findViewById(R.id.tv_overlay_bubble);

        cuteBotView.setBotStyle(prefsHelper.getBotStyle());

        DisplayMetrics dm = getResources().getDisplayMetrics();
        float density = dm.density;
        int estimatedPillWidth = Math.round(176 * density);
        int defaultX = Math.max(0, (dm.widthPixels - estimatedPillWidth) / 2);
        int defaultY = Math.round(40 * density);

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

        final int touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();

        overlayView.setOnTouchListener(new View.OnTouchListener() {
            private int initialX;
            private int initialY;
            private float initialTouchX;
            private float initialTouchY;
            private boolean isDragging;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (layoutParams == null || windowManager == null) {
                    return false;
                }
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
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
                            if (cuteBotView != null) {
                                cuteBotView.reactToScroll();
                            }
                            Intent launchIntent = new Intent(FloatingOverlayService.this, MainActivity.class);
                            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                            startActivity(launchIntent);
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
        overlayView.setVisibility(shouldShow ? View.VISIBLE : View.GONE);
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
        super.onDestroy();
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
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
