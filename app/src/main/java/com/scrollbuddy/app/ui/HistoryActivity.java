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

public class HistoryActivity extends AppCompatActivity {

    private ActivityHistoryBinding binding;
    private HistoryAdapter adapter;
    private PrefsHelper prefsHelper;
    private List<DailyCount> latestDays = Collections.emptyList();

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

        AppDatabase.getInstance(this)
                .dailyCountDao()
                .getLast7Days()
                .observe(this, this::renderHistory);
    }

    private void renderHistory(List<DailyCount> days) {
        List<DailyCount> safeList = days != null ? days : Collections.emptyList();
        latestDays = safeList;
        adapter.submitList(safeList);

        int limit = prefsHelper.getDailyLimit();
        binding.weeklyBarChart.setData(safeList, limit);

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

        boolean isEmpty = safeList.isEmpty();
        binding.layoutEmptyHistory.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        binding.rvHistory.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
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
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, "SCROLLBUDDY 7-Day Scroll History (CSV)");
        shareIntent.putExtra(Intent.EXTRA_TEXT, csv.toString());
        startActivity(Intent.createChooser(shareIntent, "Export SCROLLBUDDY CSV"));
    }
}
