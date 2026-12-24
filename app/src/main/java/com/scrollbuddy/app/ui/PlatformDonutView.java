package com.scrollbuddy.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.scrollbuddy.app.R;

/**
 * Clean Soft-Pop donut chart showing Instagram Reels vs YouTube Shorts share.
 */
public class PlatformDonutView extends View {

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint igPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ytPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private int ig = 0;
    private int yt = 0;

    public PlatformDonutView(Context context) {
        super(context);
        init();
    }

    public PlatformDonutView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public PlatformDonutView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        float d = getResources().getDisplayMetrics().density;
        float sw = 14f * d;
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(sw);
        trackPaint.setColor(0x206F4DF5);

        igPaint.setStyle(Paint.Style.STROKE);
        igPaint.setStrokeWidth(sw);
        igPaint.setStrokeCap(Paint.Cap.ROUND);
        igPaint.setColor(0xFFFF6FA5);

        ytPaint.setStyle(Paint.Style.STROKE);
        ytPaint.setStrokeWidth(sw);
        ytPaint.setStrokeCap(Paint.Cap.ROUND);
        ytPaint.setColor(0xFFFF5D6C);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(17f * d);
        textPaint.setFakeBoldText(true);
        textPaint.setColor(ContextCompat.getColor(getContext(), R.color.md_theme_onSurface));

        subPaint.setTextAlign(Paint.Align.CENTER);
        subPaint.setTextSize(10f * d);
        subPaint.setColor(ContextCompat.getColor(getContext(), R.color.md_theme_onSurfaceVariant));
    }

    public void setSplit(int instagramCount, int youtubeCount) {
        this.ig = Math.max(0, instagramCount);
        this.yt = Math.max(0, youtubeCount);
        invalidate();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        float d = getResources().getDisplayMetrics().density;
        float size = Math.min(getWidth(), getHeight());
        float pad = 12f * d;
        float cx = getWidth() * 0.5f;
        float cy = getHeight() * 0.5f;
        float r = (size * 0.5f) - pad;
        oval.set(cx - r, cy - r, cx + r, cy + r);

        canvas.drawOval(oval, trackPaint);
        int total = ig + yt;
        if (total > 0) {
            float igSweep = (ig * 360f) / total;
            float ytSweep = 360f - igSweep;
            if (ig > 0) canvas.drawArc(oval, -90f, Math.max(4f, igSweep - (yt > 0 ? 6f : 0f)), false, igPaint);
            if (yt > 0) canvas.drawArc(oval, -90f + igSweep, Math.max(4f, ytSweep - (ig > 0 ? 6f : 0f)), false, ytPaint);
        }
        canvas.drawText(String.valueOf(total), cx, cy + 4f * d, textPaint);
        canvas.drawText("clips", cx, cy + 17f * d, subPaint);
    }
}
