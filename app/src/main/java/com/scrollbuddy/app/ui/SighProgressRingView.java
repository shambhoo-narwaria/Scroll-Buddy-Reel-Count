package com.scrollbuddy.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Conic sweep progress ring for the Stage 3 10s/12s Physiological Sigh press-and-hold
 * (cyan Inhale -> amber Top-off -> emerald Long Exhale).
 */
public class SighProgressRingView extends View {

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcBounds = new RectF();
    private float progress = 0f; // 0..1
    private int ringColor = 0xFF06B6D4;

    public SighProgressRingView(Context context) {
        this(context, null);
    }

    public SighProgressRingView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public SighProgressRingView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        float d = getResources().getDisplayMetrics().density;
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(5f * d);
        trackPaint.setColor(0x40E2E8F0);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);

        progressPaint.setStyle(Paint.Style.STROKE);
        progressPaint.setStrokeWidth(6f * d);
        progressPaint.setColor(ringColor);
        progressPaint.setStrokeCap(Paint.Cap.ROUND);
    }

    public void setProgress(float fraction, int color) {
        float clamped = Math.max(0f, Math.min(1f, fraction));
        if (this.progress == clamped && this.ringColor == color) return;
        this.progress = clamped;
        this.ringColor = color;
        progressPaint.setColor(color);
        invalidate();
    }

    public void reset() {
        setProgress(0f, 0xFF06B6D4);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        float stroke = Math.max(trackPaint.getStrokeWidth(), progressPaint.getStrokeWidth());
        float pad = stroke * 0.65f;
        arcBounds.set(pad, pad, getWidth() - pad, getHeight() - pad);
        canvas.drawOval(arcBounds, trackPaint);
        if (progress > 0.005f) {
            canvas.drawArc(arcBounds, -90f, 360f * progress, false, progressPaint);
        }
    }
}
