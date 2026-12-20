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
    private int selected = -1;
    private int range = 7;
    private int maxValue = 50;
    private String maxLabel = "50", midLabel = "25", limitLabel = "Limit: 50";
    private float growth = 1f;
    private android.animation.ValueAnimator growthAnimator;
    private OnDaySelected listener;
    public interface OnDaySelected { void onDaySelected(LocalDate date, int instagram, int youtube); }
    public void setOnDaySelectedListener(OnDaySelected listener) { this.listener = listener; }
    public void setRange(int days) {
        range = days == 14 || days == 30 ? days : 7;
        selected = -1;
    }

    private static final DateTimeFormatter DAY_FMT =
            DateTimeFormatter.ofPattern("EEE", Locale.getDefault());

    private static class DayBar {
        final String label;
        final LocalDate date;
        final int ig;
        final int yt;
        final String totalLabel;

        DayBar(LocalDate date, String label, int ig, int yt) {
            this.date = date;
            this.label = label;
            this.ig = ig;
            this.yt = yt;
            this.totalLabel = String.valueOf(ig + yt);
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

        igPaint.setColor(Color.parseColor("#FF6FA5"));
        ytPaint.setColor(Color.parseColor("#FF5D6C"));
        trackPaint.setColor(Color.parseColor("#246F4DF5"));

        limitLinePaint.setColor(Color.parseColor("#996F4DF5"));
        limitLinePaint.setStyle(Paint.Style.STROKE);
        limitLinePaint.setStrokeWidth(1.5f * density);
        limitLinePaint.setPathEffect(new DashPathEffect(new float[]{8f * density, 6f * density}, 0f));

        labelPaint.setColor(androidx.core.content.ContextCompat.getColor(getContext(),
                com.scrollbuddy.app.R.color.md_theme_onSurfaceVariant));
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTextSize(11f * density);

        valuePaint.setColor(androidx.core.content.ContextCompat.getColor(getContext(),
                com.scrollbuddy.app.R.color.md_theme_onSurfaceVariant));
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
        for (int i = range - 1; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            String iso = d.format(DateTimeFormatter.ISO_LOCAL_DATE);
            DailyCount dc = byDate.get(iso);
            int ig = dc != null ? dc.instagramCount : 0;
            int yt = dc != null ? dc.youtubeCount : 0;
            String label = i == 0 ? "Today" : range == 7 ? d.format(DAY_FMT)
                    : (i % (range == 30 ? 5 : 2) == 0 ? String.valueOf(d.getDayOfMonth()) : "");
            bars.add(new DayBar(d, label, ig, yt));
        }
        maxValue = Math.max(5, dailyLimit);
        for (DayBar bar : bars) maxValue = Math.max(maxValue, bar.total());
        maxLabel = String.valueOf(maxValue);
        midLabel = String.valueOf(maxValue / 2);
        limitLabel = "Limit: " + dailyLimit;
        if (growthAnimator != null) growthAnimator.cancel();
        growthAnimator = android.animation.ValueAnimator.ofFloat(0f, 1f);
        growthAnimator.setDuration(400);
        growthAnimator.addUpdateListener(a -> { growth = (float) a.getAnimatedValue(); invalidate(); });
        growthAnimator.start();
    }

    @Override protected void onDetachedFromWindow() {
        if (growthAnimator != null) growthAnimator.cancel();
        super.onDetachedFromWindow();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility != VISIBLE && growthAnimator != null) {
            growthAnimator.cancel();
            growth = 1f;
        }
    }

    @Override public boolean onTouchEvent(android.view.MotionEvent event) {
        if (event.getActionMasked() == android.view.MotionEvent.ACTION_UP && !bars.isEmpty()) {
            float density = getResources().getDisplayMetrics().density;
            float side = 32 * density;
            int index = (int) ((event.getX() - side) / Math.max(1, getWidth() - side - 8 * density) * bars.size());
            selected = Math.max(0, Math.min(bars.size() - 1, index));
            DayBar day = bars.get(selected);
            if (listener != null) listener.onDaySelected(day.date, day.ig, day.yt);
            performClick();
            invalidate();
        }
        return true;
    }

    @Override public boolean performClick() { super.performClick(); return true; }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (bars.isEmpty()) {
            return;
        }

        float density = getResources().getDisplayMetrics().density;
        float padTop = 18f * density;
        float padBottom = 24f * density;
        float padSide = 32f * density;

        float chartW = getWidth() - padSide - 8f * density;
        float chartH = getHeight() - padTop - padBottom;
        if (chartW <= 0 || chartH <= 0) {
            return;
        }

        int maxVal = maxValue;

        float baseLineY = padTop + chartH;
        canvas.drawText("0", 12 * density, baseLineY, valuePaint);
        canvas.drawText(midLabel, 12 * density, baseLineY - chartH / 2, valuePaint);
        canvas.drawText(maxLabel, 12 * density, padTop, valuePaint);
        for (int i = 1; i <= 3; i++) {
            float y = baseLineY - chartH * i / 4f;
            canvas.drawLine(padSide, y, getWidth() - padSide, y, trackPaint);
        }

        // Draw dashed daily limit reference line
        float limitY = baseLineY - (dailyLimit / (float) maxVal) * chartH;
        canvas.drawLine(padSide, limitY, getWidth() - 8 * density, limitY, limitLinePaint);
        canvas.drawText(limitLabel, padSide + 28 * density, Math.max(10 * density, limitY - 3 * density), valuePaint);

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
                float totalH = (total / (float) maxVal) * chartH * growth;
                float ytH = (b.yt / (float) maxVal) * chartH * growth;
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

                if (range == 7 || i == selected)
                    canvas.drawText(b.totalLabel, centerX, baseLineY - totalH - 4f * density, valuePaint);
            }

            canvas.drawText(b.label, centerX, getHeight() - 6f * density, i == selected ? valuePaint : labelPaint);
        }
    }
}
