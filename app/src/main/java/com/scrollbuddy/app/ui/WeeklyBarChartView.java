package com.scrollbuddy.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.scrollbuddy.app.data.DailyCount;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Clean 7-day stacked bar chart comparing Instagram Reels (rose) and YouTube Shorts (crimson),
 * with a dashed daily-limit reference line.
 */
public class WeeklyBarChartView extends View {

    private final Paint igPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ytPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint limitLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF barRect = new RectF();

    private final List<DayBar> bars = new ArrayList<>();
    private int dailyLimit = 50;

    private static final DateTimeFormatter DAY_FMT =
            DateTimeFormatter.ofPattern("EEE", Locale.getDefault());

    private static class DayBar {
        final String label;
        final int ig;
        final int yt;

        DayBar(String label, int ig, int yt) {
            this.label = label;
            this.ig = ig;
            this.yt = yt;
        }

        int total() {
            return ig + yt;
        }
    }

    public WeeklyBarChartView(Context context) {
        super(context);
        init();
    }

    public WeeklyBarChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public WeeklyBarChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        float density = getResources().getDisplayMetrics().density;

        igPaint.setColor(Color.parseColor("#E1306C"));
        ytPaint.setColor(Color.parseColor("#EF4444"));
        trackPaint.setColor(Color.parseColor("#1F94A3B8"));

        limitLinePaint.setColor(Color.parseColor("#80818CF8"));
        limitLinePaint.setStyle(Paint.Style.STROKE);
        limitLinePaint.setStrokeWidth(1.5f * density);
        limitLinePaint.setPathEffect(new DashPathEffect(new float[]{8f * density, 6f * density}, 0f));

        labelPaint.setColor(Color.parseColor("#94A3B8"));
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTextSize(11f * density);

        valuePaint.setColor(Color.parseColor("#64748B"));
        valuePaint.setTextAlign(Paint.Align.CENTER);
        valuePaint.setTextSize(10f * density);
    }

    public void setData(List<DailyCount> records, int limit) {
        this.dailyLimit = Math.max(1, limit);
        bars.clear();

        Map<String, DailyCount> byDate = new HashMap<>();
        if (records != null) {
            for (DailyCount dc : records) {
                byDate.put(dc.date, dc);
            }
        }

        LocalDate today = LocalDate.now();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            String iso = d.format(DateTimeFormatter.ISO_LOCAL_DATE);
            DailyCount dc = byDate.get(iso);
            int ig = dc != null ? dc.instagramCount : 0;
            int yt = dc != null ? dc.youtubeCount : 0;
            String label = (i == 0) ? "Today" : d.format(DAY_FMT);
            bars.add(new DayBar(label, ig, yt));
        }
        invalidate();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (bars.isEmpty()) {
            return;
        }

        float density = getResources().getDisplayMetrics().density;
        float padTop = 18f * density;
        float padBottom = 24f * density;
        float padSide = 8f * density;

        float chartW = getWidth() - padSide * 2f;
        float chartH = getHeight() - padTop - padBottom;
        if (chartW <= 0 || chartH <= 0) {
            return;
        }

        int maxVal = dailyLimit;
        for (DayBar b : bars) {
            if (b.total() > maxVal) {
                maxVal = b.total();
            }
        }
        maxVal = Math.max(5, maxVal);

        float baseLineY = padTop + chartH;

        // Draw dashed daily limit reference line
        float limitY = baseLineY - (dailyLimit / (float) maxVal) * chartH;
        canvas.drawLine(padSide, limitY, getWidth() - padSide, limitY, limitLinePaint);

        int count = bars.size();
        float slotW = chartW / count;
        float barW = Math.min(24f * density, slotW * 0.52f);
        float radius = 6f * density;

        for (int i = 0; i < count; i++) {
            DayBar b = bars.get(i);
            float centerX = padSide + slotW * i + slotW * 0.5f;
            float left = centerX - barW * 0.5f;
            float right = centerX + barW * 0.5f;

            // Subtle background track
            barRect.set(left, padTop, right, baseLineY);
            canvas.drawRoundRect(barRect, radius, radius, trackPaint);

            int total = b.total();
            if (total > 0) {
                float totalH = (total / (float) maxVal) * chartH;
                float ytH = (b.yt / (float) maxVal) * chartH;
                float igH = totalH - ytH;

                // Bottom segment: Instagram Reels
                if (igH > 0) {
                    barRect.set(left, baseLineY - igH, right, baseLineY);
                    canvas.drawRoundRect(barRect, radius, radius, igPaint);
                }
                // Top segment: YouTube Shorts
                if (ytH > 0) {
                    float ytTop = baseLineY - totalH;
                    float ytBottom = baseLineY - igH + (igH > 0 ? radius * 0.4f : 0f);
                    barRect.set(left, ytTop, right, Math.min(baseLineY, ytBottom));
                    canvas.drawRoundRect(barRect, radius, radius, ytPaint);
                }

                canvas.drawText(String.valueOf(total), centerX, baseLineY - totalH - 4f * density, valuePaint);
            }

            canvas.drawText(b.label, centerX, getHeight() - 6f * density, labelPaint);
        }
    }
}
