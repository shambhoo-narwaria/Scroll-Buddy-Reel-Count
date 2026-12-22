package com.scrollbuddy.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.scrollbuddy.app.data.AppDatabase;
import com.scrollbuddy.app.data.DailyCount;
import com.scrollbuddy.app.databinding.ActivityHistoryBinding;
import com.scrollbuddy.app.utils.PrefsHelper;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.time.LocalDate;
import com.scrollbuddy.app.utils.MindfulLogic;

public class HistoryActivity extends AppCompatActivity {

    private ActivityHistoryBinding binding;
    private HistoryAdapter adapter;
    private PrefsHelper prefsHelper;
    private List<DailyCount> latestDays = Collections.emptyList();
    private int chartDays = 7;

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

        AppDatabase.getInstance(this)
                .dailyCountDao()
                .getLast30Days()
                .observe(this, this::renderHistory);
    }

    private void renderHistory(List<DailyCount> days) {
        List<DailyCount> safeList = days != null ? days : Collections.emptyList();
        latestDays = safeList;
        adapter.submitList(safeList);

        int limit = prefsHelper.getDailyLimit();
        updateChart();
        LocalDate today = LocalDate.now();
        double week = MindfulLogic.average(safeList, today, 0, 7);
        double prior = MindfulLogic.average(safeList, today, 7, 7);
        double fortnight = MindfulLogic.average(safeList, today, 0, 14);
        double month = MindfulLogic.average(safeList, today, 0, 30);
        DailyCount best = null;
        for (DailyCount day : safeList) {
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
                "Daily average\n7d %.1f · 14d %.1f · 30d %.1f\n%s%s", week, fortnight, month,
                prior == 0 ? "No prior-week baseline" : String.format(Locale.getDefault(), "%+.0f%% vs prior week", (week-prior)*100/prior),
                efficacy));
        binding.tvKpiBest.setText("Best recorded day\n" + (best == null ? "—" : best.date));
        int peak = prefsHelper.getPeakScrollHour();
        binding.tvKpiPeak.setText("Peak hour\n" + (peak < 0 ? "—" : formatHour(peak)));

        int totalReels = 0;
        int totalShorts = 0;
        int scrollsSaved = 0;
        for (DailyCount day : safeList) {
            totalReels += day.instagramCount;
            totalShorts += day.youtubeCount;
            int dayTotal = day.getTotalCount();
            if (dayTotal < limit) {
                scrollsSaved += (limit - dayTotal);
            }
        }
        int combined = totalReels + totalShorts;

        binding.tvSummaryReels.setText(String.valueOf(totalReels));
        binding.tvSummaryShorts.setText(String.valueOf(totalShorts));
        binding.tvSummaryTotal.setText(String.valueOf(combined));

        // Estimate ~25 seconds saved per scroll stayed under daily limit
        int minutesSaved = Math.round((scrollsSaved * 25f) / 60f);
        binding.tvTimeSaved.setText(String.format(Locale.getDefault(), "Saved: ~%d min", minutesSaved));
        binding.tvKpiSaved.setText("Estimated time saved\n~" + minutesSaved + " min");

        boolean isEmpty = safeList.isEmpty();
        binding.layoutEmptyHistory.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        binding.rvHistory.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
    }

    private void updateChart() {
        binding.weeklyBarChart.setRange(chartDays);
        binding.weeklyBarChart.setData(latestDays, prefsHelper.getDailyLimit());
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
