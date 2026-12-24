package com.scrollbuddy.app.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.scrollbuddy.app.R;

/**
 * Smooth 24-hour scroll rhythm spline area chart with night-window shading (11 PM - 6 AM),
 * peak-hour callout dot, and tap-to-inspect interaction.
 */
public class HourlyWaveChartView extends View {

    public interface OnHourTapListener {
        void onHourTapped(int hour24, int count);
    }

    private final int[] counts = new int[24];
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint nightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint guidePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path linePath = new Path();
    private final Path fillPath = new Path();
    private int selectedHour = -1;
    private OnHourTapListener listener;

    public HourlyWaveChartView(Context context) {
        super(context);
        init();
    }

    public HourlyWaveChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public HourlyWaveChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        float d = getResources().getDisplayMetrics().density;
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(2.6f * d);
        linePaint.setColor(0xFF6F4DF5);
        linePaint.setStrokeCap(Paint.Cap.ROUND);

        nightPaint.setStyle(Paint.Style.FILL);
        nightPaint.setColor(0x18F43F5E);

        guidePaint.setStyle(Paint.Style.STROKE);
        guidePaint.setStrokeWidth(1f * d);
        guidePaint.setColor(0x286E6786);

        labelPaint.setTextSize(10f * d);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setColor(ContextCompat.getColor(getContext(), R.color.md_theme_onSurfaceVariant));
    }

    public void setOnHourTapListener(OnHourTapListener listener) {
        this.listener = listener;
    }

    public void setHourlyData(int[] hours24) {
        if (hours24 != null && hours24.length == 24) {
            System.arraycopy(hours24, 0, counts, 0, 24);
        }
        invalidate();
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_UP) {
            float d = getResources().getDisplayMetrics().density;
            float left = 14f * d;
            float right = getWidth() - 14f * d;
            float frac = Math.max(0f, Math.min(1f, (event.getX() - left) / Math.max(1f, right - left)));
            selectedHour = Math.max(0, Math.min(23, Math.round(frac * 23f)));
            invalidate();
            if (listener != null) listener.onHourTapped(selectedHour, counts[selectedHour]);
            return true;
        }
        return event.getActionMasked() == MotionEvent.ACTION_DOWN || super.onTouchEvent(event);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float d = getResources().getDisplayMetrics().density;
        float left = 14f * d;
        float right = w - 14f * d;
        float top = 22f * d;
        float bottom = h - 24f * d;
        float chartW = Math.max(1f, right - left);
        float chartH = Math.max(1f, bottom - top);

        // Late-night shading (0..6 and 23..24)
        float stepX = chartW / 23f;
        canvas.drawRect(left, top, left + stepX * 6f, bottom, nightPaint);
        canvas.drawRect(left + stepX * 22.5f, top, right, bottom, nightPaint);
        canvas.drawLine(left, bottom, right, bottom, guidePaint);

        int maxVal = 1;
        int peakHour = -1;
        int peakVal = 0;
        for (int i = 0; i < 24; i++) {
            maxVal = Math.max(maxVal, counts[i]);
            if (counts[i] > peakVal) {
                peakVal = counts[i];
                peakHour = i;
            }
        }

        float[] xs = new float[24];
        float[] ys = new float[24];
        for (int i = 0; i < 24; i++) {
            xs[i] = left + stepX * i;
            ys[i] = bottom - (counts[i] / (float) maxVal) * chartH;
        }

        linePath.reset();
        fillPath.reset();
        linePath.moveTo(xs[0], ys[0]);
        fillPath.moveTo(xs[0], bottom);
        fillPath.lineTo(xs[0], ys[0]);
        for (int i = 0; i < 23; i++) {
            float midX = (xs[i] + xs[i + 1]) * 0.5f;
            linePath.cubicTo(midX, ys[i], midX, ys[i + 1], xs[i + 1], ys[i + 1]);
            fillPath.cubicTo(midX, ys[i], midX, ys[i + 1], xs[i + 1], ys[i + 1]);
        }
        fillPath.lineTo(xs[23], bottom);
        fillPath.close();

        fillPaint.setShader(new LinearGradient(0f, top, 0f, bottom,
                0x586F4DF5, 0x05FF6FA5, Shader.TileMode.CLAMP));
        canvas.drawPath(fillPath, fillPaint);
        canvas.drawPath(linePath, linePaint);

        // Peak hour glowing dot
        if (peakHour >= 0 && peakVal > 0) {
            dotPaint.setColor(0x40FF5D6C);
            canvas.drawCircle(xs[peakHour], ys[peakHour], 9f * d, dotPaint);
            dotPaint.setColor(0xFFFF5D6C);
            canvas.drawCircle(xs[peakHour], ys[peakHour], 4.5f * d, dotPaint);
        }

        // Selected hour dot & vertical cursor
        if (selectedHour >= 0 && selectedHour < 24) {
            canvas.drawLine(xs[selectedHour], top, xs[selectedHour], bottom, guidePaint);
            dotPaint.setColor(0xFF27D3A2);
            canvas.drawCircle(xs[selectedHour], ys[selectedHour], 5.5f * d, dotPaint);
        }

        // Axis hour ticks
        String[] labels = {"12a", "6a", "12p", "6p", "11p"};
        int[] tickHours = {0, 6, 12, 18, 23};
        for (int i = 0; i < labels.length; i++) {
            canvas.drawText(labels[i], xs[tickHours[i]], h - 6f * d, labelPaint);
        }
    }
}
