package com.scrollbuddy.app.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.scrollbuddy.app.R;
import com.scrollbuddy.app.data.AppDatabase;
import com.scrollbuddy.app.data.DailyCount;
import com.scrollbuddy.app.databinding.ActivityMainBinding;
import com.scrollbuddy.app.service.FloatingOverlayService;
import com.scrollbuddy.app.utils.NotificationHelper;
import com.scrollbuddy.app.utils.PermissionHelper;
import com.scrollbuddy.app.utils.PrefsHelper;
import com.scrollbuddy.app.utils.AppearanceManager;
import com.scrollbuddy.app.utils.GradualLimitPlan;
import com.scrollbuddy.app.utils.MindfulLogic;
import com.scrollbuddy.app.widget.ScrollBuddyWidgetProvider;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private PrefsHelper prefsHelper;
    private AppDatabase database;

    private LiveData<DailyCount> todayLiveData;
    private String observedDate;
    private int currentTotalCount = 0;
    private int currentStreakDays = 0;
    private int replacementShuffleOffset = 0;
    private String selectedReplacementCategory = com.scrollbuddy.app.utils.ReplacementCatalog.CAT_ALL;
    private int currentTabNavId = R.id.nav_home;
    private com.scrollbuddy.app.utils.ReplacementBandit replacementBandit;
    private List<DailyCount> streakRecords;
    private boolean isUpdatingSwitches = false;
    private boolean askedNotificationOnce = false;
    private boolean checklistManuallyToggled = false;
    private final android.animation.ValueAnimator[] countAnimations = new android.animation.ValueAnimator[3];
    private final int[] displayedCounts = {-1, -1, -1};

    private void animateCount(int index, TextView view, int value) {
        if (displayedCounts[index] == value) return;
        if (countAnimations[index] != null) countAnimations[index].cancel();
        int start = displayedCounts[index] < 0 ? value : displayedCounts[index];
        displayedCounts[index] = value;
        if (start == value) { view.setText(String.valueOf(value)); return; }
        android.animation.ValueAnimator animator = android.animation.ValueAnimator.ofInt(start, value);
        countAnimations[index] = animator;
        animator.setDuration(300);
        animator.addUpdateListener(a -> view.setText(String.valueOf((int) a.getAnimatedValue())));
        animator.start();
    }
    private final android.os.Handler uiHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable dayChange = new Runnable() {
        @Override public void run() {
            if (!AppDatabase.getTodayDateString().equals(observedDate)) currentTotalCount = 0;
            ensureTodayObserved();
            updateDailyLimitUi(currentTotalCount);
            if (streakRecords != null) updateMindfulStreak(streakRecords);
            ScrollBuddyWidgetProvider.requestUpdate(getApplicationContext());
            java.time.ZonedDateTime now = java.time.ZonedDateTime.now();
            long delay = java.time.Duration.between(now,
                    now.toLocalDate().plusDays(1).atStartOfDay(now.getZone())).toMillis();
            uiHandler.postDelayed(this, Math.max(1000, delay));
        }
    };
    private final Runnable breakStatus = new Runnable() {
        @Override public void run() {
            long now = System.currentTimeMillis();
            int completed = prefsHelper.settleMindfulBreak(now);
            int seconds = com.scrollbuddy.app.utils.MindfulLogic.secondsRemaining(prefsHelper.getMindfulBreakEnd(), now);
            binding.tvBreakStatus.setText(seconds > 0
                    ? String.format(Locale.getDefault(), "Break remaining · %d:%02d", seconds / 60, seconds % 60)
                    : "Completed break timers · " + completed);
            binding.btnQuickBreak.setText(seconds > 0
                    ? String.format(Locale.getDefault(), "Break %d:%02d", seconds / 60, seconds % 60)
                    : "5m Break");
            if (seconds > 0) uiHandler.postDelayed(this, 1000);
        }
    };

    private final Observer<DailyCount> todayCountObserver = dailyCount -> {
        int ig = dailyCount != null ? dailyCount.instagramCount : 0;
        int yt = dailyCount != null ? dailyCount.youtubeCount : 0;
        int total = ig + yt;
        currentTotalCount = total;

        animateCount(0, binding.tvInstagramCount, ig);
        animateCount(1, binding.tvYoutubeCount, yt);
        animateCount(2, binding.tvTotalCount, total);

        int igPct = total > 0 ? Math.round((ig * 100f) / total) : 0;
        int ytPct = total > 0 ? (100 - igPct) : 0;
        binding.tvInstagramShare.setText(igPct + "%");
        binding.tvYoutubeShare.setText(ytPct + "%");
        binding.progressInstagramShare.setProgressCompat(igPct, true);
        binding.progressYoutubeShare.setProgressCompat(ytPct, true);

        updateDailyLimitUi(total);
        updateWatchTimeUi();
    };

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                refreshPermissionChecklist();
                if (!isGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                        && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
                    PermissionHelper.openAppNotificationSettings(this);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        prefsHelper = new PrefsHelper(this);
        database = AppDatabase.getInstance(this);
        NotificationHelper.createNotificationChannel(this);

        setupDateHeader();
        setupPermissionButtons();
        setupControls();
        setupBottomNav();
        if (savedInstanceState != null) {
            int tab = savedInstanceState.getInt("selected_tab", R.id.nav_home);
            binding.bottomNav.setSelectedItemId(tab);
        }
        observeTodayCounts();
        observeStreak();

        binding.cuteBotDashboard.setOnClickListener(v -> {
            binding.cuteBotDashboard.reactToTap();
            com.scrollbuddy.app.utils.HapticHelper.vibrateSoftPurr(this, prefsHelper);
        });
        binding.cuteBotCompanionStage.setOnClickListener(v -> {
            binding.cuteBotCompanionStage.reactToTap();
            com.scrollbuddy.app.utils.HapticHelper.vibrateSoftPurr(this, prefsHelper);
        });
        binding.btnQuickLimit.setOnClickListener(v -> showEditLimitDialog());
        binding.btnGradualPlan.setOnClickListener(v -> showGradualPlan());
        binding.btnQuickFocus.setOnClickListener(v -> {
            boolean next = !prefsHelper.isManualFocusModeActive();
            prefsHelper.setManualFocusModeActive(next);
            if (!next) {
                FloatingOverlayService.hideLimitShield(this);
            }
            updateQuickFocusButton();
            Toast.makeText(this, next ? "Focus Shield ON" : "Focus Shield OFF", Toast.LENGTH_SHORT).show();
        });
        binding.btnQuickBreak.setOnClickListener(v -> {
            long now = System.currentTimeMillis();
            int remSec = com.scrollbuddy.app.utils.MindfulLogic.secondsRemaining(prefsHelper.getMindfulBreakEnd(), now);
            if (remSec > 0) {
                Toast.makeText(this,
                        String.format(Locale.getDefault(), "Break already active · %d:%02d left", remSec / 60, remSec % 60),
                        Toast.LENGTH_SHORT).show();
                return;
            }
            prefsHelper.startMindfulBreak(now + 5 * 60_000L);
            FloatingOverlayService.hideLimitShield(this);
            uiHandler.removeCallbacks(breakStatus);
            uiHandler.post(breakStatus);
            Toast.makeText(this, "5-minute mindful break started ✨", Toast.LENGTH_SHORT).show();
        });

        binding.layoutChecklistHeader.setOnClickListener(v -> {
            checklistManuallyToggled = true;
            boolean currentlyVisible = binding.layoutChecklistBody.getVisibility() == View.VISIBLE;
            binding.layoutChecklistBody.setVisibility(currentlyVisible ? View.GONE : View.VISIBLE);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (prefsHelper.settlePendingExit(System.currentTimeMillis(), false)) {
            String[] pendingRep = prefsHelper.consumePendingReplacementTap();
            if (pendingRep != null && replacementBandit != null) {
                replacementBandit.recordOutcome(pendingRep[0], pendingRep[1], true, true);
                if (pendingRep.length > 3 && "1".equals(pendingRep[3])) {
                    prefsHelper.recordReplacementSustainedExit();
                }
            }
            Toast.makeText(this, "+15 Mindful Exit Spark earned! ✨", Toast.LENGTH_SHORT).show();
        }
        renderReplacementItems();
        uiHandler.removeCallbacks(breakStatus);
        uiHandler.post(breakStatus);
        setupDateHeader();
        ensureTodayObserved();
        refreshPermissionChecklist();
        syncSwitchesWithState();
        updateDailyLimitUi(currentTotalCount);
        updateWatchTimeUi();
        uiHandler.removeCallbacks(dayChange);
        uiHandler.post(dayChange);
    }

    @Override protected void onPause() {
        for (android.animation.ValueAnimator animator : countAnimations) if (animator != null) animator.cancel();
        if (displayedCounts[0] >= 0) binding.tvInstagramCount.setText(String.valueOf(displayedCounts[0]));
        if (displayedCounts[1] >= 0) binding.tvYoutubeCount.setText(String.valueOf(displayedCounts[1]));
        if (displayedCounts[2] >= 0) binding.tvTotalCount.setText(String.valueOf(displayedCounts[2]));
        uiHandler.removeCallbacksAndMessages(null);
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("selected_tab", binding.bottomNav.getSelectedItemId());
    }

    private void updateWatchTimeUi() {
        String today = AppDatabase.getTodayDateString();
        int watchSec = prefsHelper.getWatchSeconds(today);
        int timeLimitMin = prefsHelper.getDailyTimeLimitMinutes();
        String formatted = PrefsHelper.formatWatchDuration(watchSec);
        if (timeLimitMin > 0) {
            binding.tvWatchTimeToday.setText(formatted + " / " + timeLimitMin + "m watched");
        } else {
            binding.tvWatchTimeToday.setText(formatted + " watched today");
        }
    }

    private void setupDateHeader() {
        String formatted = LocalDate.now()
                .format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
                .toUpperCase(Locale.getDefault());
        binding.tvTodayDate.setText(getString(R.string.history_today).toUpperCase(Locale.getDefault())
                + " · " + formatted);
    }

    private void setupPermissionButtons() {
        binding.btnPermAccessibility.setOnClickListener(v -> {
            if (PermissionHelper.isAccessibilityServiceEnabled(this)) {
                PermissionHelper.openAccessibilitySettings(this);
            } else {
                showAccessibilityDisclosureDialog();
            }
        });

        binding.btnPermOverlay.setOnClickListener(v ->
                PermissionHelper.openOverlaySettings(this));

        binding.btnPermBattery.setOnClickListener(v ->
                PermissionHelper.openBatteryOptimizationSettings(this));

        binding.btnPermNotifications.setOnClickListener(v -> handleNotificationPermissionClick());

        binding.btnOpenAppInfo.setOnClickListener(v ->
                PermissionHelper.openAppDetailsSettings(this));
    }

    private void handleNotificationPermissionClick() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            boolean runtimeGranted = ContextCompat.checkSelfPermission(
                    this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
            if (!runtimeGranted) {
                if (!askedNotificationOnce || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
                    askedNotificationOnce = true;
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
                } else {
                    PermissionHelper.openAppNotificationSettings(this);
                }
                return;
            }
        }
        PermissionHelper.openAppNotificationSettings(this);
    }

    private void setupBottomNav() {
        binding.layoutMindfulControls.setVisibility(View.VISIBLE);
        binding.btnControlsExpand.setText("Mindful controls ▴");
        binding.bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_history) {
                startActivity(new Intent(this, HistoryActivity.class));
                return false;
            }
            showTab(id);
            return true;
        });
        binding.bottomNav.setSelectedItemId(R.id.nav_home);
        showTab(R.id.nav_home);
    }

    private void showTab(int navId) {
        currentTabNavId = navId;
        boolean home = navId == R.id.nav_home;
        boolean companion = navId == R.id.nav_companion;
        boolean settings = navId == R.id.nav_settings;
        setSectionVisible(binding.sectionHero, home);
        setSectionVisible(binding.sectionQuickActions, home);
        setSectionVisible(binding.sectionSplit, home);
        setSectionVisible(binding.sectionLimit, home);
        setSectionVisible(binding.sectionReplacements, home);
        setSectionVisible(binding.sectionChecklist, home);
        if (!home) {
            binding.cardSlipRecovery.setVisibility(View.GONE);
            binding.cardTaperCoach.setVisibility(View.GONE);
        } else if (streakRecords != null) {
            updateMindfulStreak(streakRecords);
        }
        setSectionVisible(binding.sectionCompanion, companion);
        setSectionVisible(binding.sectionSettings, settings);
    }

    private void setSectionVisible(View section, boolean visible) {
        if (visible) {
            if (section.getVisibility() != View.VISIBLE) {
                section.setAlpha(0f);
                section.setTranslationY(24f);
                section.setVisibility(View.VISIBLE);
                section.animate().alpha(1f).translationY(0f).setDuration(240L).start();
            }
        } else {
            section.animate().cancel();
            section.setVisibility(View.GONE);
        }
    }

    private void setupControls() {
        binding.appearanceModes.check(AppearanceManager.isDark(this) ? R.id.mode_dark : R.id.mode_light);
        binding.appearanceModes.addOnButtonCheckedListener((group, checkedId, checked) -> {
            if (!checked) return;
            boolean dark = checkedId == R.id.mode_dark;
            if (dark != AppearanceManager.isDark(this)) AppearanceManager.setDark(this, dark);
        });
        binding.btnControlsExpand.setOnClickListener(v -> {
            boolean open = binding.layoutMindfulControls.getVisibility() != View.VISIBLE;
            binding.layoutMindfulControls.setVisibility(open ? View.VISIBLE : View.GONE);
            binding.btnControlsExpand.setText(open ? "Mindful controls ▴" : "Mindful controls ▾");
        });
        binding.btnBotStudio.setOnClickListener(v -> showBotStudio());
        binding.switchBotRoaming.setOnCheckedChangeListener((button, checked) -> {
            if (isUpdatingSwitches) return;
            prefsHelper.setBotRoamingEnabled(checked);
            FloatingOverlayService.refreshStyle(this);
        });
        binding.switchBotRoamingBeforeLimit.setOnCheckedChangeListener((button, checked) -> {
            if (isUpdatingSwitches) return;
            prefsHelper.setBotRoamingBeforeLimitEnabled(checked);
            FloatingOverlayService.refreshStyle(this);
        });
        binding.switchBedtimeMonkMode.setOnCheckedChangeListener((button, checked) -> {
            if (isUpdatingSwitches) return;
            prefsHelper.setBedtimeMonkModeEnabled(checked);
        });
        binding.btnEditLimit.setOnClickListener(v -> showEditLimitDialog());

        binding.switchFloatingOverlay.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isUpdatingSwitches) {
                return;
            }
            if (isChecked) {
                if (!PermissionHelper.canDrawOverlays(this)) {
                    isUpdatingSwitches = true;
                    binding.switchFloatingOverlay.setChecked(false);
                    isUpdatingSwitches = false;
                    Toast.makeText(this, R.string.overlay_permission_required_toast, Toast.LENGTH_LONG).show();
                    PermissionHelper.openOverlaySettings(this);
                    return;
                }
                prefsHelper.setFloatingOverlayEnabled(true);
                FloatingOverlayService.startOverlay(this);
                Toast.makeText(this, R.string.overlay_enabled_toast, Toast.LENGTH_SHORT).show();
            } else {
                prefsHelper.setFloatingOverlayEnabled(false);
                FloatingOverlayService.stopOverlay(this);
            }
        });

        binding.switchLimitShield.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isUpdatingSwitches) {
                return;
            }
            if (isChecked && !PermissionHelper.canDrawOverlays(this)) {
                isUpdatingSwitches = true;
                binding.switchLimitShield.setChecked(false);
                isUpdatingSwitches = false;
                Toast.makeText(this, R.string.overlay_permission_required_toast, Toast.LENGTH_LONG).show();
                PermissionHelper.openOverlaySettings(this);
                return;
            }
            prefsHelper.setLimitShieldEnabled(isChecked);
            if (isChecked) {
                prefsHelper.setLimitShieldSnoozeUntil(0L);
            } else {
                FloatingOverlayService.hideLimitShield(this);
            }
        });

        binding.chipGroupBotStyle.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (isUpdatingSwitches || checkedIds.isEmpty()) {
                return;
            }
            int id = checkedIds.get(0);
            int style = PrefsHelper.BOT_STYLE_PEARL;
            if (id == R.id.chip_style_cat) {
                style = PrefsHelper.BOT_STYLE_CAT;
            } else if (id == R.id.chip_style_cyber) {
                style = PrefsHelper.BOT_STYLE_CYBER;
            } else if (id == R.id.chip_style_cloud) {
                style = PrefsHelper.BOT_STYLE_CLOUD;
            }
            prefsHelper.setBotStyle(style);
            binding.cuteBotDashboard.setBotStyle(style);
            binding.cuteBotDashboard.reactToScroll();
            binding.cuteBotCompanionStage.setBotStyle(style);
            binding.cuteBotCompanionStage.reactToTap();
            updateCompanionStageLabel();
            FloatingOverlayService.refreshStyle(this);
            ScrollBuddyWidgetProvider.requestUpdate(this);
        });

        binding.switchDebugMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isUpdatingSwitches) {
                return;
            }
            prefsHelper.setDebugModeEnabled(isChecked);
        });

        binding.switchStrictMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isUpdatingSwitches) {
                return;
            }
            prefsHelper.setStrictModeEnabled(isChecked);
        });

        binding.switchBedtimeShield.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isUpdatingSwitches) {
                return;
            }
            prefsHelper.setBedtimeScheduleEnabled(isChecked);
            if (!isChecked) {
                FloatingOverlayService.hideLimitShield(this);
            }
        });

        binding.switchHaptics.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isUpdatingSwitches) {
                return;
            }
            prefsHelper.setHapticsEnabled(isChecked);
            binding.chipGroupHapticIntensity.setVisibility(isChecked ? View.VISIBLE : View.GONE);
        });

        binding.chipGroupHapticIntensity.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (isUpdatingSwitches || checkedIds == null || checkedIds.isEmpty()) {
                return;
            }
            int id = checkedIds.get(0);
            int level = id == R.id.chip_haptic_gentle ? PrefsHelper.HAPTIC_GENTLE
                    : id == R.id.chip_haptic_strong ? PrefsHelper.HAPTIC_STRONG
                    : PrefsHelper.HAPTIC_HARD;
            prefsHelper.setHapticIntensity(level);
            com.scrollbuddy.app.utils.HapticHelper.vibrateIslandGlideHard(this, prefsHelper);
        });

        binding.switchPreEntryGate.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isUpdatingSwitches) {
                return;
            }
            prefsHelper.setPreEntryGateEnabled(isChecked);
            binding.chipGroupPreEntryDelay.setVisibility(isChecked ? View.VISIBLE : View.GONE);
            if (!isChecked) {
                FloatingOverlayService.dismissPreEntryCard(this);
            }
        });

        binding.chipGroupPreEntryDelay.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (isUpdatingSwitches || checkedIds == null || checkedIds.isEmpty()) {
                return;
            }
            int id = checkedIds.get(0);
            int sec = id == R.id.chip_pre_entry_10s ? 10
                    : id == R.id.chip_pre_entry_15s ? 15
                    : id == R.id.chip_pre_entry_60s ? 60
                    : 30;
            prefsHelper.setPreEntryDelaySeconds(sec);
            Toast.makeText(this, "Re-open pause timer set to " + sec + "s", Toast.LENGTH_SHORT).show();
        });

        binding.btnCustomAlternative.setOnClickListener(v -> showCustomAlternativeDialog());
        binding.btnCustomAffirmation.setOnClickListener(v -> showCustomAffirmationDialog());
        binding.btnMyWhy.setOnClickListener(v -> showMyWhyDialog());
        binding.switchOffRoutinePause.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isUpdatingSwitches) return;
            prefsHelper.setOffRoutinePausedToday(AppDatabase.getTodayDateString(), isChecked);
            if (streakRecords != null) updateMindfulStreak(streakRecords);
            Toast.makeText(this, isChecked
                    ? "Paused taper & slip tracking for today"
                    : "Resumed normal habit tracking", Toast.LENGTH_SHORT).show();
        });
        binding.btnResetToday.setOnClickListener(v -> showResetTodayDialog());
        binding.btnClearAllData.setOnClickListener(v -> showClearAllLocalDataDialog());
        binding.btnNightWindow.setOnClickListener(v -> showNightWindowDialog());
        binding.btnRecoveryKeep.setOnClickListener(v -> {
            prefsHelper.markSlipRecoveryDismissedForDate(AppDatabase.getTodayDateString());
            binding.cardSlipRecovery.setVisibility(View.GONE);
        });
        binding.btnRecoveryAdjust.setOnClickListener(v -> {
            prefsHelper.markSlipRecoveryDismissedForDate(AppDatabase.getTodayDateString());
            binding.cardSlipRecovery.setVisibility(View.GONE);
            showEditLimitDialog();
        });

        setupReplacementHub();

        binding.btnViewHistory.setOnClickListener(v ->
                startActivity(new Intent(this, HistoryActivity.class)));
    }

    private void setupReplacementHub() {
        replacementBandit = new com.scrollbuddy.app.utils.ReplacementBandit(this);
        binding.btnShuffleReplacements.setOnClickListener(v -> {
            replacementShuffleOffset += 3;
            renderReplacementItems();
        });
        binding.chipGroupReplacementCat.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds == null || checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chip_rep_stress) {
                selectedReplacementCategory = com.scrollbuddy.app.utils.ReplacementCatalog.CAT_STRESS;
            } else if (id == R.id.chip_rep_fatigue) {
                selectedReplacementCategory = com.scrollbuddy.app.utils.ReplacementCatalog.CAT_FATIGUE;
            } else if (id == R.id.chip_rep_night) {
                selectedReplacementCategory = com.scrollbuddy.app.utils.ReplacementCatalog.CAT_NIGHT;
            } else if (id == R.id.chip_rep_boredom) {
                selectedReplacementCategory = com.scrollbuddy.app.utils.ReplacementCatalog.CAT_BOREDOM;
            } else if (id == R.id.chip_rep_autopilot) {
                selectedReplacementCategory = com.scrollbuddy.app.utils.ReplacementCatalog.CAT_AUTOPILOT;
            } else if (id == R.id.chip_rep_loneliness) {
                selectedReplacementCategory = com.scrollbuddy.app.utils.ReplacementCatalog.CAT_LONELINESS;
            } else {
                selectedReplacementCategory = com.scrollbuddy.app.utils.ReplacementCatalog.CAT_ALL;
            }
            replacementShuffleOffset = 0;
            renderReplacementItems();
        });
        renderReplacementItems();
    }

    private void renderReplacementItems() {
        android.widget.LinearLayout container = binding.layoutReplacementItems;
        container.removeAllViews();
        boolean online = com.scrollbuddy.app.utils.ReplacementCatalog.isOnline(this);
        List<com.scrollbuddy.app.utils.ReplacementCatalog.Item> raw =
                com.scrollbuddy.app.utils.ReplacementCatalog.getEligiblePool(selectedReplacementCategory, false, online);
        List<com.scrollbuddy.app.utils.ReplacementCatalog.Item> pool = new java.util.ArrayList<>();
        for (com.scrollbuddy.app.utils.ReplacementCatalog.Item it : raw) {
            if (replacementBandit == null || !replacementBandit.isOptedOut(it.id)) pool.add(it);
        }
        if (pool.isEmpty()) pool.addAll(raw);
        if (pool.isEmpty()) return;
        float d = getResources().getDisplayMetrics().density;
        int showCount = Math.min(3, pool.size());
        for (int i = 0; i < showCount; i++) {
            final com.scrollbuddy.app.utils.ReplacementCatalog.Item item =
                    pool.get((replacementShuffleOffset + i) % pool.size());
            android.widget.LinearLayout row = new android.widget.LinearLayout(this);
            row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setBackgroundResource(R.drawable.bg_kpi_tile_lavender);
            int padH = Math.round(12 * d);
            int padV = Math.round(10 * d);
            row.setPadding(padH, padV, padH, padV);
            android.widget.LinearLayout.LayoutParams rlp = new android.widget.LinearLayout.LayoutParams(
                    android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                    android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = i == 0 ? 0 : Math.round(8 * d);
            row.setLayoutParams(rlp);

            android.widget.LinearLayout textCol = new android.widget.LinearLayout(this);
            textCol.setOrientation(android.widget.LinearLayout.VERTICAL);
            android.widget.LinearLayout.LayoutParams tlp = new android.widget.LinearLayout.LayoutParams(
                    0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            tlp.setMarginEnd(Math.round(8 * d));
            textCol.setLayoutParams(tlp);

            TextView title = new TextView(this);
            title.setText(item.emoji + " " + item.title);
            title.setTextColor(ContextCompat.getColor(this, R.color.md_theme_onSurface));
            title.setTextSize(13f);
            title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
            textCol.addView(title);

            TextView sub = new TextView(this);
            sub.setText(item.subtitle);
            sub.setTextColor(ContextCompat.getColor(this, R.color.md_theme_onSurfaceVariant));
            sub.setTextSize(11.5f);
            textCol.addView(sub);

            TextView action = new TextView(this);
            action.setText(item.actionLabel);
            action.setTextColor(ContextCompat.getColor(this, R.color.md_theme_primary));
            action.setTextSize(11.5f);
            action.setTypeface(action.getTypeface(), android.graphics.Typeface.BOLD);

            row.addView(textCol);
            row.addView(action);
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(v -> {
                prefsHelper.recordReplacementTap(item.category, item.id, false);
                com.scrollbuddy.app.utils.ReplacementCatalog.launch(this, item);
            });

            // Swipe right to hide (prevents accidental mis-clicks vs. an X button)
            final int touchSlop = android.view.ViewConfiguration.get(this).getScaledTouchSlop();
            final float minSwipePx = 96f * d;
            row.setOnTouchListener(new View.OnTouchListener() {
                private float downX, downY;
                private boolean swiping;

                @Override
                public boolean onTouch(View v, android.view.MotionEvent ev) {
                    switch (ev.getActionMasked()) {
                        case android.view.MotionEvent.ACTION_DOWN:
                            downX = ev.getRawX();
                            downY = ev.getRawY();
                            swiping = false;
                            v.animate().cancel();
                            return true;
                        case android.view.MotionEvent.ACTION_MOVE: {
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
                        case android.view.MotionEvent.ACTION_UP: {
                            float dx = ev.getRawX() - downX;
                            float dy = ev.getRawY() - downY;
                            if (swiping) {
                                float threshold = Math.max(minSwipePx, v.getWidth() * 0.35f);
                                if (dx >= threshold) {
                                    v.animate()
                                            .translationX(v.getWidth())
                                            .alpha(0f)
                                            .setDuration(180L)
                                            .withEndAction(() -> {
                                                if (replacementBandit != null) replacementBandit.optOut(item.id);
                                                renderReplacementItems();
                                                com.google.android.material.snackbar.Snackbar
                                                        .make(binding.getRoot(), "Hidden: " + item.title,
                                                                com.google.android.material.snackbar.Snackbar.LENGTH_LONG)
                                                        .setAction("Undo", uv -> {
                                                            if (replacementBandit != null) replacementBandit.undoOptOut(item.id);
                                                            renderReplacementItems();
                                                        })
                                                        .show();
                                            })
                                            .start();
                                } else {
                                    v.animate().translationX(0f).alpha(1f).setDuration(160L).start();
                                }
                                swiping = false;
                                return true;
                            } else if (Math.abs(dx) < touchSlop && Math.abs(dy) < touchSlop) {
                                v.performClick();
                                return true;
                            }
                            return false;
                        }
                        case android.view.MotionEvent.ACTION_CANCEL:
                            swiping = false;
                            v.animate().translationX(0f).alpha(1f).setDuration(160L).start();
                            return false;
                        default:
                            return false;
                    }
                }
            });
            container.addView(row);
        }
    }

    private void syncSwitchesWithState() {
        isUpdatingSwitches = true;
        boolean overlayEnabled = prefsHelper.isFloatingOverlayEnabled();
        if (overlayEnabled && !PermissionHelper.canDrawOverlays(this)) {
            overlayEnabled = false;
            prefsHelper.setFloatingOverlayEnabled(false);
            FloatingOverlayService.stopOverlay(this);
        } else if (overlayEnabled) {
            FloatingOverlayService.startOverlay(this);
        }
        binding.switchFloatingOverlay.setChecked(overlayEnabled);
        binding.switchLimitShield.setChecked(
                prefsHelper.isLimitShieldEnabled() && PermissionHelper.canDrawOverlays(this));
        binding.switchDebugMode.setChecked(prefsHelper.isDebugModeEnabled());
        binding.switchBotRoaming.setChecked(prefsHelper.isBotRoamingEnabled());
        binding.switchBotRoamingBeforeLimit.setChecked(prefsHelper.isBotRoamingBeforeLimitEnabled());
        binding.switchBedtimeMonkMode.setChecked(prefsHelper.isBedtimeMonkModeEnabled());
        binding.switchOffRoutinePause.setChecked(prefsHelper.isOffRoutinePausedToday(AppDatabase.getTodayDateString()));

        binding.switchStrictMode.setChecked(prefsHelper.isStrictModeEnabled());
        binding.switchBedtimeShield.setChecked(prefsHelper.isBedtimeScheduleEnabled());
        updateBedtimeWindowLabel();
        boolean hapticsOn = prefsHelper.isHapticsEnabled();
        binding.switchHaptics.setChecked(hapticsOn);
        binding.chipGroupHapticIntensity.setVisibility(hapticsOn ? View.VISIBLE : View.GONE);
        int intensity = prefsHelper.getHapticIntensity();
        binding.chipGroupHapticIntensity.check(
                intensity == PrefsHelper.HAPTIC_GENTLE ? R.id.chip_haptic_gentle
                        : intensity == PrefsHelper.HAPTIC_STRONG ? R.id.chip_haptic_strong
                        : R.id.chip_haptic_hard);

        boolean preEntryOn = prefsHelper.isPreEntryGateEnabled();
        binding.switchPreEntryGate.setChecked(preEntryOn);
        binding.chipGroupPreEntryDelay.setVisibility(preEntryOn ? View.VISIBLE : View.GONE);
        int preEntrySec = prefsHelper.getPreEntryDelaySeconds();
        binding.chipGroupPreEntryDelay.check(
                preEntrySec <= 10 ? R.id.chip_pre_entry_10s
                        : preEntrySec <= 15 ? R.id.chip_pre_entry_15s
                        : preEntrySec >= 60 ? R.id.chip_pre_entry_60s
                        : R.id.chip_pre_entry_30s);

        int style = prefsHelper.getBotStyle();
        int accessory = prefsHelper.getBotAccessory();
        binding.cuteBotDashboard.setBotStyle(style);
        binding.cuteBotDashboard.setAccessory(accessory);
        binding.cuteBotCompanionStage.setBotStyle(style);
        binding.cuteBotCompanionStage.setAccessory(accessory);
        updateCompanionStageLabel();
        updateQuickFocusButton();
        if (style == PrefsHelper.BOT_STYLE_PEARL) {
            binding.chipGroupBotStyle.check(R.id.chip_style_pearl);
        } else if (style == PrefsHelper.BOT_STYLE_CAT) {
            binding.chipGroupBotStyle.check(R.id.chip_style_cat);
        } else if (style == PrefsHelper.BOT_STYLE_CYBER) {
            binding.chipGroupBotStyle.check(R.id.chip_style_cyber);
        } else if (style == PrefsHelper.BOT_STYLE_CLOUD) {
            binding.chipGroupBotStyle.check(R.id.chip_style_cloud);
        } else {
            binding.chipGroupBotStyle.clearCheck();
        }
        isUpdatingSwitches = false;
    }

    private void showBotStudio() {
        android.widget.LinearLayout content = new android.widget.LinearLayout(this);
        content.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        content.setPadding(pad, 0, pad, 0);
        CuteBotView preview = new CuteBotView(this);
        content.addView(preview, -1, Math.round(180 * getResources().getDisplayMetrics().density));
        preview.setBotStyle(prefsHelper.getBotStyle());
        preview.setAccessory(prefsHelper.getBotAccessory());
        preview.setOnClickListener(v -> preview.reactToTap());
        String[] styles = {
                "Pearl", "Cozy Cat", "Neon Cyber", "Sleepy Cloud",
                "Sakura Bunny", "Matcha Frog", "Astro Fox", "Pixel Buddy",
                "Mochi", "Axolotl", "Mushroom Sprite"
        };
        String[] accessories = {
                "None", "Tiny Crown", "Sprout Leaf", "Headphones", "Sleep Cap",
                "Cozy Scarf", "Tiny Glasses", "Party Hat", "Daisy Flower"
        };
        String[] expressions = {
                "Calm", "Happy", "Excited", "Curious", "Worried",
                "Sleepy", "Proud", "Dizzy", "Smug", "Pleading"
        };
        android.widget.Spinner style = studioSpinner(content, "Companion (11 styles)", styles);
        android.widget.Spinner accessory = studioSpinner(content, "Accessory (9 items)", accessories);
        android.widget.Spinner mood = studioSpinner(content, "Expression preview", expressions);
        style.setSelection(prefsHelper.getBotStyle());
        accessory.setSelection(prefsHelper.getBotAccessory());
        android.widget.AdapterView.OnItemSelectedListener listener = new android.widget.AdapterView.OnItemSelectedListener() {
            public void onNothingSelected(android.widget.AdapterView<?> parent) {}
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                preview.setBotStyle(style.getSelectedItemPosition());
                preview.setAccessory(accessory.getSelectedItemPosition());
                preview.setExpression(Math.max(0, mood.getSelectedItemPosition()));
            }
        };
        style.setOnItemSelectedListener(listener);
        accessory.setOnItemSelectedListener(listener);
        mood.setOnItemSelectedListener(listener);
        new MaterialAlertDialogBuilder(this).setTitle("Bot Studio")
                .setMessage("Tap your companion to try a reaction.")
                .setView(content).setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, (d, w) -> {
                    prefsHelper.setBotStyle(style.getSelectedItemPosition());
                    prefsHelper.setBotAccessory(accessory.getSelectedItemPosition());
                    binding.cuteBotDashboard.setBotStyle(prefsHelper.getBotStyle());
                    binding.cuteBotDashboard.setAccessory(prefsHelper.getBotAccessory());
                    binding.cuteBotDashboard.reactToTap();
                    binding.cuteBotCompanionStage.setBotStyle(prefsHelper.getBotStyle());
                    binding.cuteBotCompanionStage.setAccessory(prefsHelper.getBotAccessory());
                    binding.cuteBotCompanionStage.reactToTap();
                    updateCompanionStageLabel();
                    FloatingOverlayService.refreshStyle(this);
                    ScrollBuddyWidgetProvider.requestUpdate(this);
                }).show();
    }

    private android.widget.Spinner studioSpinner(android.widget.LinearLayout parent, String label, String[] items) {
        TextView title = new TextView(this);
        title.setText(label);
        parent.addView(title);
        android.widget.Spinner spinner = new android.widget.Spinner(this);
        android.widget.ArrayAdapter<String> adapter = new android.widget.ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, items);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        parent.addView(spinner);
        return spinner;
    }

    private void observeStreak() {
        database.dailyCountDao().getLast30Days().observe(this, this::updateMindfulStreak);
    }

    private void updateMindfulStreak(List<DailyCount> records) {
        streakRecords = records;
        int limit = prefsHelper.getDailyLimit();
        int freezes = prefsHelper.getStreakFreezesAvailable();
        int streak = MindfulLogic.streakWithFreeze(records, LocalDate.now(), prefsHelper::getDailyLimitForDate, freezes);
        currentStreakDays = streak;
        binding.tvMindfulStreak.setText(streak + "d streak" + (freezes > 0 ? " ❄" : ""));
        int best = MindfulLogic.longestStreak(records, prefsHelper::getDailyLimitForDate);
        int spark = prefsHelper.getSparkPoints();
        String badges = best >= 7 ? "First Mindful Day · 3-Day Streak · 7-Day Streak · Under-Limit Champion"
                : best >= 3 ? "First Mindful Day · 3-Day Streak"
                : best >= 1 ? "First Mindful Day" : "Complete an under-limit day to earn your first badge";
        int[] cons7 = MindfulLogic.consistencyInWindow(records, LocalDate.now(), limit, 7);
        String consText = cons7[1] > 0 ? (" · " + cons7[0] + "/" + cons7[1] + " days in target") : "";
        binding.tvMilestones.setText("Mindful milestones · ✨ " + spark + " Spark · ❄ " + freezes + " Freeze" + consText + "\n" + badges);
        String today = AppDatabase.getTodayDateString();
        boolean onHomeTab = currentTabNavId == R.id.nav_home;
        boolean freezeSaved = com.scrollbuddy.app.utils.MindfulLogic.didFreezeSaveYesterday(
                records, LocalDate.now(), prefsHelper.getDailyLimitForDate(LocalDate.now().minusDays(1).toString()), freezes);
        boolean dismissedToday = prefsHelper.isSlipRecoveryDismissedForDate(today);
        if (onHomeTab && freezeSaved && !dismissedToday) {
            binding.tvSlipRecoveryMsg.setText(String.format(Locale.getDefault(),
                    "One rough night doesn't erase your %d-day streak (Freeze bridged yesterday).", streak));
            binding.btnRecoveryKeep.setText("Keep " + limit + "-clip goal");
            binding.cardSlipRecovery.setVisibility(View.VISIBLE);
        } else {
            binding.cardSlipRecovery.setVisibility(View.GONE);
        }

        // Hybrid Gradual Habit Taper Coach (only on Home tab, once per day, 3 equal-weight controls)
        boolean offRoutine = prefsHelper.isOffRoutinePausedToday(today);
        MindfulLogic.StepDownRecommendation taper = MindfulLogic.computeStepDownRecommendation(
                records, LocalDate.now(), limit, MindfulLogic.MIN_TAPER_FLOOR, offRoutine);
        if (onHomeTab && taper != null && !prefsHelper.isTaperDismissedForDate(today)) {
            boolean isCushion = taper.state == MindfulLogic.StepDownRecommendation.STATE_CUSHION_OFFER;
            binding.tvTaperCoachTitle.setText(isCushion ? "Stepping-Stone Cushion 🌿" : "Habit Taper Coach 📉");
            binding.tvTaperCoachMsg.setText(taper.reason);
            binding.btnTaperAccept.setText(isCushion
                    ? "Try " + taper.recommendedLimit + "/day cushion"
                    : "Try " + taper.recommendedLimit + "/day (+10 ✨)");
            binding.btnTaperDismiss.setText("Stay at " + taper.currentLimit);
            binding.btnTaperAccept.setOnClickListener(v -> {
                prefsHelper.setDailyLimit(taper.recommendedLimit);
                if (isCushion) {
                    prefsHelper.resetSnoozeAndCooldownState(
                            today,
                            prefsHelper.getLogicalDayKey(),
                            prefsHelper.getCurrentNightWindowKey());
                    prefsHelper.bumpResetVersion();
                    FloatingOverlayService.hideLimitShield(this);
                } else {
                    prefsHelper.addSparkPoints(MindfulLogic.TAPER_ACCEPT_SPARK_BONUS);
                }
                prefsHelper.markTaperDismissedForDate(today);
                binding.cardTaperCoach.setVisibility(View.GONE);
                updateDailyLimitUi(currentTotalCount);
                ScrollBuddyWidgetProvider.requestUpdate(getApplicationContext());
                Toast.makeText(this, isCushion
                        ? "Stepping-stone cushion active: " + taper.recommendedLimit + "/day (snoozes reset) 🌿"
                        : "Goal nudged to " + taper.recommendedLimit + "/day · +"
                                + MindfulLogic.TAPER_ACCEPT_SPARK_BONUS + " Spark ✨",
                        Toast.LENGTH_SHORT).show();
            });
            binding.btnTaperDismiss.setOnClickListener(v -> {
                prefsHelper.markTaperDismissedForDate(today);
                binding.cardTaperCoach.setVisibility(View.GONE);
            });
            binding.btnTaperAdjust.setOnClickListener(v -> {
                prefsHelper.markTaperDismissedForDate(today);
                binding.cardTaperCoach.setVisibility(View.GONE);
                showEditLimitDialog();
            });
            binding.cardTaperCoach.setVisibility(View.VISIBLE);
        } else {
            binding.cardTaperCoach.setVisibility(View.GONE);
        }
        if (streak >= 3 && binding.tvMindfulStreak.getTag() == null) {
            binding.tvMindfulStreak.setTag(Boolean.TRUE);
            binding.cuteBotDashboard.reactToTap();
        }
    }

    private void showCustomAlternativeDialog() {
        TextInputLayout til = new TextInputLayout(this);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        til.setPadding(pad, pad / 2, pad, 0);
        til.setHint("e.g. Drink water & read 2 pages");

        TextInputEditText et = new TextInputEditText(this);
        et.setText(prefsHelper.getCustomAlternative());
        til.addView(et);

        new MaterialAlertDialogBuilder(this)
                .setTitle("My Break Activity")
                .setMessage("Shown inside your Limit Break Shield when you reach your limit.")
                .setView(til)
                .setNegativeButton(R.string.cancel, null)
                .setNeutralButton("Clear", (d, w) -> {
                    prefsHelper.setCustomAlternative("");
                    Toast.makeText(this, "Using rotating built-in suggestions", Toast.LENGTH_SHORT).show();
                })
                .setPositiveButton(R.string.save, (d, w) -> {
                    String text = et.getText() != null ? et.getText().toString().trim() : "";
                    prefsHelper.setCustomAlternative(text);
                    Toast.makeText(this, "Saved your break activity", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void showCustomAffirmationDialog() {
        TextInputLayout til = new TextInputLayout(this);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        til.setPadding(pad, pad / 2, pad, 0);
        til.setHint("25–45 chars (e.g. I protect my focus and rest)");

        TextInputEditText et = new TextInputEditText(this);
        et.setText(prefsHelper.getAffirmationPhrase());
        til.addView(et);

        new MaterialAlertDialogBuilder(this)
                .setTitle("My Value Reminder")
                .setMessage("Typed during Snooze 2 Mode A to break autopilot scrolling.")
                .setView(til)
                .setNegativeButton(R.string.cancel, null)
                .setNeutralButton("Default", (d, w) -> {
                    prefsHelper.setAffirmationPhrase("");
                    Toast.makeText(this, "Reset to default reminder", Toast.LENGTH_SHORT).show();
                })
                .setPositiveButton(R.string.save, (d, w) -> {
                    String text = et.getText() != null ? et.getText().toString().trim() : "";
                    prefsHelper.setAffirmationPhrase(text);
                    Toast.makeText(this, "Saved your value reminder", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void showMyWhyDialog() {
        TextInputLayout til = new TextInputLayout(this);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        til.setPadding(pad, pad / 2, pad, 0);
        til.setHint("e.g. deeper sleep, reading, or finishing my project");

        TextInputEditText et = new TextInputEditText(this);
        et.setText(prefsHelper.getMyWhy());
        til.addView(et);

        new MaterialAlertDialogBuilder(this)
                .setTitle("My WHY")
                .setMessage("When you step away from Reels & Shorts, what do you want more room for?")
                .setView(til)
                .setNegativeButton(R.string.cancel, null)
                .setNeutralButton("Clear", (d, w) -> {
                    prefsHelper.setMyWhy("");
                    Toast.makeText(this, "Cleared personal WHY", Toast.LENGTH_SHORT).show();
                })
                .setPositiveButton(R.string.save, (d, w) -> {
                    String text = et.getText() != null ? et.getText().toString().trim() : "";
                    prefsHelper.setMyWhy(text);
                    Toast.makeText(this, "Saved your personal WHY ✨", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void showAccessibilityDisclosureDialog() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Accessibility Service Disclosure")
                .setMessage("ScrollBuddy uses Android's Accessibility Service strictly to detect when you are viewing Instagram Reels or YouTube Shorts so it can count clips and show mindful breaks.\n\n"
                        + "• Instagram and YouTube screen structure and visible labels are inspected to identify Reels and Shorts.\n"
                        + "• Visible Short titles may be compared temporarily to detect a change. Titles and screenshots are not saved.\n"
                        + "• Counts and settings are stored locally. CSV export is available only when you choose it.\n"
                        + "• You can disable this permission anytime in Android Settings.")
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton("Continue to Settings", (d, w) ->
                        PermissionHelper.openAccessibilitySettings(this))
                .show();
    }

    private void showNightWindowDialog() {
        final String[] labels = {
                "9:00 PM – 6:00 AM",
                "10:00 PM – 6:00 AM",
                "11:00 PM – 6:00 AM (Default)",
                "11:00 PM – 7:00 AM",
                "12:00 AM – 7:00 AM"
        };
        final int[][] hours = {{21, 6}, {22, 6}, {23, 6}, {23, 7}, {0, 7}};
        int curStart = prefsHelper.getBedtimeStartHour();
        int curEnd = prefsHelper.getBedtimeEndHour();
        int checked = 2;
        for (int i = 0; i < hours.length; i++) {
            if (hours[i][0] == curStart && hours[i][1] == curEnd) {
                checked = i;
                break;
            }
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("Night / Wind-Down Window")
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    prefsHelper.setBedtimeWindowHours(hours[which][0], hours[which][1]);
                    updateBedtimeWindowLabel();
                    Toast.makeText(this, "Night window set to " + labels[which], Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void updateBedtimeWindowLabel() {
        int s = prefsHelper.getBedtimeStartHour();
        int e = prefsHelper.getBedtimeEndHour();
        binding.tvBedtimeWindowTitle.setText("Bedtime Shield (" + formatHour12(s) + " – " + formatHour12(e) + ")");
    }

    private static String formatHour12(int hour24) {
        int h = hour24 % 12;
        if (h == 0) h = 12;
        return h + (hour24 < 12 ? " AM" : " PM");
    }

    private void showClearAllLocalDataDialog() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Clear All Local Data?")
                .setMessage("This permanently deletes all saved scroll history, streaks, Spark points, and session metrics from this device.")
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton("Clear All", (d, w) -> {
                    prefsHelper.clearAllLocalData();
                    getSharedPreferences("history_experiment", MODE_PRIVATE).edit().clear().apply();
                    getSharedPreferences("scrollbuddy_replacement_bandit", MODE_PRIVATE).edit().clear().apply();
                    prefsHelper.bumpResetVersion();
                    FloatingOverlayService.hideLimitShield(this);
                    FloatingOverlayService.dismissPreEntryCard(this);
                    AppDatabase.databaseWriteExecutor.execute(() -> {
                        database.dailyCountDao().deleteAll();
                        ScrollBuddyWidgetProvider.requestUpdate(getApplicationContext());
                    });
                    syncSwitchesWithState();
                    renderReplacementItems();
                    updateDailyLimitUi(0);
                    updateWatchTimeUi();
                    Toast.makeText(this, "All local data cleared", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void showResetTodayDialog() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Reset Today's Count?")
                .setMessage("This will set today's Instagram Reels and YouTube Shorts counts back to 0.")
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton("Reset", (d, w) -> {
                    String today = AppDatabase.getTodayDateString();
                    prefsHelper.resetWatchSeconds(today);
                    prefsHelper.setLastNotifiedDate("");
                    prefsHelper.resetTodaySessionState(today, prefsHelper.getLogicalDayKey());
                    prefsHelper.bumpResetVersion();
                    FloatingOverlayService.hideLimitShield(this);
                    AppDatabase.databaseWriteExecutor.execute(() -> {
                        database.dailyCountDao().resetDate(today);
                        ScrollBuddyWidgetProvider.requestUpdate(getApplicationContext());
                    });
                    uiHandler.removeCallbacks(breakStatus);
                    uiHandler.post(breakStatus);
                    updateDailyLimitUi(0);
                    updateWatchTimeUi();
                    Toast.makeText(this, "Today's count, timer & snoozes reset", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void observeTodayCounts() {
        observedDate = AppDatabase.getTodayDateString();
        todayLiveData = database.dailyCountDao().getTodayCount(observedDate);
        todayLiveData.observe(this, todayCountObserver);
    }

    private void ensureTodayObserved() {
        String currentToday = AppDatabase.getTodayDateString();
        if (!currentToday.equals(observedDate)) {
            if (todayLiveData != null) {
                todayLiveData.removeObserver(todayCountObserver);
            }
            observeTodayCounts();
        }
    }

    private void updateDailyLimitUi(int totalCount) {
        int dailyLimit = prefsHelper.getDailyLimit();
        binding.tvLimitCheckpoint.setText(totalCount >= dailyLimit ? R.string.checkpoint_reached
                : totalCount >= dailyLimit * .8 ? R.string.checkpoint_near
                : totalCount >= dailyLimit * .5 ? R.string.checkpoint_half : R.string.checkpoint_start);
        GradualLimitPlan plan = prefsHelper.getGradualPlan();
        binding.btnGradualPlan.setText(plan == null ? R.string.gradual_setup : R.string.gradual_manage);
        binding.tvGradualStatus.setVisibility(plan == null ? View.GONE : View.VISIBLE);
        if (plan != null) {
            long today = LocalDate.now().toEpochDay();
            long next = plan.nextChangeDay(today);
            if (plan.isPaused()) {
                binding.tvGradualStatus.setText(getString(R.string.gradual_status_paused, dailyLimit, plan.target));
            } else if (next == Long.MAX_VALUE) {
                binding.tvGradualStatus.setText(getString(R.string.gradual_status_done, plan.target));
            } else {
                binding.tvGradualStatus.setText(getString(R.string.gradual_status_next, dailyLimit,
                        plan.limitOn(next), LocalDate.ofEpochDay(next).toString(), plan.target));
            }
        }
        binding.tvLimitProgress.setText(
                getString(R.string.limit_progress_format, totalCount, dailyLimit));

        binding.progressDailyLimit.setMax(Math.max(1, dailyLimit));
        binding.progressDailyLimit.setProgressCompat(Math.min(totalCount, dailyLimit), true);
        binding.progressHeroRing.setMax(Math.max(1, dailyLimit));
        binding.progressHeroRing.setProgressCompat(Math.min(totalCount, dailyLimit), true);

        float ratio = (float) totalCount / Math.max(1, dailyLimit);
        int ringColor = ratio >= 1.0f ? 0xFFFF8896
                : ratio >= 0.80f ? 0xFFFFC857
                : 0xFF4DE3B4;
        binding.progressHeroRing.setIndicatorColor(ringColor);
        int pct = Math.min(999, Math.round(ratio * 100f));
        binding.tvLimitPercent.setText(pct + "%");
        binding.cuteBotDashboard.setLimitProgress(ratio);
        binding.cuteBotCompanionStage.setLimitProgress(ratio);
        int hour = java.time.LocalTime.now().getHour();
        int energy = prefsHelper.getBotEnergy(AppDatabase.getTodayDateString());
        binding.tvBotEnergyPill.setText(getString(R.string.bot_energy_percent, energy));
        binding.tvBotEnergyPill.setTextColor(energy <= 40 ? 0xFFFCA5A5 : energy <= 70 ? 0xFFFDE68A : 0xFFA7F3D0);
        int expr = energy <= 40
                ? com.scrollbuddy.app.utils.MindfulLogic.EXPR_SLEEPY
                : com.scrollbuddy.app.utils.MindfulLogic.selectContextExpression(ratio, false, hour, currentStreakDays);
        binding.cuteBotDashboard.setExpression(expr);
        binding.cuteBotCompanionStage.setExpression(expr);
        binding.tvBotMood.setText(getBotMoodMessage(totalCount, ratio));

        boolean reached = totalCount >= dailyLimit;
        if (reached) {
            binding.tvLimitStatus.setText(R.string.limit_reached_label);
            int redColor = ContextCompat.getColor(this, R.color.status_red);
            binding.tvLimitStatus.setTextColor(redColor);
            binding.progressDailyLimit.setIndicatorColor(redColor);
        } else {
            int remaining = dailyLimit - totalCount;
            binding.tvLimitStatus.setText(getString(R.string.limit_remaining_format, remaining));
            int primaryColor = ContextCompat.getColor(this, R.color.md_theme_primary);
            binding.tvLimitStatus.setTextColor(primaryColor);
            binding.progressDailyLimit.setIndicatorColor(primaryColor);
        }
    }

    private void updateQuickFocusButton() {
        boolean active = prefsHelper != null && prefsHelper.isManualFocusModeActive();
        binding.btnQuickFocus.setText(active ? "Focus ON ✓" : "Focus Shield");
    }

    private void updateCompanionStageLabel() {
        String[] styleNames = {
                "Pearl", "Cozy Cat", "Neon Cyber", "Sleepy Cloud",
                "Sakura Bunny", "Matcha Frog", "Astro Fox", "Pixel Buddy",
                "Mochi", "Axolotl", "Mushroom Sprite"
        };
        int idx = prefsHelper != null ? prefsHelper.getBotStyle() : 0;
        String name = (idx >= 0 && idx < styleNames.length) ? styleNames[idx] : "Pearl";
        binding.tvCompanionStageLabel.setText(name + " · Tap to pet!");
    }

    private String getBotMoodMessage(int totalCount, float ratio) {
        if (totalCount == 0) {
            return "Ready to watch with you";
        } else if (ratio >= 1.0f) {
            return "Daily limit hit — time for a break";
        } else if (ratio >= 0.80f) {
            return "Almost at your daily limit";
        } else if (ratio >= 0.50f) {
            return "Past halfway — stay mindful!";
        } else {
            return "Cruising nicely · watching live";
        }
    }

    private void refreshPermissionChecklist() {
        boolean accessibilityEnabled = PermissionHelper.isAccessibilityServiceEnabled(this);
        boolean overlayEnabled = PermissionHelper.canDrawOverlays(this);
        boolean batteryIgnored = PermissionHelper.isIgnoringBatteryOptimizations(this);
        boolean notificationsEnabled = PermissionHelper.areNotificationsEnabled(this);

        updateStatusBadge(binding.tvStatusAccessibility, binding.btnPermAccessibility, accessibilityEnabled);
        updateStatusBadge(binding.tvStatusOverlay, binding.btnPermOverlay, overlayEnabled);
        updateStatusBadge(binding.tvStatusBattery, binding.btnPermBattery, batteryIgnored);
        updateStatusBadge(binding.tvStatusNotifications, binding.btnPermNotifications, notificationsEnabled);

        int readyCount = (accessibilityEnabled ? 1 : 0)
                + (overlayEnabled ? 1 : 0)
                + (batteryIgnored ? 1 : 0)
                + (notificationsEnabled ? 1 : 0);

        binding.tvSetupSummary.setText(getString(R.string.setup_progress_format, readyCount));
        if (readyCount == 4) {
            binding.tvSetupSummary.setBackgroundResource(R.drawable.bg_status_enabled);
            binding.tvSetupSummary.setTextColor(ContextCompat.getColor(this, R.color.status_green));
            if (!checklistManuallyToggled) {
                binding.layoutChecklistBody.setVisibility(View.GONE);
            }
        } else {
            binding.tvSetupSummary.setBackgroundResource(R.drawable.bg_status_action);
            binding.tvSetupSummary.setTextColor(ContextCompat.getColor(this, R.color.status_red));
            binding.layoutChecklistBody.setVisibility(View.VISIBLE);
        }
    }

    private void updateStatusBadge(TextView statusView, MaterialButton actionButton, boolean enabled) {
        if (enabled) {
            statusView.setText(R.string.status_enabled);
            statusView.setBackgroundResource(R.drawable.bg_status_enabled);
            statusView.setTextColor(ContextCompat.getColor(this, R.color.status_green));
            actionButton.setText(R.string.action_open);
        } else {
            statusView.setText(R.string.status_action_needed);
            statusView.setBackgroundResource(R.drawable.bg_status_action);
            statusView.setTextColor(ContextCompat.getColor(this, R.color.status_red));
            actionButton.setText(R.string.action_enable);
        }
    }

    private void refreshGoalUi() {
        updateDailyLimitUi(currentTotalCount);
        if (streakRecords != null) updateMindfulStreak(streakRecords);
        ScrollBuddyWidgetProvider.requestUpdate(getApplicationContext());
    }

    private static int readNumber(TextInputEditText field) {
        try {
            return field.getText() == null ? -1 : Integer.parseInt(field.getText().toString().trim());
        } catch (NumberFormatException ignored) { return -1; }
    }

    private void showGradualPlan() {
        GradualLimitPlan plan = prefsHelper.getGradualPlan();
        int current = prefsHelper.getDailyLimit();
        if (plan != null) {
            boolean complete = current == plan.target;
            MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.gradual_title)
                    .setMessage(binding.tvGradualStatus.getText())
                    .setNegativeButton(R.string.cancel, null)
                    .setNeutralButton(R.string.gradual_stop, (d, w) -> new MaterialAlertDialogBuilder(this)
                            .setTitle(R.string.gradual_stop)
                            .setMessage(getString(R.string.gradual_stop_message, prefsHelper.getDailyLimit()))
                            .setNegativeButton(R.string.cancel, null)
                            .setPositiveButton(R.string.gradual_stop, (confirm, which) -> {
                                prefsHelper.stopGradualPlan();
                                refreshGoalUi();
                            }).show());
            if (!complete) {
                builder.setPositiveButton(plan.isPaused() ? R.string.gradual_resume : R.string.gradual_pause,
                        (d, w) -> {
                            prefsHelper.setGradualPlanPaused(!plan.isPaused());
                            refreshGoalUi();
                        });
            }
            builder.show();
            return;
        }
        if (current <= 1) {
            Toast.makeText(this, R.string.gradual_invalid, Toast.LENGTH_LONG).show();
            return;
        }
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_gradual_limit, null);
        TextView intro = view.findViewById(R.id.tv_gradual_intro);
        TextView preview = view.findViewById(R.id.tv_gradual_preview);
        TextInputEditText target = view.findViewById(R.id.et_gradual_target);
        TextInputEditText step = view.findViewById(R.id.et_gradual_step);
        TextInputEditText interval = view.findViewById(R.id.et_gradual_interval);
        intro.setText(getString(R.string.gradual_intro, current));
        int defaultStep = Math.max(1, current / 10);
        target.setText(String.valueOf(Math.max(1, current - 3 * defaultStep)));
        step.setText(String.valueOf(defaultStep));
        interval.setText("1");
        Runnable updatePreview = () -> {
            int t = readNumber(target), s = readNumber(step), n = readNumber(interval);
            if (t < 1 || t >= current || s < 1 || s > 9999 || n < 1 || n > 30) {
                preview.setText(R.string.gradual_invalid);
            } else {
                preview.setText(getString(R.string.gradual_preview, Math.max(t, current - s), n, t));
            }
        };
        android.text.TextWatcher watcher = new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { updatePreview.run(); }
            @Override public void afterTextChanged(android.text.Editable s) { }
        };
        target.addTextChangedListener(watcher);
        step.addTextChangedListener(watcher);
        interval.addTextChangedListener(watcher);
        updatePreview.run();
        AlertDialog dialog = new MaterialAlertDialogBuilder(this).setTitle(R.string.gradual_title)
                .setView(view).setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.gradual_start, null).create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (prefsHelper.getDailyLimit() != current || !prefsHelper.startGradualPlan(
                    readNumber(target), readNumber(step), readNumber(interval))) {
                preview.setText(R.string.gradual_invalid);
                return;
            }
            dialog.dismiss();
            refreshGoalUi();
        }));
        dialog.show();
    }

    private void showEditLimitDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_edit_limit, null);
        TextInputLayout inputLayout = dialogView.findViewById(R.id.til_daily_limit);
        TextInputEditText editText = dialogView.findViewById(R.id.et_daily_limit);
        TextInputEditText etIgLimit = dialogView.findViewById(R.id.et_ig_limit);
        TextInputEditText etYtLimit = dialogView.findViewById(R.id.et_yt_limit);
        TextInputEditText etTimeLimit = dialogView.findViewById(R.id.et_time_limit_min);
        TextInputEditText etSnooze1 = dialogView.findViewById(R.id.et_snooze1_reels);
        TextInputEditText etSnooze2 = dialogView.findViewById(R.id.et_snooze2_reels);
        TextInputEditText etNightSnooze = dialogView.findViewById(R.id.et_night_snooze_reels);

        Chip chip25 = dialogView.findViewById(R.id.chip_preset_25);
        Chip chip50 = dialogView.findViewById(R.id.chip_preset_50);
        Chip chip75 = dialogView.findViewById(R.id.chip_preset_75);
        Chip chip100 = dialogView.findViewById(R.id.chip_preset_100);

        final int oldDaily = prefsHelper.getDailyLimit();
        final int oldIg = prefsHelper.getInstagramLimit();
        final int oldYt = prefsHelper.getYoutubeLimit();
        final int oldTime = prefsHelper.getDailyTimeLimitMinutes();

        editText.setText(String.valueOf(oldDaily));
        etIgLimit.setText(String.valueOf(oldIg));
        etYtLimit.setText(String.valueOf(oldYt));
        etTimeLimit.setText(String.valueOf(oldTime));
        etSnooze1.setText(String.valueOf(prefsHelper.getSnooze1Reels()));
        etSnooze2.setText(String.valueOf(prefsHelper.getSnooze2Reels()));
        etNightSnooze.setText(String.valueOf(prefsHelper.getNightSnoozeReels()));
        if (editText.getText() != null) {
            editText.setSelection(editText.getText().length());
        }

        View.OnClickListener presetListener = v -> {
            if (v instanceof Chip) {
                CharSequence text = ((Chip) v).getText();
                editText.setText(text);
                if (editText.getText() != null) {
                    editText.setSelection(editText.getText().length());
                }
                inputLayout.setError(null);
            }
        };
        chip25.setOnClickListener(presetListener);
        chip50.setOnClickListener(presetListener);
        chip75.setOnClickListener(presetListener);
        chip100.setOnClickListener(presetListener);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.edit_limit_dialog_title)
                .setView(dialogView)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String raw = editText.getText() != null ? editText.getText().toString().trim() : "";
            if (TextUtils.isEmpty(raw)) {
                inputLayout.setError(getString(R.string.edit_limit_invalid_error));
                return;
            }
            try {
                int newLimit = Integer.parseInt(raw);
                if (newLimit < 1 || newLimit > 9999) {
                    inputLayout.setError(getString(R.string.edit_limit_invalid_error));
                    return;
                }
                if (newLimit != oldDaily) prefsHelper.setDailyLimit(newLimit);
                int newIg = oldIg;
                int newYt = oldYt;
                int newTime = oldTime;
                try {
                    String igRaw = etIgLimit.getText() != null ? etIgLimit.getText().toString().trim() : "0";
                    String ytRaw = etYtLimit.getText() != null ? etYtLimit.getText().toString().trim() : "0";
                    String timeRaw = etTimeLimit.getText() != null ? etTimeLimit.getText().toString().trim() : "0";
                    newIg = igRaw.isEmpty() ? 0 : Math.max(0, Integer.parseInt(igRaw));
                    newYt = ytRaw.isEmpty() ? 0 : Math.max(0, Integer.parseInt(ytRaw));
                    newTime = timeRaw.isEmpty() ? 0 : Math.max(0, Integer.parseInt(timeRaw));
                    prefsHelper.setInstagramLimit(newIg);
                    prefsHelper.setYoutubeLimit(newYt);
                    prefsHelper.setDailyTimeLimitMinutes(newTime);
                } catch (NumberFormatException ignored) {
                }
                try {
                    String s1Raw = etSnooze1.getText() != null ? etSnooze1.getText().toString().trim() : "";
                    String s2Raw = etSnooze2.getText() != null ? etSnooze2.getText().toString().trim() : "";
                    String nsRaw = etNightSnooze.getText() != null ? etNightSnooze.getText().toString().trim() : "";
                    if (!s1Raw.isEmpty()) prefsHelper.setSnooze1Reels(Integer.parseInt(s1Raw));
                    if (!s2Raw.isEmpty()) prefsHelper.setSnooze2Reels(Integer.parseInt(s2Raw));
                    if (!nsRaw.isEmpty()) prefsHelper.setNightSnoozeReels(Integer.parseInt(nsRaw));
                } catch (NumberFormatException ignored) {
                }
                boolean increased = com.scrollbuddy.app.utils.MindfulLogic.wasAnyLimitIncreased(
                        oldDaily, newLimit, oldIg, newIg, oldYt, newYt, oldTime, newTime);
                if (increased) {
                    prefsHelper.resetSnoozeAndCooldownState(
                            AppDatabase.getTodayDateString(),
                            prefsHelper.getLogicalDayKey(),
                            prefsHelper.getCurrentNightWindowKey());
                    prefsHelper.bumpResetVersion();
                    FloatingOverlayService.hideLimitShield(this);
                    Toast.makeText(this, "Limit increased · snoozes & cooldown reset ✨", Toast.LENGTH_SHORT).show();
                } else if (currentTotalCount < newLimit) {
                    prefsHelper.setLastNotifiedDate("");
                    FloatingOverlayService.hideLimitShield(this);
                }
                refreshGoalUi();
                updateWatchTimeUi();
                dialog.dismiss();
            } catch (NumberFormatException e) {
                inputLayout.setError(getString(R.string.edit_limit_invalid_error));
            }
        }));

        dialog.show();
    }
}
