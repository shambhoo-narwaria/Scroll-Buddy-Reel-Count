package com.scrollbuddy.app.ui;

import android.content.Intent;
import android.app.Dialog;
import android.os.Bundle;
import android.content.SharedPreferences;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.scrollbuddy.app.data.AppDatabase;
import com.scrollbuddy.app.R;
import com.scrollbuddy.app.data.DailyCount;
import com.scrollbuddy.app.databinding.ActivityHistoryBinding;
import com.scrollbuddy.app.utils.MindfulLogic;
import com.scrollbuddy.app.utils.PrefsHelper;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.time.LocalDate;
import com.scrollbuddy.app.utils.ScrollInsights;
import com.scrollbuddy.app.utils.HistoryPatterns;
import com.scrollbuddy.app.widget.ScrollBuddyWidgetProvider;
import com.google.android.material.chip.ChipGroup;

public class HistoryActivity extends AppCompatActivity {

    private ActivityHistoryBinding binding;
    private HistoryAdapter adapter;
    private PrefsHelper prefsHelper;
    private List<DailyCount> latestDays = Collections.emptyList();
    private List<DailyCount> experimentDays = Collections.emptyList();
    private int chartDays = 7;
    private Dialog explorerDialog;
    private Interactive3DHistoryChartView expandedChart;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityHistoryBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        prefsHelper = new PrefsHelper(this);

        binding.toolbarHistory.setNavigationOnClickListener(v -> finish());
        binding.btnExportCsv.setOnClickListener(v -> exportHistoryCsv());

        adapter = new HistoryAdapter();
        binding.rvHistory.setLayoutManager(new LinearLayoutManager(this));
        binding.rvHistory.setAdapter(adapter);

        updatePeakHourLabel();
        binding.btnInsightMethod.setOnClickListener(v -> new android.app.AlertDialog.Builder(this)
                .setTitle("How insights work")
                .setMessage("We compare average scrolls on recorded days in the last 7 completed days with the previous 7. "
                        + "Change = (recent average − previous average) ÷ previous average × 100. "
                        + "Today and missing days are excluded. Each week needs 3 recorded days and a nonzero previous average.\n\n"
                        + "The suggested limit is 90% of the recent average, rounded down to at least 1. "
                        + "It is an optional starting point. Missing days may bias the averages.\n\n"
                        + "The typical day is the median. The middle half spans the 25th to 75th percentiles, "
                        + "using linear interpolation. Experiment results compare recorded full days with the baseline saved at setup. "
                        + "Watch time is based on detected sessions and may be incomplete.")
                .setPositiveButton("Done", null).show());
        binding.chartRange.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) return;
            chartDays = ids.get(0) == com.scrollbuddy.app.R.id.range_month ? 30
                    : ids.get(0) == com.scrollbuddy.app.R.id.range_fortnight ? 14 : 7;
            updateChart();
        });
        binding.weeklyBarChart.setOnDaySelectedListener((date, ig, yt) -> {
            int seconds = prefsHelper.getWatchSeconds(date.toString());
            binding.tvDayDetail.setText(date + " · IG " + ig + " · YT " + yt + " · "
                    + PrefsHelper.formatWatchDuration(seconds) + " · "
                    + (ig + yt < prefsHelper.getDailyLimit() ? "Under limit" : "Limit reached"));
            binding.tvDayDetail.setTextColor(androidx.core.content.ContextCompat.getColor(this,
                    ig + yt < prefsHelper.getDailyLimit() ? com.scrollbuddy.app.R.color.status_green : com.scrollbuddy.app.R.color.status_red));
        });

        binding.btnReset3dView.setOnClickListener(v -> binding.history3dChart.resetCameraAnimated());
        binding.btnExpand3dView.setOnClickListener(v -> openChartExplorer());
        binding.btnRotateLeft.setOnClickListener(v -> binding.history3dChart.rotateCamera(-0.25f));
        binding.btnRotateRight.setOnClickListener(v -> binding.history3dChart.rotateCamera(0.25f));
        binding.btnZoomOut.setOnClickListener(v -> binding.history3dChart.zoomCamera(0.85f));
        binding.btnZoomIn.setOnClickListener(v -> binding.history3dChart.zoomCamera(1.18f));
        binding.chart3dMode.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            int mode = id == com.scrollbuddy.app.R.id.mode_3d_hour_city
                    ? Interactive3DHistoryChartView.MODE_HOUR_CITY
                    : id == com.scrollbuddy.app.R.id.mode_3d_app_split
                    ? Interactive3DHistoryChartView.MODE_APP_SPLIT
                    : Interactive3DHistoryChartView.MODE_SKYLINE;
            binding.history3dChart.setMode(mode);
            binding.tv3dLegend.setText(mode == Interactive3DHistoryChartView.MODE_HOUR_CITY
                    ? "Mint · Morning   Purple · Afternoon   Amber · Evening   Red · Night"
                    : mode == Interactive3DHistoryChartView.MODE_APP_SPLIT
                    ? "Pink · Instagram   Red · YouTube"
                    : "Pink · Instagram   Red · YouTube   Dashed · Today's limit");
            binding.tv3dDetail.setText("Tap a tower for details · Drag to rotate · Pinch to zoom");
        });
        binding.history3dChart.setOnSelectionListener(new Interactive3DHistoryChartView.OnSelectionListener() {
            @Override public void onDaySelected(LocalDate date, int ig, int yt) {
                int seconds = prefsHelper.getWatchSeconds(date.toString());
                binding.tv3dDetail.setText(date + " · IG " + ig + " · YT " + yt
                        + " (" + (ig + yt) + " total · " + PrefsHelper.formatWatchDuration(seconds) + ")");
            }
            @Override public void onHourSelected(int hour24, int count) {
                binding.tv3dDetail.setText(formatHour(hour24) + "–" + formatHour((hour24 + 1) % 24)
                        + " · " + count + " scrolls recorded");
            }
        });
        binding.hourlyWaveChart.setOnHourTapListener((hour24, count) ->
                binding.tvHourlyDetail.setText(formatHour(hour24) + "–" + formatHour((hour24 + 1) % 24)
                        + " · " + count + " scrolls recorded"));

        if (savedInstanceState != null) {
            int savedRange = savedInstanceState.getInt("chart_days", 7);
            chartDays = savedRange == 30 || savedRange == 14 ? savedRange : 7;
            binding.chartRange.check(chartDays == 30 ? R.id.range_month
                    : chartDays == 14 ? R.id.range_fortnight : R.id.range_week);
            int savedMode = savedInstanceState.getInt("chart_mode", 0);
            binding.chart3dMode.check(savedMode == Interactive3DHistoryChartView.MODE_HOUR_CITY ? R.id.mode_3d_hour_city
                    : savedMode == Interactive3DHistoryChartView.MODE_APP_SPLIT ? R.id.mode_3d_app_split : R.id.mode_3d_skyline);
        }

        AppDatabase.getInstance(this)
                .dailyCountDao()
                .getHistoryForInsights()
                .observe(this, this::renderHistory);
        if (savedInstanceState != null && savedInstanceState.getBoolean("explorer_open")) {
            binding.getRoot().post(() -> { if (!isFinishing() && !isDestroyed()) openChartExplorer(); });
        }
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("explorer_open", explorerDialog != null && explorerDialog.isShowing());
        outState.putInt("chart_days", chartDays);
        outState.putInt("chart_mode", currentChartMode());
    }

    @Override protected void onDestroy() {
        if (explorerDialog != null) explorerDialog.dismiss();
        super.onDestroy();
    }

    @Override protected void onResume() {
        super.onResume();
        if (binding != null && prefsHelper != null && !latestDays.isEmpty()) {
            renderInsights(ScrollInsights.summarize(latestDays, LocalDate.now()));
            renderPatterns();
        }
    }

    private int currentChartMode() {
        int id = binding.chart3dMode.getCheckedChipId();
        return id == R.id.mode_3d_hour_city ? Interactive3DHistoryChartView.MODE_HOUR_CITY
                : id == R.id.mode_3d_app_split ? Interactive3DHistoryChartView.MODE_APP_SPLIT
                : Interactive3DHistoryChartView.MODE_SKYLINE;
    }

    private void openChartExplorer() {
        if (explorerDialog != null && explorerDialog.isShowing()) return;
        Dialog dialog = new Dialog(this, R.style.Theme_ScrollBuddy_ChartDialog);
        dialog.setContentView(R.layout.dialog_chart_explorer);
        Interactive3DHistoryChartView chart = dialog.findViewById(R.id.explorer_chart);
        explorerDialog = dialog;
        expandedChart = chart;
        dialog.setOnDismissListener(d -> { explorerDialog = null; expandedChart = null; });
        ChipGroup modes = dialog.findViewById(R.id.explorer_modes);
        ChipGroup ranges = dialog.findViewById(R.id.explorer_ranges);
        TextView legend = dialog.findViewById(R.id.explorer_legend);
        TextView detail = dialog.findViewById(R.id.explorer_detail);
        int mode = currentChartMode();
        modes.check(mode == Interactive3DHistoryChartView.MODE_HOUR_CITY ? R.id.explorer_hours
                : mode == Interactive3DHistoryChartView.MODE_APP_SPLIT ? R.id.explorer_split : R.id.explorer_skyline);
        ranges.check(chartDays == 30 ? R.id.explorer_month : chartDays == 14 ? R.id.explorer_fortnight : R.id.explorer_week);
        chart.setData(latestDays, prefsHelper.getHourlyScrollCounts(), prefsHelper.getDailyLimit(), chartDays);
        chart.setMode(mode);
        updateExplorerLabels(mode, ranges, legend, detail);
        modes.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            int next = id == R.id.explorer_hours ? Interactive3DHistoryChartView.MODE_HOUR_CITY
                    : id == R.id.explorer_split ? Interactive3DHistoryChartView.MODE_APP_SPLIT
                    : Interactive3DHistoryChartView.MODE_SKYLINE;
            chart.setMode(next);
            binding.chart3dMode.check(next == Interactive3DHistoryChartView.MODE_HOUR_CITY ? R.id.mode_3d_hour_city
                    : next == Interactive3DHistoryChartView.MODE_APP_SPLIT ? R.id.mode_3d_app_split : R.id.mode_3d_skyline);
            updateExplorerLabels(next, ranges, legend, detail);
        });
        ranges.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            binding.chartRange.check(id == R.id.explorer_month ? R.id.range_month
                    : id == R.id.explorer_fortnight ? R.id.range_fortnight : R.id.range_week);
            chart.setData(latestDays, prefsHelper.getHourlyScrollCounts(), prefsHelper.getDailyLimit(), chartDays);
            detail.setText("Tap a tower to see its values");
        });
        chart.setOnSelectionListener(new Interactive3DHistoryChartView.OnSelectionListener() {
            @Override public void onDaySelected(LocalDate date, int ig, int yt) {
                String text = date + " · Instagram " + ig + " · YouTube " + yt + " · Total " + (ig + yt);
                detail.setText(text);
                binding.tv3dDetail.setText(text);
            }
            @Override public void onHourSelected(int hour, int count) {
                String text = formatHour(hour) + "–" + formatHour((hour + 1) % 24) + " · " + count + " recorded scrolls";
                detail.setText(text);
                binding.tv3dDetail.setText(text);
            }
        });
        dialog.findViewById(R.id.close_explorer).setOnClickListener(v -> dialog.dismiss());
        dialog.findViewById(R.id.explorer_reset).setOnClickListener(v -> chart.resetCameraAnimated());
        dialog.findViewById(R.id.explorer_left).setOnClickListener(v -> chart.rotateCamera(-0.25f));
        dialog.findViewById(R.id.explorer_right).setOnClickListener(v -> chart.rotateCamera(0.25f));
        dialog.findViewById(R.id.explorer_minus).setOnClickListener(v -> chart.zoomCamera(0.85f));
        dialog.findViewById(R.id.explorer_plus).setOnClickListener(v -> chart.zoomCamera(1.18f));
        dialog.findViewById(R.id.explorer_previous).setOnClickListener(v -> chart.stepSelection(-1));
        dialog.findViewById(R.id.explorer_next).setOnClickListener(v -> chart.stepSelection(1));
        dialog.show();
        if (dialog.getWindow() != null) dialog.getWindow().setLayout(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private void updateExplorerLabels(int mode, ChipGroup ranges, TextView legend, TextView detail) {
        boolean hours = mode == Interactive3DHistoryChartView.MODE_HOUR_CITY;
        ranges.setVisibility(hours ? View.GONE : View.VISIBLE);
        legend.setText(hours ? "All-time hours · Mint morning · Purple afternoon · Amber evening · Red night"
                : mode == Interactive3DHistoryChartView.MODE_APP_SPLIT ? "Pink · Instagram   Red · YouTube"
                : "Pink · Instagram   Red · YouTube   Dashed · Today's limit");
        detail.setText("Drag to rotate · Pinch to zoom · Tap a tower for details");
    }

    private void renderHistory(List<DailyCount> days) {
        experimentDays = days != null ? days : Collections.emptyList();
        List<DailyCount> safeList = experimentDays.subList(0, Math.min(30, experimentDays.size()));
        latestDays = safeList;
        adapter.submitList(safeList);

        updateChart();
        LocalDate today = LocalDate.now();
        ScrollInsights.Summary insight = ScrollInsights.summarize(safeList, today);
        renderInsights(insight);
        renderPatterns();
        DailyCount best = null;
        for (DailyCount day : safeList) {
            if (day.date.compareTo(today.toString()) >= 0) continue;
            if (best == null || day.getTotalCount() < best.getTotalCount()) best = day;
        }
        int shown = prefsHelper.getInterventionsShown();
        int sustained = prefsHelper.getHonestMindfulExits();
        int watchedToday = prefsHelper.getWatchedClipsToday(AppDatabase.getTodayDateString());
        String efficacy = shown > 0
                ? String.format(Locale.getDefault(), "\nExits %d/%d (%d%%) · Watched≥1.5s today: %d",
                        sustained, shown, Math.min(100, Math.round(sustained * 100f / shown)), watchedToday)
                : (watchedToday > 0 ? "\nWatched≥1.5s today: " + watchedToday : "");
        binding.tvInsights.setText(String.format(Locale.getDefault(),
                "Completed days\n7d: %d recorded\nPrior 7d: %d recorded%s",
                insight.recentDays, insight.priorDays, efficacy));
        binding.tvKpiBest.setText("Lowest completed day\n" + (best == null ? "—" : best.date));
        int peak = prefsHelper.getPeakScrollHour();
        binding.tvKpiPeak.setText("All-time peak hour\n" + (peak < 0 ? "—" : formatHour(peak)));

        int totalReels = 0;
        int totalShorts = 0;
        for (DailyCount day : safeList) {
            totalReels += day.instagramCount;
            totalShorts += day.youtubeCount;
        }
        int combined = totalReels + totalShorts;

        binding.tvSummaryReels.setText(String.valueOf(totalReels));
        binding.tvSummaryShorts.setText(String.valueOf(totalShorts));
        binding.tvSummaryTotal.setText(String.valueOf(combined));

        int secondsToday = prefsHelper.getWatchSeconds(today.toString());
        binding.tvTimeSaved.setText("Today: " + PrefsHelper.formatWatchDuration(secondsToday) + " tracked");
        java.util.List<Integer> recent7Counts = new java.util.ArrayList<>();
        for (DailyCount day : safeList) {
            if (day.date.compareTo(today.toString()) >= 0) continue;
            recent7Counts.add(day.getTotalCount());
            if (recent7Counts.size() >= 7) break;
        }
        int rollingMedian7 = MindfulLogic.medianInt(recent7Counts);
        binding.tvKpiSaved.setText(recent7Counts.isEmpty() ? "7d rolling median\nNo completed days"
                : String.format(Locale.getDefault(), "7d rolling median\n%d/day (avg %.1f)",
                        rollingMedian7, insight.recentAverage));

        // Update 24-hour wave, platform donut, trigger breakdown, and honest local efficacy metrics
        int[] hourly = prefsHelper.getHourlyScrollCounts();
        binding.hourlyWaveChart.setHourlyData(hourly);
        binding.platformDonutChart.setSplit(totalReels, totalShorts);
        int igPct = combined > 0 ? Math.round((totalReels * 100f) / combined) : 0;
        int ytPct = combined > 0 ? (100 - igPct) : 0;
        binding.tvDonutBreakdown.setText(String.format(Locale.getDefault(),
                "IG %d%% (%d) · YT %d%% (%d)", igPct, totalReels, ytPct, totalShorts));

        int[] triggers = prefsHelper.getSnoozeReasonCounts();
        int triggerTotal = triggers[0] + triggers[1] + triggers[2] + triggers[3];
        if (triggerTotal > 0) {
            binding.tvTriggerBreakdown.setText(String.format(Locale.getDefault(),
                    "Triggers: Bored %d · Stressed %d · Specific %d · Habit %d",
                    triggers[0], triggers[1], triggers[2], triggers[3]));
        } else {
            binding.tvTriggerBreakdown.setText("No snooze triggers logged yet");
        }

        int nightClips = hourly[22] + hourly[23] + hourly[0] + hourly[1] + hourly[2] + hourly[3];
        int hourlyTotal = 0;
        for (int c : hourly) hourlyTotal += c;
        int nightSharePct = hourlyTotal > 0 ? Math.round((nightClips * 100f) / hourlyTotal) : 0;
        int repImps = prefsHelper.getReplacementImpressions();
        int repTaps = prefsHelper.getReplacementTaps();
        int repSustained = prefsHelper.getReplacementSustainedExits();
        String repTelemetry = "";
        if (repImps > 0) {
            int ctrPct = Math.min(100, Math.round((repTaps * 100f) / repImps));
            repTelemetry = repTaps > 0
                    ? String.format(Locale.getDefault(), " · Swap CTR %d%% · Recovery %d%%",
                            ctrPct, Math.min(100, Math.round((repSustained * 100f) / repTaps)))
                    : String.format(Locale.getDefault(), " · Swap CTR %d%%", ctrPct);
        }
        String nightTelemetry = hourlyTotal > 0
                ? String.format(Locale.getDefault(), "\nLate-night (22–04h): %d%%", nightSharePct)
                        + (nightSharePct > 25
                                ? " · Night sub-cap: " + MindfulLogic.lateNightSubBudget(prefsHelper.getDailyLimit())
                                : "")
                : "";
        binding.tvEfficacySummary.setText(String.format(Locale.getDefault(),
                "Breaks: %d · Honest exits: %d · Challenges: %d/%d%s%s",
                prefsHelper.getCompletedMindfulBreaks(),
                prefsHelper.getHonestMindfulExits(),
                prefsHelper.getChallengesCompleted(),
                prefsHelper.getChallengesStarted(),
                repTelemetry,
                nightTelemetry));

        boolean isEmpty = safeList.isEmpty();
        binding.layoutEmptyHistory.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        binding.rvHistory.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
    }

    private void renderInsights(ScrollInsights.Summary insight) {
        double change = insight.changePercent();
        binding.tvInsightChange.setText(insight.hasComparison()
                ? (Math.abs(change) < 0.05 ? "Steady vs previous week"
                : String.format(Locale.getDefault(), "%s %.1f%% vs previous week",
                        change < 0 ? "Down" : "Up", Math.abs(change)))
                : "Building your baseline");
        binding.tvInsightBasis.setText(insight.hasComparison()
                ? String.format(Locale.getDefault(), "Last 7 completed days: %.1f/day (%d recorded). Previous 7: %.1f/day (%d recorded).",
                        insight.recentAverage, insight.recentDays, insight.priorAverage, insight.priorDays)
                : "A comparison needs at least 3 recorded days in each week. Today and missing days are excluded.");
        binding.layoutInsightComparison.setVisibility(insight.hasComparison() ? View.VISIBLE : View.GONE);
        if (insight.hasComparison()) {
            double scale = Math.max(insight.recentAverage, insight.priorAverage);
            binding.barInsightPrior.setProgress((int) Math.round(1000 * insight.priorAverage / scale));
            binding.barInsightRecent.setProgress((int) Math.round(1000 * insight.recentAverage / scale));
        }
        int suggested = insight.suggestedLimit;
        int current = prefsHelper.getDailyLimit();
        int todayCount = 0;
        String today = LocalDate.now().toString();
        for (DailyCount day : latestDays) {
            if (today.equals(day.date)) { todayCount = Math.max(0, day.getTotalCount()); break; }
        }
        binding.tvInsightToday.setText("Today · " + todayCount + " / " + current + " scrolls");
        binding.barInsightToday.setProgress((int) Math.min(1000, 1000.0 * todayCount / Math.max(1, current)));
        boolean offer = suggested > 0 && suggested < current && prefsHelper.getGradualPlan() == null;
        String action = offer
                ? "Try a daily limit of " + suggested + " scrolls. This is about 10% below your recent average, rounded down. Take a short break when you reach it."
                : prefsHelper.getGradualPlan() != null ? "Your gradual goal is active. Manage it from the dashboard when you want to change the pace."
                : suggested > 0 ? "Your current limit of " + current + " is already at or below the suggested step. Keep practicing a short break when you reach it."
                : "For now, notice when you open Reels or Shorts out of habit. Try taking a short break before continuing.";
        binding.tvInsightAction.setText(action);
        int[] reasons = prefsHelper.getSnoozeReasonCounts();
        int top = -1, total = 0, max = 0;
        boolean tied = false;
        for (int i = 0; i < reasons.length; i++) {
            total += reasons[i];
            if (reasons[i] > max) { max = reasons[i]; top = i; tied = false; }
            else if (reasons[i] == max && max > 0) tied = true;
        }
        String[] plans = {
                "If you feel bored, try a two-minute walk.",
                "If you feel stressed, take three slow breaths before opening a feed.",
                "If you open a feed for something specific, finish that task and close it.",
                "If you reach for the feed out of habit, put the phone down for a minute."
        };
        String[] labels = {"boredom", "stress", "a specific task", "habit"};
        binding.tvInsightTiming.setText(total >= 3 && max >= 2 && !tied && top >= 0
                ? "Most logged snooze reason: " + labels[top] + " (" + max + "/" + total + "). " + plans[top]
                : "Try an if–then plan when you notice an urge to scroll. You can log a snooze reason to personalize this suggestion.");
        binding.btnInsightGoal.setVisibility(offer ? View.VISIBLE : View.GONE);
        if (offer) {
            binding.btnInsightGoal.setText("Set limit to " + suggested);
            binding.btnInsightGoal.setOnClickListener(v -> new android.app.AlertDialog.Builder(this)
                    .setTitle("Update daily limit?")
                    .setMessage("Set your combined daily limit to " + suggested + " scrolls starting now? Your separate app limits stay unchanged.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Set limit", (dialog, which) -> {
                        // Suggestions only lower the current limit, so no cooldown reset is needed.
                        if (prefsHelper.getGradualPlan() == null && suggested < prefsHelper.getDailyLimit()) {
                            prefsHelper.setDailyLimit(suggested);
                            ScrollBuddyWidgetProvider.requestUpdate(getApplicationContext());
                        }
                        renderInsights(ScrollInsights.summarize(latestDays, LocalDate.now()));
                        renderPatterns();
                        updateChart();
                    }).show());
        }
    }

    private SharedPreferences experimentPrefs() {
        return getSharedPreferences("history_experiment", MODE_PRIVATE);
    }

    private void renderPatterns() {
        LocalDate today = LocalDate.now();
        int limit = prefsHelper.getDailyLimit();
        HistoryPatterns.Pattern p = HistoryPatterns.recent(latestDays, today, limit, prefsHelper::getWatchSeconds);
        binding.historyPatterns.tvPatternTypical.setText(p.days < 3
                ? "Typical day · Need 3 recorded completed days to show a range."
                : String.format(Locale.getDefault(), "Typical day · %.1f scrolls median. Middle half of days: %.1f–%.1f.",
                        p.median, p.lowerQuartile, p.upperQuartile));
        binding.historyPatterns.tvPatternLimit.setText(p.days == 0 ? "Daily limit · No completed days recorded."
                : String.format(Locale.getDefault(), "Daily limit · %d of %d recorded days below your current limit of %d.",
                        p.belowLimit, p.days, limit));
        int total = p.instagram + p.youtube;
        if (total == 0) {
            binding.historyPatterns.tvPatternPlatform.setText("Platform mix · No scrolls in this period.");
        } else {
            boolean ig = p.instagram >= p.youtube;
            int leading = ig ? p.instagram : p.youtube;
            binding.historyPatterns.tvPatternPlatform.setText(String.format(Locale.getDefault(),
                    "Platform mix · Instagram %d, YouTube %d. %s accounts for %.0f%% of recorded scrolls.",
                    p.instagram, p.youtube, p.instagram == p.youtube ? "Each platform" : ig ? "Instagram" : "YouTube",
                    100.0 * leading / total));
        }
        binding.historyPatterns.tvPatternTime.setText(p.timedDays == 0 ? "Tracked time · No watch duration recorded for these days."
                : "Tracked time · " + PrefsHelper.formatWatchDuration((int) Math.min(Integer.MAX_VALUE, p.watchSeconds))
                + " across " + p.timedDays + " of " + p.days + " recorded days. Duration depends on detection.");
        HistoryPatterns.WeekPattern week = HistoryPatterns.weekdays(experimentDays, today);
        binding.historyPatterns.tvPatternWeekdays.setText(week.comparable()
                ? String.format(Locale.getDefault(), "Week rhythm · Last 28 days: weekdays %.1f/day (%d days), weekends %.1f/day (%d days).",
                        week.weekdayAverage, week.weekdayDays, week.weekendAverage, week.weekendDays)
                : "Week rhythm · Need 3 recorded weekdays and 3 weekend days in the last 28 days to compare.");
        if (week.comparable() && Math.abs(week.weekdayAverage - week.weekendAverage) >= 1) {
            binding.historyPatterns.tvPatternWeekdays.append(" Consider planning a pause on "
                    + (week.weekendAverage > week.weekdayAverage ? "weekends" : "weekdays") + ".");
        }

        SharedPreferences saved = experimentPrefs();
        LocalDate start = null;
        try { start = LocalDate.parse(saved.getString("start", "")); }
        catch (java.time.format.DateTimeParseException ignored) { }
        if (start == null) {
            binding.historyPatterns.tvExperimentStatus.setText(p.days < 3
                    ? "Record at least 3 completed days to establish a baseline for a personal trial."
                    : "Try a daily target for 7 days, then compare your recorded average with your baseline. Your app limit stays unchanged.");
            binding.historyPatterns.btnExperiment.setText("Plan an experiment");
            binding.historyPatterns.btnExperiment.setEnabled(p.days >= 3);
            binding.historyPatterns.btnExperiment.setOnClickListener(v -> showExperimentPlan(p, limit));
            return;
        }
        int target = saved.getInt("target", 1);
        int baselineDays = saved.getInt("baseline_days", 0);
        double baseline = Double.longBitsToDouble(saved.getLong("baseline", 0L));
        HistoryPatterns.ExperimentResult result = HistoryPatterns.experiment(experimentDays, start, today, target);
        String plan = saved.getString("plan", "");
        String progress = String.format(Locale.getDefault(), "Target ≤%d/day · %s to %s\nBaseline %.1f/day (%d days).\n%s",
                target, start, start.plusDays(6), baseline, baselineDays, plan);
        progress += String.format(Locale.getDefault(), "\nAt target for 7 days: at most %d scrolls. Baseline pace: %.0f over 7 days.",
                7L * target, 7 * baseline);
        if (today.isBefore(start)) {
            progress += "\nStarts tomorrow.";
        } else {
            progress += String.format(Locale.getDefault(), "\n%d/7 full days elapsed · %d recorded.",
                    result.elapsedDays, result.recordedDays);
            if (result.recordedDays > 0) progress += String.format(Locale.getDefault(),
                    "\n%.1f/day · %d/%d recorded days at or below target.",
                    result.average, result.atOrBelowTarget, result.recordedDays);
            if (result.recordedDays >= 3 && baselineDays >= 3) {
                double difference = result.average - baseline;
                progress += String.format(Locale.getDefault(), "\n%s %.1f scrolls/day vs baseline. This comparison cannot establish cause.",
                        difference < 0 ? "Lower by" : difference > 0 ? "Higher by" : "Difference", Math.abs(difference));
            } else progress += "\nMore recorded days are needed for a comparison.";
            if (result.finished) progress += "\nExperiment complete.";
        }
        binding.historyPatterns.tvExperimentStatus.setText(progress);
        binding.historyPatterns.btnExperiment.setEnabled(true);
        binding.historyPatterns.btnExperiment.setText(result.finished ? "Start a new experiment" : "Manage experiment");
        binding.historyPatterns.btnExperiment.setOnClickListener(v -> {
            if (result.finished) {
                if (p.days >= 3) showExperimentPlan(p, limit);
                else Toast.makeText(this, "Record 3 recent days before starting another trial.", Toast.LENGTH_SHORT).show();
            } else new android.app.AlertDialog.Builder(this).setTitle("Manage experiment")
                    .setMessage("End this experiment? Your scroll history and daily limit will stay unchanged.")
                    .setNegativeButton("Keep", null).setPositiveButton("End experiment", (d, w) -> {
                        experimentPrefs().edit().clear().apply();
                        renderPatterns();
                    }).show();
        });
    }

    private void showExperimentPlan(HistoryPatterns.Pattern baseline, int limit) {
        LinearLayout fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        fields.setPadding(pad, 0, pad, 0);
        EditText target = new EditText(this);
        target.setInputType(InputType.TYPE_CLASS_NUMBER);
        target.setHint("Daily scroll target");
        target.setText(String.valueOf(Math.max(1, Math.min(limit, (int) Math.floor(baseline.average * .9)))));
        fields.addView(target);
        EditText plan = new EditText(this);
        plan.setHint("Your if–then plan");
        plan.setText("If I open a feed out of habit, then I will pause for one minute.");
        fields.addView(plan);
        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(this)
                .setTitle("Plan a 7-day experiment")
                .setMessage("Choose a target and a response to an urge. The trial starts tomorrow. Your daily limit stays unchanged.")
                .setView(fields).setNegativeButton("Cancel", null).setPositiveButton("Start", null).create();
        dialog.setOnShowListener(d -> dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            int value;
            try { value = Integer.parseInt(target.getText().toString().trim()); }
            catch (NumberFormatException e) { target.setError("Enter a whole number"); return; }
            String intention = plan.getText().toString().trim();
            if (value < 1 || value > 100000) { target.setError("Enter a target from 1 to 100000"); return; }
            if (intention.isEmpty()) { plan.setError("Add an if–then plan"); return; }
            experimentPrefs().edit().putString("start", LocalDate.now().plusDays(1).toString())
                    .putInt("target", value).putString("plan", intention).putInt("baseline_days", baseline.days)
                    .putLong("baseline", Double.doubleToLongBits(baseline.average)).apply();
            dialog.dismiss();
            renderPatterns();
        }));
        dialog.show();
    }

    private void updateChart() {
        int limit = prefsHelper.getDailyLimit();
        binding.weeklyBarChart.setRange(chartDays);
        binding.weeklyBarChart.setData(latestDays, limit);
        binding.history3dChart.setData(latestDays, prefsHelper.getHourlyScrollCounts(), limit, chartDays);
        if (expandedChart != null) {
            expandedChart.setData(latestDays, prefsHelper.getHourlyScrollCounts(), limit, chartDays);
        }
        float density = getResources().getDisplayMetrics().density;
        int viewport = Math.max(1, getResources().getDisplayMetrics().widthPixels - Math.round(64 * density));
        android.view.ViewGroup.LayoutParams lp = binding.weeklyBarChart.getLayoutParams();
        lp.width = Math.max(viewport, Math.round((32 + 30 * chartDays + 8) * density));
        binding.weeklyBarChart.setLayoutParams(lp);
        binding.chartScroll.post(() -> binding.chartScroll.fullScroll(View.FOCUS_RIGHT));
    }

    private void updatePeakHourLabel() {
        int peakHour = prefsHelper.getPeakScrollHour();
        if (peakHour < 0) {
            binding.tvPeakHour.setText("Peak: --");
            return;
        }
        int nextHour = (peakHour + 1) % 24;
        binding.tvPeakHour.setText("Peak: " + formatHour(peakHour) + "–" + formatHour(nextHour));
    }

    private String formatHour(int hour24) {
        int h = hour24 % 12;
        if (h == 0) {
            h = 12;
        }
        String amPm = hour24 < 12 ? "AM" : "PM";
        return h + amPm;
    }

    private void exportHistoryCsv() {
        if (latestDays.isEmpty()) {
            Toast.makeText(this, "No scroll history to export yet.", Toast.LENGTH_SHORT).show();
            return;
        }
        StringBuilder csv = new StringBuilder();
        csv.append("Date,Instagram Reels,YouTube Shorts,Total\n");
        for (DailyCount day : latestDays) {
            csv.append(day.date)
                    .append(',')
                    .append(day.instagramCount)
                    .append(',')
                    .append(day.youtubeCount)
                    .append(',')
                    .append(day.getTotalCount())
                    .append('\n');
        }

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, "SCROLLBUDDY Scroll History (CSV)");
        shareIntent.putExtra(Intent.EXTRA_TEXT, csv.toString());
        startActivity(Intent.createChooser(shareIntent, "Export SCROLLBUDDY CSV"));
    }
}
