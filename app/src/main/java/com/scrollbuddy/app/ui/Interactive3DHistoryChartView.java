package com.scrollbuddy.app.ui;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Region;
import android.graphics.RectF;
import android.graphics.PointF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.scrollbuddy.app.R;
import com.scrollbuddy.app.data.DailyCount;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 100% offline native Canvas interactive 3D chart engine for History analytics.
 * Supports:
 * - Drag-to-orbit (yaw & pitch)
 * - Pinch-to-zoom
 * - Tap-to-select a 3D prism/tower with glowing highlight
 * - Double-tap to reset camera
 * - Three modes: 3D Skyline (stacked IG+YT + limit glass plane), 3D Hour City (4x6 24-hour grid),
 *   and 3D App Split (parallel IG vs YT mountain rows).
 */
public class Interactive3DHistoryChartView extends View {

    public static final int MODE_SKYLINE = 0;
    public static final int MODE_HOUR_CITY = 1;
    public static final int MODE_APP_SPLIT = 2;

    public interface OnSelectionListener {
        void onDaySelected(LocalDate date, int ig, int yt);
        void onHourSelected(int hour24, int count);
    }

    private static final float DEFAULT_YAW = -0.62f;
    private static final float DEFAULT_PITCH = 0.48f;
    private static final float DEFAULT_ZOOM = 1.0f;

    private final Paint facePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint limitPlanePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint limitEdgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint badgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint badgeText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path quadPath = new Path();
    private final Path hitPath = new Path();
    private final Region hitRegion = new Region();
    private final Region hitClip = new Region();
    private final RectF labelBounds = new RectF();
    private final RectF previousLabel = new RectF();

    private final List<DailyCount> records = new ArrayList<>();
    private final int[] hourlyCounts = new int[24];
    private int rangeDays = 7;
    private int dailyLimit = 50;
    private int mode = MODE_SKYLINE;

    private float yaw = DEFAULT_YAW;
    private float pitch = DEFAULT_PITCH;
    private float zoom = DEFAULT_ZOOM;
    private double cosYaw, sinYaw, cosPitch, sinPitch;
    private float growth = 1f;
    private int selectedIndex = -1;
    private ValueAnimator growthAnimator;
    private ValueAnimator resetAnimator;

    private final List<PrismDraw> lastPrisms = new ArrayList<>();
    private float lastTouchX, lastTouchY;
    private boolean dragging = false;
    private float touchSlop;
    private ScaleGestureDetector scaleDetector;
    private GestureDetector gestureDetector;
    private OnSelectionListener listener;

    private static final DateTimeFormatter SHORT_DATE_FMT =
            DateTimeFormatter.ofPattern("d", Locale.getDefault());
    private static final DateTimeFormatter DAY_FMT =
            DateTimeFormatter.ofPattern("EEE", Locale.getDefault());

    private static class PrismSpec {
        float x, z;
        float halfW, halfD;
        float yBottom, yTop;
        int baseColor;
        int selectIndex;
        boolean isHour;
        LocalDate date;
        int ig, yt, hour;
        String label;
    }

    private static class PrismDraw {
        PrismSpec spec;
        float depth;
        float minX, maxX, minY, maxY;
        PointF[] p = new PointF[8]; // 0..3 bottom, 4..7 top
    }

    public Interactive3DHistoryChartView(Context context) {
        super(context);
        init(context);
    }

    public Interactive3DHistoryChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public Interactive3DHistoryChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        float d = getResources().getDisplayMetrics().density;
        touchSlop = 8f * d;

        facePaint.setStyle(Paint.Style.FILL);
        edgePaint.setStyle(Paint.Style.STROKE);
        edgePaint.setStrokeWidth(Math.max(0.8f, 0.7f * d));
        edgePaint.setColor(context.getColor(R.color.chart_edge));

        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(Math.max(0.8f, 0.9f * d));
        gridPaint.setColor(context.getColor(R.color.chart_grid));

        limitPlanePaint.setStyle(Paint.Style.FILL);
        limitPlanePaint.setColor(0x286F4DF5);

        limitEdgePaint.setStyle(Paint.Style.STROKE);
        limitEdgePaint.setStrokeWidth(1.4f * d);
        limitEdgePaint.setColor(0xCC8B5CF6);
        limitEdgePaint.setPathEffect(new DashPathEffect(new float[]{6f * d, 4f * d}, 0f));

        labelPaint.setTextAlign(Paint.Align.CENTER);
        float chartTextSize = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,
                11f, getResources().getDisplayMetrics());
        labelPaint.setTextSize(chartTextSize);
        labelPaint.setColor(context.getColor(R.color.chart_label));
        badgePaint.setColor(context.getColor(R.color.chart_badge));
        badgeText.setColor(context.getColor(R.color.chart_label));
        badgeText.setTextSize(chartTextSize);

        shadowPaint.setStyle(Paint.Style.FILL);
        shadowPaint.setColor(0x33071229);

        scaleDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(@NonNull ScaleGestureDetector detector) {
                zoom = Math.max(0.68f, Math.min(1.65f, zoom * detector.getScaleFactor()));
                invalidate();
                return true;
            }
        });

        gestureDetector = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDoubleTap(@NonNull MotionEvent e) {
                resetCameraAnimated();
                return true;
            }

            @Override
            public boolean onSingleTapConfirmed(@NonNull MotionEvent e) {
                handleTap(e.getX(), e.getY());
                return true;
            }
        });
    }

    public void setOnSelectionListener(OnSelectionListener listener) {
        this.listener = listener;
    }

    public void setData(List<DailyCount> days, int[] hours24, int limit, int rangeDays) {
        this.records.clear();
        if (days != null) this.records.addAll(days);
        java.util.Arrays.fill(this.hourlyCounts, 0);
        if (hours24 != null && hours24.length == 24) {
            System.arraycopy(hours24, 0, this.hourlyCounts, 0, 24);
        }
        this.dailyLimit = Math.max(1, limit);
        this.rangeDays = (rangeDays == 14 || rangeDays == 30) ? rangeDays : 7;
        this.selectedIndex = -1;
        animateGrowth();
    }

    public void setMode(int newMode) {
        int clamped = (newMode >= MODE_SKYLINE && newMode <= MODE_APP_SPLIT) ? newMode : MODE_SKYLINE;
        if (this.mode == clamped) return;
        this.mode = clamped;
        this.selectedIndex = -1;
        if (clamped == MODE_HOUR_CITY) {
            animateCameraTo(-0.72f, 0.54f, 1.0f);
        } else if (clamped == MODE_APP_SPLIT) {
            animateCameraTo(-0.56f, 0.42f, 1.0f);
        } else {
            animateCameraTo(DEFAULT_YAW, DEFAULT_PITCH, DEFAULT_ZOOM);
        }
        animateGrowth();
    }

    public void resetCameraAnimated() {
        animateCameraTo(DEFAULT_YAW, DEFAULT_PITCH, DEFAULT_ZOOM);
    }

    /** Accessible alternatives to the orbit and pinch gestures. */
    public void rotateCamera(float radians) {
        if (resetAnimator != null) resetAnimator.cancel();
        yaw += radians;
        invalidate();
    }

    public void zoomCamera(float factor) {
        if (resetAnimator != null) resetAnimator.cancel();
        zoom = Math.max(0.68f, Math.min(1.65f, zoom * factor));
        invalidate();
    }

    /** Select adjacent dates or hours without requiring a precise tap on a tower. */
    public void stepSelection(int direction) {
        int count = mode == MODE_HOUR_CITY ? 24 : rangeDays;
        if (count == 0) return;
        int next = selectedIndex < 0 ? (direction < 0 ? count - 1 : 0)
                : Math.max(0, Math.min(count - 1, selectedIndex + (direction < 0 ? -1 : 1)));
        for (PrismDraw pd : lastPrisms) {
            if (pd.spec.selectIndex != next) continue;
            selectedIndex = next;
            invalidate();
            if (listener != null) {
                if (pd.spec.isHour) listener.onHourSelected(pd.spec.hour, pd.spec.ig);
                else listener.onDaySelected(pd.spec.date, pd.spec.ig, pd.spec.yt);
            }
            return;
        }
    }

    @Override protected void onDetachedFromWindow() {
        if (growthAnimator != null) growthAnimator.cancel();
        if (resetAnimator != null) resetAnimator.cancel();
        super.onDetachedFromWindow();
    }

    private void animateCameraTo(float targetYaw, float targetPitch, float targetZoom) {
        if (resetAnimator != null) resetAnimator.cancel();
        final float sy = yaw, sp = pitch, sz = zoom;
        resetAnimator = ValueAnimator.ofFloat(0f, 1f);
        resetAnimator.setDuration(360L);
        resetAnimator.setInterpolator(new DecelerateInterpolator());
        resetAnimator.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            yaw = sy + (targetYaw - sy) * t;
            pitch = sp + (targetPitch - sp) * t;
            zoom = sz + (targetZoom - sz) * t;
            invalidate();
        });
        resetAnimator.start();
    }

    private void animateGrowth() {
        if (growthAnimator != null) growthAnimator.cancel();
        growthAnimator = ValueAnimator.ofFloat(0.08f, 1f);
        growthAnimator.setDuration(520L);
        growthAnimator.setInterpolator(new DecelerateInterpolator());
        growthAnimator.addUpdateListener(a -> {
            growth = (float) a.getAnimatedValue();
            invalidate();
        });
        growthAnimator.start();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        bgPaint.setShader(new LinearGradient(
                0f, 0f, w, h,
                new int[]{getContext().getColor(R.color.chart_start), getContext().getColor(R.color.chart_middle),
                        getContext().getColor(R.color.chart_end)},
                new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP));
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        scaleDetector.onTouchEvent(event);
        gestureDetector.onTouchEvent(event);

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (resetAnimator != null) resetAnimator.cancel();
                lastTouchX = event.getX();
                lastTouchY = event.getY();
                dragging = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (event.getPointerCount() == 1 && !scaleDetector.isInProgress()) {
                    float dx = event.getX() - lastTouchX;
                    float dy = event.getY() - lastTouchY;
                    if (!dragging && (Math.abs(dx) > touchSlop || Math.abs(dy) > touchSlop)) {
                        dragging = true;
                    }
                    if (dragging) {
                        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                        yaw += dx * 0.0085f;
                        pitch = Math.max(0.18f, Math.min(1.12f, pitch + dy * 0.0075f));
                        lastTouchX = event.getX();
                        lastTouchY = event.getY();
                        invalidate();
                    }
                }
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private void handleTap(float tx, float ty) {
        // Iterate reverse painter's order (frontmost prisms first)
        for (int i = lastPrisms.size() - 1; i >= 0; i--) {
            PrismDraw pd = lastPrisms.get(i);
            if (tx >= pd.minX && tx <= pd.maxX && ty >= pd.minY && ty <= pd.maxY
                    && hitsVisibleFace(pd, tx, ty)) {
                selectedIndex = pd.spec.selectIndex;
                invalidate();
                if (listener != null) {
                    if (pd.spec.isHour) {
                        listener.onHourSelected(pd.spec.hour, pd.spec.ig);
                    } else {
                        listener.onDaySelected(pd.spec.date, pd.spec.ig, pd.spec.yt);
                    }
                }
                return;
            }
        }
    }

    private boolean hitsVisibleFace(PrismDraw pd, float x, float y) {
        for (int[] face : FACES) {
            if (!isFrontFacing(pd, face)) continue;
            hitPath.reset();
            hitPath.moveTo(pd.p[face[0]].x, pd.p[face[0]].y);
            for (int i = 1; i < 4; i++) hitPath.lineTo(pd.p[face[i]].x, pd.p[face[i]].y);
            hitPath.close();
            hitClip.set((int) Math.floor(pd.minX), (int) Math.floor(pd.minY),
                    (int) Math.ceil(pd.maxX), (int) Math.ceil(pd.maxY));
            hitRegion.setPath(hitPath, hitClip);
            if (hitRegion.contains((int) x, (int) y)) return true;
        }
        return false;
    }

    private static final int[][] FACES = {
            {0, 1, 5, 4}, {1, 2, 6, 5}, {2, 3, 7, 6}, {3, 0, 4, 7}, {4, 5, 6, 7}
    };

    private boolean isFrontFacing(PrismDraw pd, int[] face) {
        float area = 0f;
        for (int i = 0; i < 4; i++) {
            PointF a = pd.p[face[i]], b = pd.p[face[(i + 1) % 4]];
            area += a.x * b.y - b.x * a.y;
        }
        // Side quads and the top use opposite winding in FACES.
        return face == FACES[4] ? area > 0.01f : area < -0.01f;
    }

    private float[] project3D(float x, float y, float z, float cx, float cy, float scale) {
        // Rotate around Y axis (yaw)
        double x1 = x * cosYaw - z * sinYaw;
        double z1 = x * sinYaw + z * cosYaw;
        // Rotate around X axis (pitch)
        double y2 = y * cosPitch - z1 * sinPitch;
        double z2 = y * sinPitch + z1 * cosPitch;
        double camDist = 6.6;
        double persp = camDist / Math.max(1.2, camDist + z2);
        return new float[]{
                (float) (cx + x1 * scale * persp),
                (float) (cy - y2 * scale * persp),
                (float) z2
        };
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float d = getResources().getDisplayMetrics().density;
        cosYaw = Math.cos(yaw);
        sinYaw = Math.sin(yaw);
        cosPitch = Math.cos(pitch);
        sinPitch = Math.sin(pitch);
        canvas.drawRoundRect(0f, 0f, w, h, 20f * d, 20f * d, bgPaint);

        // Build scene prisms
        List<PrismSpec> specs = new ArrayList<>();
        int sceneMax = 1;
        boolean hasData = false;
        float limitPlaneY = -1f;
        float floorW = 1.95f;
        float floorD = 1.15f;

        if (mode == MODE_HOUR_CITY) {
            floorW = 1.65f;
            floorD = 1.30f;
            int maxH = 1;
            for (int c : hourlyCounts) maxH = Math.max(maxH, c);
            sceneMax = maxH;
            hasData = java.util.Arrays.stream(hourlyCounts).anyMatch(c -> c > 0);
            int cols = 6, rows = 4;
            float cellX = (floorW * 1.85f) / cols;
            float cellZ = (floorD * 1.80f) / rows;
            for (int hour = 0; hour < 24; hour++) {
                int col = hour % cols;
                int row = hour / cols;
                float px = -floorW * 0.92f + (col + 0.5f) * cellX;
                float pz = -floorD * 0.90f + (row + 0.5f) * cellZ;
                int count = hourlyCounts[hour];
                float hNorm = count == 0 ? 0.04f : Math.max(0.10f, (count / (float) maxH) * 1.65f * growth);
                int colHex = (hour >= 23 || hour < 6) ? 0xFFFF5D6C
                        : (hour >= 18) ? 0xFFFFB020
                        : (hour >= 12) ? 0xFF8B5CF6
                        : 0xFF27D3A2;
                PrismSpec ps = new PrismSpec();
                ps.x = px;
                ps.z = pz;
                ps.halfW = cellX * 0.34f;
                ps.halfD = cellZ * 0.34f;
                ps.yBottom = 0f;
                ps.yTop = hNorm;
                ps.baseColor = count == 0 ? 0xFF334155 : colHex;
                ps.isHour = true;
                ps.hour = hour;
                ps.ig = count;
                ps.selectIndex = hour;
                ps.label = String.format(Locale.getDefault(), "%02d", hour);
                specs.add(ps);
            }
        } else {
            Map<String, DailyCount> byDate = new HashMap<>();
            for (DailyCount dc : records) byDate.put(dc.date, dc);
            LocalDate today = LocalDate.now();
            int n = rangeDays;
            int maxVal = Math.max(dailyLimit, 1);
            int[] igs = new int[n];
            int[] yts = new int[n];
            LocalDate[] dates = new LocalDate[n];
            for (int i = 0; i < n; i++) {
                LocalDate dt = today.minusDays(n - 1 - i);
                dates[i] = dt;
                DailyCount dc = byDate.get(dt.toString());
                igs[i] = dc != null ? dc.instagramCount : 0;
                yts[i] = dc != null ? dc.youtubeCount : 0;
                int check = mode == MODE_APP_SPLIT ? Math.max(igs[i], yts[i]) : (igs[i] + yts[i]);
                maxVal = Math.max(maxVal, check);
                hasData |= check > 0;
            }
            sceneMax = maxVal;
            float maxHeight = 1.72f;
            limitPlaneY = (dailyLimit / (float) maxVal) * maxHeight;
            float spanX = floorW * 1.88f;
            float stepX = spanX / n;
            float hw = Math.max(0.032f, stepX * 0.34f);

            for (int i = 0; i < n; i++) {
                float px = -floorW * 0.94f + (i + 0.5f) * stepX;
                String lbl = n == 7 ? dates[i].format(DAY_FMT)
                        : (i % (n == 30 ? 5 : 2) == 0 || i == n - 1) ? dates[i].format(SHORT_DATE_FMT) : "";
                if (mode == MODE_APP_SPLIT) {
                    float igH = igs[i] == 0 ? 0.03f : Math.max(0.06f, (igs[i] / (float) maxVal) * maxHeight * growth);
                    float ytH = yts[i] == 0 ? 0.03f : Math.max(0.06f, (yts[i] / (float) maxVal) * maxHeight * growth);

                    PrismSpec pIg = new PrismSpec();
                    pIg.x = px; pIg.z = -0.34f; pIg.halfW = hw; pIg.halfD = 0.22f;
                    pIg.yBottom = 0f; pIg.yTop = igH;
                    pIg.baseColor = igs[i] == 0 ? 0xFF334155 : 0xFFFF6FA5;
                    pIg.date = dates[i]; pIg.ig = igs[i]; pIg.yt = yts[i];
                    pIg.selectIndex = i; pIg.label = lbl;
                    specs.add(pIg);

                    PrismSpec pYt = new PrismSpec();
                    pYt.x = px; pYt.z = 0.34f; pYt.halfW = hw; pYt.halfD = 0.22f;
                    pYt.yBottom = 0f; pYt.yTop = ytH;
                    pYt.baseColor = yts[i] == 0 ? 0xFF334155 : 0xFFFF5D6C;
                    pYt.date = dates[i]; pYt.ig = igs[i]; pYt.yt = yts[i];
                    pYt.selectIndex = i; pYt.label = "";
                    specs.add(pYt);
                } else {
                    float igH = (igs[i] / (float) maxVal) * maxHeight * growth;
                    float ytH = (yts[i] / (float) maxVal) * maxHeight * growth;
                    if (igs[i] == 0 && yts[i] == 0) {
                        PrismSpec base = new PrismSpec();
                        base.x = px; base.z = 0f; base.halfW = hw; base.halfD = hw * 1.1f;
                        base.yBottom = 0f; base.yTop = 0.035f;
                        base.baseColor = 0xFF334155;
                        base.date = dates[i]; base.ig = 0; base.yt = 0;
                        base.selectIndex = i; base.label = lbl;
                        specs.add(base);
                    } else {
                        if (igs[i] > 0) {
                            PrismSpec pIg = new PrismSpec();
                            pIg.x = px; pIg.z = 0f; pIg.halfW = hw; pIg.halfD = hw * 1.1f;
                            pIg.yBottom = 0f; pIg.yTop = Math.max(0.05f, igH);
                            pIg.baseColor = 0xFFFF6FA5;
                            pIg.date = dates[i]; pIg.ig = igs[i]; pIg.yt = yts[i];
                            pIg.selectIndex = i; pIg.label = lbl;
                            specs.add(pIg);
                        }
                        if (yts[i] > 0) {
                            PrismSpec pYt = new PrismSpec();
                            pYt.x = px; pYt.z = 0f; pYt.halfW = hw; pYt.halfD = hw * 1.1f;
                            pYt.yBottom = igs[i] > 0 ? Math.max(0.05f, igH) : 0f;
                            pYt.yTop = pYt.yBottom + Math.max(0.05f, ytH);
                            pYt.baseColor = 0xFFFF5D6C;
                            pYt.date = dates[i]; pYt.ig = igs[i]; pYt.yt = yts[i];
                            pYt.selectIndex = i; pYt.label = igs[i] == 0 ? lbl : "";
                            specs.add(pYt);
                        }
                    }
                }
            }
        }

        // Fit the projected scene to the viewport at every camera angle.
        float pad = 14f * d, top = Math.max(34f * d, badgeText.getTextSize() + 20f * d);
        float bottom = Math.max(24f * d, labelPaint.getTextSize() + 14f * d);
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE;
        float minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (int xi = -1; xi <= 1; xi += 2) {
            for (int zi = -1; zi <= 1; zi += 2) {
                for (int yi = 0; yi <= 1; yi++) {
                    float[] p = project3D(xi * floorW, yi * 1.75f, zi * floorD, 0f, 0f, 1f);
                    minX = Math.min(minX, p[0]); maxX = Math.max(maxX, p[0]);
                    minY = Math.min(minY, p[1]); maxY = Math.max(maxY, p[1]);
                }
            }
        }
        float fit = Math.min(Math.max(1f, w - 2 * pad) / Math.max(0.01f, maxX - minX),
                Math.max(1f, h - top - bottom) / Math.max(0.01f, maxY - minY));
        float scale = fit * zoom;
        float cx = w / 2f - (minX + maxX) * scale / 2f;
        float cy = (top + h - bottom) / 2f - (minY + maxY) * scale / 2f;

        // Draw 3D grid floor
        drawFloorGrid(canvas, floorW, floorD, cx, cy, scale);
        drawBackGuides(canvas, floorW, floorD, cx, cy, scale);

        // Project & depth-sort prisms
        lastPrisms.clear();
        for (PrismSpec s : specs) {
            PrismDraw pd = new PrismDraw();
            pd.spec = s;
            float[][] c = {
                    {s.x - s.halfW, s.yBottom, s.z - s.halfD},
                    {s.x + s.halfW, s.yBottom, s.z - s.halfD},
                    {s.x + s.halfW, s.yBottom, s.z + s.halfD},
                    {s.x - s.halfW, s.yBottom, s.z + s.halfD},
                    {s.x - s.halfW, s.yTop, s.z - s.halfD},
                    {s.x + s.halfW, s.yTop, s.z - s.halfD},
                    {s.x + s.halfW, s.yTop, s.z + s.halfD},
                    {s.x - s.halfW, s.yTop, s.z + s.halfD}
            };
            float sumZ = 0f;
            float mnX = Float.MAX_VALUE, mxX = -Float.MAX_VALUE;
            float mnY = Float.MAX_VALUE, mxY = -Float.MAX_VALUE;
            for (int k = 0; k < 8; k++) {
                float[] pr = project3D(c[k][0], c[k][1], c[k][2], cx, cy, scale);
                pd.p[k] = new PointF(pr[0], pr[1]);
                sumZ += pr[2];
                mnX = Math.min(mnX, pr[0]);
                mxX = Math.max(mxX, pr[0]);
                mnY = Math.min(mnY, pr[1]);
                mxY = Math.max(mxY, pr[1]);
            }
            pd.depth = sumZ / 8f;
            pd.minX = mnX - 6f;
            pd.maxX = mxX + 6f;
            pd.minY = mnY - 6f;
            pd.maxY = mxY + 6f;
            lastPrisms.add(pd);
        }
        Collections.sort(lastPrisms, Comparator.comparingDouble(a -> -a.depth));

        // Draw subtle translucent Daily Limit Glass Plane back-half if in Skyline mode
        if (mode == MODE_SKYLINE && limitPlaneY > 0.05f) {
            drawLimitPlane(canvas, floorW, 0.56f, limitPlaneY, cx, cy, scale);
        }

        // Draw shaded 3D prisms
        for (PrismDraw pd : lastPrisms) {
            boolean isSel = (pd.spec.selectIndex == selectedIndex);
            // Keep the platform or time-of-day color visible when selected.
            int base = isSel ? adjustLight(pd.spec.baseColor, 1.10f) : pd.spec.baseColor;
            int topCol = adjustLight(base, 1.24f);
            int sideA = adjustLight(base, 0.96f);
            int sideB = adjustLight(base, 0.72f);

            // Soft ground shadow quad
            drawQuad(canvas, pd.p[0], pd.p[1], pd.p[2], pd.p[3], 0x26020617, false);

            // Side faces sorted by average screen Y/depth (draw visible front-facing sides)
            for (int f = 0; f < FACES.length; f++) {
                int[] si = FACES[f];
                if (!isFrontFacing(pd, si)) continue;
                int col = f == 4 ? topCol : (f == 0 || f == 2) ? sideA : sideB;
                drawQuad(canvas, pd.p[si[0]], pd.p[si[1]], pd.p[si[2]], pd.p[si[3]], col, isSel);
            }
        }
        // Draw labels after geometry and suppress labels that would overlap.
        List<RectF> occupied = new ArrayList<>();
        for (PrismDraw pd : lastPrisms) {
            if (pd.spec.label != null && !pd.spec.label.isEmpty()) {
                float lx = (pd.p[0].x + pd.p[1].x + pd.p[2].x + pd.p[3].x) / 4f;
                float ly = Math.max(Math.max(pd.p[0].y, pd.p[1].y),
                        Math.max(pd.p[2].y, pd.p[3].y)) + labelPaint.getTextSize() + 2f * d;
                float half = labelPaint.measureText(pd.spec.label) / 2f + 2f * d;
                labelBounds.set(lx - half, ly - labelPaint.getTextSize(), lx + half, ly + 2f * d);
                if (labelBounds.left < 0 || labelBounds.right > w || labelBounds.bottom > h) continue;
                boolean overlaps = false;
                for (RectF rect : occupied) if (RectF.intersects(rect, labelBounds)) { overlaps = true; break; }
                if (overlaps) continue;
                occupied.add(new RectF(labelBounds));
                boolean isSel = pd.spec.selectIndex == selectedIndex;
                labelPaint.setColor(getContext().getColor(isSel ? R.color.chart_selected : R.color.chart_label));
                labelPaint.setFakeBoldText(isSel);
                canvas.drawText(pd.spec.label, lx, ly, labelPaint);
            }
        }
        String scaleLabel = "Scale  0–" + sceneMax + " scrolls";
        float badgeWidth = badgeText.measureText(scaleLabel) + 16f * d;
        float badgeHeight = badgeText.getTextSize() + 10f * d;
        canvas.drawRoundRect(10f * d, 6f * d, 10f * d + badgeWidth, 6f * d + badgeHeight, 10f * d, 10f * d, badgePaint);
        canvas.drawText(scaleLabel, 18f * d, 11f * d - badgeText.ascent(), badgeText);
        if (!hasData) {
            String empty = "No scrolls recorded yet";
            float half = badgeText.measureText(empty) / 2f + 10f * d;
            canvas.drawRoundRect(w / 2f - half, h / 2f - 15f * d, w / 2f + half, h / 2f + 15f * d,
                    12f * d, 12f * d, badgePaint);
            canvas.drawText(empty, w / 2f - half + 10f * d, h / 2f + 4f * d, badgeText);
        }
    }

    private void drawFloorGrid(Canvas canvas, float fw, float fd, float cx, float cy, float scale) {
        int lines = 6;
        for (int i = 0; i <= lines; i++) {
            float t = -1f + 2f * i / lines;
            float[] a = project3D(-fw, 0f, t * fd, cx, cy, scale);
            float[] b = project3D(fw, 0f, t * fd, cx, cy, scale);
            canvas.drawLine(a[0], a[1], b[0], b[1], gridPaint);
            float[] c = project3D(t * fw, 0f, -fd, cx, cy, scale);
            float[] e = project3D(t * fw, 0f, fd, cx, cy, scale);
            canvas.drawLine(c[0], c[1], e[0], e[1], gridPaint);
        }
    }

    private void drawBackGuides(Canvas canvas, float fw, float fd, float cx, float cy, float scale) {
        // Draw guides on the two far walls, so they stay behind the data as the scene rotates.
        float backX = sinYaw >= 0 ? fw : -fw;
        float backZ = cosYaw >= 0 ? fd : -fd;
        float height = mode == MODE_HOUR_CITY ? 1.65f : 1.72f;
        for (int i = 1; i <= 4; i++) {
            float y = height * i / 4f;
            float[] corner = project3D(backX, y, backZ, cx, cy, scale);
            float[] across = project3D(-backX, y, backZ, cx, cy, scale);
            float[] along = project3D(backX, y, -backZ, cx, cy, scale);
            canvas.drawLine(corner[0], corner[1], across[0], across[1], gridPaint);
            canvas.drawLine(corner[0], corner[1], along[0], along[1], gridPaint);
        }
    }

    private void drawLimitPlane(Canvas canvas, float fw, float fd, float y, float cx, float cy, float scale) {
        float[] a = project3D(-fw, y, -fd, cx, cy, scale);
        float[] b = project3D(fw, y, -fd, cx, cy, scale);
        float[] c = project3D(fw, y, fd, cx, cy, scale);
        float[] e = project3D(-fw, y, fd, cx, cy, scale);
        quadPath.reset();
        quadPath.moveTo(a[0], a[1]);
        quadPath.lineTo(b[0], b[1]);
        quadPath.lineTo(c[0], c[1]);
        quadPath.lineTo(e[0], e[1]);
        quadPath.close();
        canvas.drawPath(quadPath, limitPlanePaint);
        canvas.drawPath(quadPath, limitEdgePaint);
    }

    private void drawQuad(Canvas canvas, PointF a, PointF b, PointF c, PointF e, int color, boolean glowEdge) {
        quadPath.reset();
        quadPath.moveTo(a.x, a.y);
        quadPath.lineTo(b.x, b.y);
        quadPath.lineTo(c.x, c.y);
        quadPath.lineTo(e.x, e.y);
        quadPath.close();
        facePaint.setColor(color);
        canvas.drawPath(quadPath, facePaint);
        edgePaint.setColor(glowEdge ? 0xCCFDE68A : 0x26FFFFFF);
        canvas.drawPath(quadPath, edgePaint);
    }

    private static int adjustLight(int color, float factor) {
        int a = Color.alpha(color);
        int r = Math.max(0, Math.min(255, Math.round(Color.red(color) * factor)));
        int g = Math.max(0, Math.min(255, Math.round(Color.green(color) * factor)));
        int b = Math.max(0, Math.min(255, Math.round(Color.blue(color) * factor)));
        return Color.argb(a, r, g, b);
    }
}
