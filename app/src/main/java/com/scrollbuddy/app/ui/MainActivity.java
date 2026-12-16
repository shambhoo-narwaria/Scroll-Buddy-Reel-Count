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
    private boolean isUpdatingSwitches = false;
    private boolean askedNotificationOnce = false;
    private boolean checklistManuallyToggled = false;

    private final Observer<DailyCount> todayCountObserver = dailyCount -> {
        int ig = dailyCount != null ? dailyCount.instagramCount : 0;
        int yt = dailyCount != null ? dailyCount.youtubeCount : 0;
        int total = ig + yt;
        currentTotalCount = total;

        binding.tvInstagramCount.setText(String.valueOf(ig));
        binding.tvYoutubeCount.setText(String.valueOf(yt));
        binding.tvTotalCount.setText(String.valueOf(total));

        int igPct = total > 0 ? Math.round((ig * 100f) / total) : 0;
        int ytPct = total > 0 ? (100 - igPct) : 0;
        binding.tvInstagramShare.setText(igPct + "%");
        binding.tvYoutubeShare.setText(ytPct + "%");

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
        observeTodayCounts();
        observeStreak();

        binding.cuteBotDashboard.setOnClickListener(v -> binding.cuteBotDashboard.reactToTap());

        binding.layoutChecklistHeader.setOnClickListener(v -> {
            checklistManuallyToggled = true;
            boolean currentlyVisible = binding.layoutChecklistBody.getVisibility() == View.VISIBLE;
            binding.layoutChecklistBody.setVisibility(currentlyVisible ? View.GONE : View.VISIBLE);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        setupDateHeader();
        ensureTodayObserved();
        refreshPermissionChecklist();
        syncSwitchesWithState();
        updateDailyLimitUi(currentTotalCount);
        updateWatchTimeUi();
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
        binding.btnPermAccessibility.setOnClickListener(v ->
                PermissionHelper.openAccessibilitySettings(this));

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

    private void setupControls() {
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
            FloatingOverlayService.refreshStyle(this);
        });

        binding.switchDebugMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isUpdatingSwitches) {
                return;
            }
            prefsHelper.setDebugModeEnabled(isChecked);
        });

        binding.switchPillOnlyShort.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isUpdatingSwitches) {
                return;
            }
            prefsHelper.setPillOnlyInShortForm(isChecked);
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
        });

        binding.switchHaptics.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isUpdatingSwitches) {
                return;
            }
            prefsHelper.setHapticsEnabled(isChecked);
        });

        binding.btnCustomAlternative.setOnClickListener(v -> showCustomAlternativeDialog());
        binding.btnResetToday.setOnClickListener(v -> showResetTodayDialog());

        binding.btnViewHistory.setOnClickListener(v ->
                startActivity(new Intent(this, HistoryActivity.class)));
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
        binding.switchPillOnlyShort.setChecked(prefsHelper.isPillOnlyInShortForm());
        binding.switchStrictMode.setChecked(prefsHelper.isStrictModeEnabled());
        binding.switchBedtimeShield.setChecked(prefsHelper.isBedtimeScheduleEnabled());
        binding.switchHaptics.setChecked(prefsHelper.isHapticsEnabled());

        int style = prefsHelper.getBotStyle();
        binding.cuteBotDashboard.setBotStyle(style);
        if (style == PrefsHelper.BOT_STYLE_CAT) {
            binding.chipGroupBotStyle.check(R.id.chip_style_cat);
        } else if (style == PrefsHelper.BOT_STYLE_CYBER) {
            binding.chipGroupBotStyle.check(R.id.chip_style_cyber);
        } else if (style == PrefsHelper.BOT_STYLE_CLOUD) {
            binding.chipGroupBotStyle.check(R.id.chip_style_cloud);
        } else {
            binding.chipGroupBotStyle.check(R.id.chip_style_pearl);
        }
        isUpdatingSwitches = false;
    }

    private void observeStreak() {
        database.dailyCountDao().getLast30Days().observe(this, this::updateMindfulStreak);
    }

    private void updateMindfulStreak(List<DailyCount> records) {
        int limit = prefsHelper.getDailyLimit();
        Map<String, Integer> totals = new HashMap<>();
        if (records != null) {
            for (DailyCount dc : records) {
                totals.put(dc.date, dc.getTotalCount());
            }
        }
        int streak = 0;
        LocalDate cursor = LocalDate.now();
        for (int i = 0; i < 30; i++) {
            String iso = cursor.format(DateTimeFormatter.ISO_LOCAL_DATE);
            int total = totals.containsKey(iso) ? totals.get(iso) : 0;
            if (total <= limit) {
                streak++;
                cursor = cursor.minusDays(1);
            } else {
                break;
            }
        }
        binding.tvMindfulStreak.setText(streak + "d streak");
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

    private void showResetTodayDialog() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Reset Today's Count?")
                .setMessage("This will set today's Instagram Reels and YouTube Shorts counts back to 0.")
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton("Reset", (d, w) -> {
                    String today = AppDatabase.getTodayDateString();
                    prefsHelper.resetWatchSeconds(today);
                    prefsHelper.setLastNotifiedDate("");
                    prefsHelper.setLimitShieldSnoozeUntil(0L);
                    prefsHelper.bumpResetVersion();
                    FloatingOverlayService.hideLimitShield(this);
                    AppDatabase.databaseWriteExecutor.execute(() -> {
                        database.dailyCountDao().resetDate(today);
                        ScrollBuddyWidgetProvider.requestUpdate(getApplicationContext());
                    });
                    updateWatchTimeUi();
                    Toast.makeText(this, "Today's count & watch time reset to 0", Toast.LENGTH_SHORT).show();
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
        binding.tvLimitProgress.setText(
                getString(R.string.limit_progress_format, totalCount, dailyLimit));

        binding.progressDailyLimit.setMax(Math.max(1, dailyLimit));
        binding.progressDailyLimit.setProgressCompat(Math.min(totalCount, dailyLimit), true);

        float ratio = (float) totalCount / Math.max(1, dailyLimit);
        int pct = Math.min(999, Math.round(ratio * 100f));
        binding.tvLimitPercent.setText(pct + "%");
        binding.cuteBotDashboard.setLimitProgress(ratio);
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

    private void showEditLimitDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_edit_limit, null);
        TextInputLayout inputLayout = dialogView.findViewById(R.id.til_daily_limit);
        TextInputEditText editText = dialogView.findViewById(R.id.et_daily_limit);
        TextInputEditText etIgLimit = dialogView.findViewById(R.id.et_ig_limit);
        TextInputEditText etYtLimit = dialogView.findViewById(R.id.et_yt_limit);
        TextInputEditText etTimeLimit = dialogView.findViewById(R.id.et_time_limit_min);

        Chip chip25 = dialogView.findViewById(R.id.chip_preset_25);
        Chip chip50 = dialogView.findViewById(R.id.chip_preset_50);
        Chip chip75 = dialogView.findViewById(R.id.chip_preset_75);
        Chip chip100 = dialogView.findViewById(R.id.chip_preset_100);

        int currentLimit = prefsHelper.getDailyLimit();
        editText.setText(String.valueOf(currentLimit));
        etIgLimit.setText(String.valueOf(prefsHelper.getInstagramLimit()));
        etYtLimit.setText(String.valueOf(prefsHelper.getYoutubeLimit()));
        etTimeLimit.setText(String.valueOf(prefsHelper.getDailyTimeLimitMinutes()));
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
                prefsHelper.setDailyLimit(newLimit);
                try {
                    String igRaw = etIgLimit.getText() != null ? etIgLimit.getText().toString().trim() : "0";
                    String ytRaw = etYtLimit.getText() != null ? etYtLimit.getText().toString().trim() : "0";
                    String timeRaw = etTimeLimit.getText() != null ? etTimeLimit.getText().toString().trim() : "0";
                    prefsHelper.setInstagramLimit(igRaw.isEmpty() ? 0 : Integer.parseInt(igRaw));
                    prefsHelper.setYoutubeLimit(ytRaw.isEmpty() ? 0 : Integer.parseInt(ytRaw));
                    prefsHelper.setDailyTimeLimitMinutes(timeRaw.isEmpty() ? 0 : Integer.parseInt(timeRaw));
                } catch (NumberFormatException ignored) {
                }
                if (currentTotalCount < newLimit) {
                    prefsHelper.setLastNotifiedDate("");
                }
                updateDailyLimitUi(currentTotalCount);
                updateWatchTimeUi();
                ScrollBuddyWidgetProvider.requestUpdate(getApplicationContext());
                dialog.dismiss();
            } catch (NumberFormatException e) {
                inputLayout.setError(getString(R.string.edit_limit_invalid_error));
            }
        }));

        dialog.show();
    }
}
