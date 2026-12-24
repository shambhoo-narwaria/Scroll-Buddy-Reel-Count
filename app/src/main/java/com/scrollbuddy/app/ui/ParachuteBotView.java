package com.scrollbuddy.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;

/** CuteBot with a deployable canopy, used only by the roaming overlay. */
public class ParachuteBotView extends CuteBotView {
    private final Paint canopy = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cord = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stitching = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path outline = new Path();
    private final Path panelPath = new Path();
    private float deployment;
    private float sway;
    private float shaderWidth;
    private LinearGradient canopyGradient;

    public ParachuteBotView(Context context) { super(context); initCanopy(); }
    public ParachuteBotView(Context context, AttributeSet attrs) { super(context, attrs); initCanopy(); }
    public ParachuteBotView(Context context, AttributeSet attrs, int style) { super(context, attrs, style); initCanopy(); }

    private void initCanopy() {
        cord.setColor(0xFFE2E8F0);
        cord.setStyle(Paint.Style.STROKE);
        cord.setStrokeCap(Paint.Cap.ROUND);
        stitching.setStyle(Paint.Style.STROKE);
        stitching.setStrokeCap(Paint.Cap.ROUND);
    }

    /** Deployment runs from folded to fully open; sway is a signed value from -1 to 1. */
    public void setFlightState(float deployment, float sway) {
        this.deployment = Math.max(0f, Math.min(1f, deployment));
        this.sway = Math.max(-1f, Math.min(1f, sway));
        invalidate();
    }

    public float getFlightDeployment() { return deployment; }

    /** The roaming bot hangs beneath its canopy instead of running in midair. */
    @Override public void setWalkingMode(boolean walking, float directionX) {
        super.setWalkingMode(false, 0f);
    }

    @Override protected void onDraw(Canvas canvas) {
        float width = getWidth();
        float extra = Math.max(0f, getHeight() - width);
        if (width <= 0 || extra <= 0) { super.onDraw(canvas); return; }

        // The base bot is drawn in a square at the bottom of the flight view.
        float botCenter = extra + width * 0.5f;
        if (deployment > 0.01f) drawCanopy(canvas, width, botCenter);
        canvas.save();
        canvas.rotate(sway * deployment * 5f, width * 0.5f, botCenter);
        canvas.translate(0f, extra * 0.5f);
        super.onDraw(canvas);
        canvas.restore();
    }

    private void drawCanopy(Canvas canvas, float width, float botCenter) {
        float cx = width * (0.5f + sway * 0.025f * deployment);
        float anchorY = botCenter - width * 0.28f;
        float half = width * 0.47f * deployment;
        float baseY = anchorY - width * 0.25f * deployment;
        float dome = width * 0.33f * deployment;
        cord.setStrokeWidth(Math.max(1f, width * 0.017f));
        cord.setAlpha(Math.round(255 * deployment));
        for (int i = 0; i <= 4; i++) {
            float x = cx - half + 2 * half * i / 4f;
            float endX = width * 0.5f + (i - 2) * width * 0.045f;
            canvas.drawLine(x, baseY, endX, anchorY + width * 0.035f, cord);
        }
        outline.reset();
        outline.moveTo(cx - half, baseY);
        outline.cubicTo(cx - half * 0.88f, baseY - dome * 1.2f,
                cx + half * 0.88f, baseY - dome * 1.2f, cx + half, baseY);
        for (int i = 0; i < 4; i++) {
            float right = cx + half - 2 * half * i / 4f;
            float left = cx + half - 2 * half * (i + 1) / 4f;
            outline.quadTo((right + left) * 0.5f, baseY + width * 0.065f * deployment, left, baseY);
        }
        outline.close();
        canopy.setStyle(Paint.Style.FILL);
        canopy.setColor(0xFFFF8A80);
        canopy.setAlpha(Math.round(255 * deployment));
        canvas.drawPath(outline, canopy);
        canvas.save();
        canvas.clipPath(outline);
        if (shaderWidth != width) {
            shaderWidth = width;
            canopyGradient = new LinearGradient(0, 0, width, 0,
                    new int[]{0xFFFF647C, 0xFFFFC58A, 0xFFFF647C}, null, Shader.TileMode.CLAMP);
        }
        canopy.setShader(canopyGradient);
        canvas.drawPath(outline, canopy);
        canopy.setShader(null);
        canopy.setColor(0xFFFFF1D6);
        canopy.setAlpha(Math.round(235 * deployment));
        for (int i = -1; i <= 1; i += 2) {
            Path panel = panelPath;
            panel.reset();
            panel.moveTo(cx + i * half * 0.19f, baseY - dome * 1.1f);
            panel.quadTo(cx + i * half * 0.66f, baseY - dome * 0.5f, cx + i * half * 0.7f, baseY + width * .07f);
            panel.lineTo(cx + i * half * 0.30f, baseY + width * .07f);
            panel.quadTo(cx + i * half * 0.28f, baseY - dome * 0.55f, cx + i * half * 0.19f, baseY - dome * 1.1f);
            panel.close();
            canvas.drawPath(panel, canopy);
        }
        canvas.restore();
        // Curved panel seams and a central vent give the canopy depth as it banks.
        stitching.setColor(0xFFB94F63);
        stitching.setAlpha(Math.round(150 * deployment));
        stitching.setStrokeWidth(Math.max(1f, width * .012f));
        for (int i = -1; i <= 1; i += 2) {
            panelPath.reset();
            panelPath.moveTo(cx + i * half * .12f, baseY - dome * .88f);
            panelPath.quadTo(cx + i * half * .42f, baseY - dome * .48f,
                    cx + i * half * .48f, baseY + width * .025f * deployment);
            canvas.drawPath(panelPath, stitching);
        }
        stitching.setColor(0xFFFFE6C6);
        stitching.setAlpha(Math.round(235 * deployment));
        canvas.drawArc(cx - half * .19f, baseY - dome * .88f,
                cx + half * .19f, baseY - dome * .63f, 195f, 150f, false, stitching);
        cord.setColor(0xFFFFD9C7);
        cord.setAlpha(Math.round(255 * deployment));
        cord.setStrokeWidth(Math.max(1f, width * 0.012f));
        canvas.drawPath(outline, cord);
        cord.setColor(0xFFE2E8F0);
    }
}
