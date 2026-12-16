package com.scrollbuddy.app.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.scrollbuddy.app.utils.PrefsHelper;

import java.util.Random;

/**
 * Ultra-cute expressive glowing orb companion:
 * - 4 styles: Pearl (twinkling sparkles), Cozy Cat (ears + whiskers + ω mouth),
 *   Neon Cyber (obsidian visor + glowing cyan eyes), Sleepy Cloud (fluffy puffs + star)
 * - Glossy Pixar-style kawaii eyes with dual catchlights + soft bottom-iris glow
 * - Happy "^ ^" eyes + floating heart puff on reactions, floating "z" when sleepy
 * - Guided breathing scale override, scroll-tracking glance, and mood states
 */
public class CuteBotView extends View {

    private final Paint auraPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ripplePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint accentEarPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glossPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cheekPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint eyePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint eyeGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint catchlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mouthPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint browPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint eyelidPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint whiskerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sparklePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint heartPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sleepyTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF eyeRect = new RectF();
    private final RectF mouthRect = new RectF();
    private final Path earPath = new Path();
    private final Path sparklePath = new Path();

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();

    // Animation state
    private float breathScale = 1.0f;
    private float breathPhase = 0.0f;      // 0..1 continuous gentle float/twinkle
    private float breathingOverride = -1f;
    private float squashX = 1.0f;
    private float squashY = 1.0f;
    private float eyeOpenness = 1.0f;
    private float lookOffsetX = 0.0f;
    private float lookOffsetY = 0.0f;
    private float rippleProgress = 0.0f;
    private float heartProgress = 0.0f;    // 0 = hidden, 0..1 = floating heart puff
    private float limitProgress = 0.0f;
    private boolean excitedHappy = false;

    private int cachedW = -1;
    private int cachedH = -1;
    private int currentMoodTier = 0;
    private int botStyle = PrefsHelper.BOT_STYLE_PEARL;

    private boolean animationsActive = false;

    private ValueAnimator breathAnimator;
    private ValueAnimator blinkAnimator;
    private ValueAnimator watchAnimator;
    private ValueAnimator bounceAnimator;
    private ValueAnimator rippleAnimator;
    private ValueAnimator heartAnimator;

    private final Runnable blinkScheduler = new Runnable() {
        @Override
        public void run() {
            if (!animationsActive) {
                return;
            }
            triggerBlink(random.nextFloat() < 0.28f);
            long nextDelay = (currentMoodTier == 3 ? 1700L : 2300L) + random.nextInt(2400);
            handler.postDelayed(this, nextDelay);
        }
    };

    private final Runnable idleGlanceScheduler = new Runnable() {
        @Override
        public void run() {
            if (!animationsActive) {
                return;
            }
            if (watchAnimator == null || !watchAnimator.isRunning()) {
                float targetX = (random.nextFloat() - 0.5f) * 0.55f;
                float targetY = (random.nextFloat() - 0.5f) * 0.28f;
                animateGlanceTo(targetX, targetY, 360L);
            }
            long nextDelay = 2700L + random.nextInt(2900);
            handler.postDelayed(this, nextDelay);
        }
    };

    public CuteBotView(Context context) {
        super(context);
        init();
    }

    public CuteBotView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public CuteBotView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        auraPaint.setStyle(Paint.Style.FILL);
        ripplePaint.setStyle(Paint.Style.STROKE);
        bodyPaint.setStyle(Paint.Style.FILL);

        accentEarPaint.setStyle(Paint.Style.FILL);
        accentEarPaint.setColor(Color.parseColor("#FDA4AF"));

        glossPaint.setStyle(Paint.Style.FILL);
        glossPaint.setColor(Color.parseColor("#99FFFFFF"));

        cheekPaint.setStyle(Paint.Style.FILL);
        cheekPaint.setColor(Color.parseColor("#73FB7185"));

        eyePaint.setStyle(Paint.Style.FILL);
        eyeGlowPaint.setStyle(Paint.Style.FILL);
        eyeGlowPaint.setColor(Color.parseColor("#59818CF8"));

        catchlightPaint.setStyle(Paint.Style.FILL);
        catchlightPaint.setColor(Color.WHITE);

        mouthPaint.setStyle(Paint.Style.STROKE);
        mouthPaint.setStrokeCap(Paint.Cap.ROUND);

        browPaint.setStyle(Paint.Style.STROKE);
        browPaint.setStrokeCap(Paint.Cap.ROUND);

        whiskerPaint.setStyle(Paint.Style.STROKE);
        whiskerPaint.setStrokeCap(Paint.Cap.ROUND);
        whiskerPaint.setColor(Color.parseColor("#8064748B"));

        sparklePaint.setStyle(Paint.Style.FILL);
        sparklePaint.setColor(Color.parseColor("#FEF08A"));

        heartPaint.setStyle(Paint.Style.FILL);
        heartPaint.setColor(Color.parseColor("#FB7185"));

        sleepyTextPaint.setColor(Color.parseColor("#CBD5E1"));
        sleepyTextPaint.setTextAlign(Paint.Align.CENTER);
        sleepyTextPaint.setFakeBoldText(true);

        eyelidPaint.setStyle(Paint.Style.FILL);

        updateMoodColors(true);
    }

    public void setBotStyle(int style) {
        if (this.botStyle != style) {
            this.botStyle = style;
            updateMoodColors(true);
            invalidate();
        }
    }

    public void setLimitProgress(float progress) {
        this.limitProgress = Math.max(0f, progress);
        int newTier = computeMoodTier(this.limitProgress);
        if (newTier != currentMoodTier) {
            currentMoodTier = newTier;
            updateMoodColors(true);
        }
        invalidate();
    }

    public void setBreathingOverride(float scale) {
        this.breathingOverride = scale;
        invalidate();
    }

    public void clearBreathingOverride() {
        this.breathingOverride = -1f;
        invalidate();
    }

    private int computeMoodTier(float progress) {
        if (progress >= 1.0f) {
            return 3;
        } else if (progress >= 0.80f) {
            return 2;
        } else if (progress >= 0.50f) {
            return 1;
        }
        return 0;
    }

    private void updateMoodColors(boolean rebuildShader) {
        int auraColor;
        int centerColor;
        int edgeColor;
        int rippleColor;

        if (botStyle == PrefsHelper.BOT_STYLE_CYBER) {
            centerColor = Color.parseColor("#1E293B");
            edgeColor = Color.parseColor("#020617");
            int neon = currentMoodTier == 3
                    ? Color.parseColor("#FB7185")
                    : (currentMoodTier == 2 ? Color.parseColor("#FBBF24") : Color.parseColor("#22D3EE"));
            eyePaint.setColor(neon);
            eyeGlowPaint.setColor(Color.parseColor("#4DFFFFFF"));
            mouthPaint.setColor(neon);
            browPaint.setColor(neon);
            cheekPaint.setColor(Color.parseColor("#5922D3EE"));
            auraColor = currentMoodTier == 3
                    ? Color.parseColor("#66FB7185")
                    : Color.parseColor("#6622D3EE");
            rippleColor = neon;
            eyelidPaint.setColor(Color.parseColor("#0F172A"));
        } else {
            eyePaint.setColor(Color.parseColor("#0F172A"));
            eyeGlowPaint.setColor(Color.parseColor("#66818CF8"));
            mouthPaint.setColor(Color.parseColor("#0F172A"));
            browPaint.setColor(Color.parseColor("#334155"));
            cheekPaint.setColor(Color.parseColor("#73FB7185"));

            if (botStyle == PrefsHelper.BOT_STYLE_CLOUD && currentMoodTier < 2) {
                auraColor = Color.parseColor("#6638BDF8");
                centerColor = Color.parseColor("#FFFFFF");
                edgeColor = Color.parseColor("#BAE6FD");
                rippleColor = Color.parseColor("#38BDF8");
            } else {
                switch (currentMoodTier) {
                    case 3:
                        auraColor = Color.parseColor("#66F87171");
                        centerColor = Color.parseColor("#FFFFFF");
                        edgeColor = Color.parseColor("#FECDD3");
                        rippleColor = Color.parseColor("#FB7185");
                        break;
                    case 2:
                        auraColor = Color.parseColor("#66FBBF24");
                        centerColor = Color.parseColor("#FFFFFF");
                        edgeColor = Color.parseColor("#FDE68A");
                        rippleColor = Color.parseColor("#F59E0B");
                        break;
                    case 1:
                        auraColor = Color.parseColor("#66C084FC");
                        centerColor = Color.parseColor("#FFFFFF");
                        edgeColor = Color.parseColor("#E9D5FF");
                        rippleColor = Color.parseColor("#A855F7");
                        break;
                    default:
                        auraColor = botStyle == PrefsHelper.BOT_STYLE_CAT
                                ? Color.parseColor("#66F472B6")
                                : Color.parseColor("#66818CF8");
                        centerColor = Color.parseColor("#FFFFFF");
                        edgeColor = botStyle == PrefsHelper.BOT_STYLE_CAT
                                ? Color.parseColor("#FCE7F3")
                                : Color.parseColor("#E0E7FF");
                        rippleColor = botStyle == PrefsHelper.BOT_STYLE_CAT
                                ? Color.parseColor("#EC4899")
                                : Color.parseColor("#6366F1");
                        break;
                }
            }
            eyelidPaint.setColor(edgeColor);
        }

        auraPaint.setColor(auraColor);
        ripplePaint.setColor(rippleColor);

        if (rebuildShader && cachedW > 0 && cachedH > 0) {
            float cx = cachedW * 0.5f;
            float cy = cachedH * 0.5f;
            float radius = Math.min(cachedW, cachedH) * 0.40f;
            bodyPaint.setShader(new RadialGradient(
                    cx - radius * 0.25f,
                    cy - radius * 0.28f,
                    Math.max(1f, radius * 1.35f),
                    centerColor,
                    edgeColor,
                    Shader.TileMode.CLAMP
            ));
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        cachedW = w;
        cachedH = h;
        updateMoodColors(true);
    }

    /**
     * Playful scroll reaction: vertical eye-tracking glance, squash-and-stretch bounce,
     * sparkle ripple ring, and brief happy eyes.
     */
    public void reactToScroll() {
        reactInternal(false);
    }

    /**
     * Extra-cute interactive reaction when user taps the bot on Dashboard/Shield:
     * happy "^ ^" eyes + floating heart puff + bounce!
     */
    public void reactToTap() {
        reactInternal(true);
    }

    private void reactInternal(boolean showHeartAndHappyEyes) {
        if (!animationsActive && isShown()) {
            resumeAnimations();
        }

        excitedHappy = showHeartAndHappyEyes;
        handler.postDelayed(() -> {
            excitedHappy = false;
            invalidate();
        }, showHeartAndHappyEyes ? 760L : 520L);

        if (watchAnimator != null) {
            watchAnimator.cancel();
        }
        watchAnimator = ValueAnimator.ofFloat(0f, 0.80f, -0.90f, 0f);
        watchAnimator.setDuration(560L);
        watchAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        watchAnimator.addUpdateListener(anim -> {
            lookOffsetY = (float) anim.getAnimatedValue();
            lookOffsetX *= 0.82f;
            invalidate();
        });
        watchAnimator.start();

        if (bounceAnimator != null) {
            bounceAnimator.cancel();
        }
        bounceAnimator = ValueAnimator.ofFloat(0f, 1f);
        bounceAnimator.setDuration(460L);
        bounceAnimator.setInterpolator(new OvershootInterpolator(1.6f));
        bounceAnimator.addUpdateListener(anim -> {
            float t = (float) anim.getAnimatedValue();
            float wave = (float) Math.sin(t * Math.PI * 2.0) * (1f - t) * 0.15f;
            squashX = 1f - wave;
            squashY = 1f + wave;
            invalidate();
        });
        bounceAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                squashX = 1f;
                squashY = 1f;
                invalidate();
            }
        });
        bounceAnimator.start();

        if (rippleAnimator != null) {
            rippleAnimator.cancel();
        }
        rippleAnimator = ValueAnimator.ofFloat(0.01f, 1.0f);
        rippleAnimator.setDuration(480L);
        rippleAnimator.setInterpolator(new DecelerateInterpolator());
        rippleAnimator.addUpdateListener(anim -> {
            rippleProgress = (float) anim.getAnimatedValue();
            invalidate();
        });
        rippleAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                rippleProgress = 0f;
                invalidate();
            }
        });
        rippleAnimator.start();

        if (showHeartAndHappyEyes) {
            if (heartAnimator != null) {
                heartAnimator.cancel();
            }
            heartAnimator = ValueAnimator.ofFloat(0.01f, 1.0f);
            heartAnimator.setDuration(820L);
            heartAnimator.setInterpolator(new DecelerateInterpolator());
            heartAnimator.addUpdateListener(anim -> {
                heartProgress = (float) anim.getAnimatedValue();
                invalidate();
            });
            heartAnimator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    heartProgress = 0f;
                    invalidate();
                }
            });
            heartAnimator.start();
        } else {
            handler.postDelayed(() -> {
                if (animationsActive) {
                    triggerBlink(false);
                }
            }, 310L);
        }
    }

    private void animateGlanceTo(float targetX, float targetY, long durationMs) {
        final float startX = lookOffsetX;
        final float startY = lookOffsetY;
        ValueAnimator glance = ValueAnimator.ofFloat(0f, 1f);
        glance.setDuration(durationMs);
        glance.setInterpolator(new AccelerateDecelerateInterpolator());
        glance.addUpdateListener(anim -> {
            float t = (float) anim.getAnimatedValue();
            lookOffsetX = startX + (targetX - startX) * t;
            lookOffsetY = startY + (targetY - startY) * t;
            invalidate();
        });
        glance.start();
    }

    public void triggerBlink(boolean doubleBlink) {
        if (blinkAnimator != null && blinkAnimator.isRunning()) {
            return;
        }
        blinkAnimator = ValueAnimator.ofFloat(1.0f, 0.08f, 1.0f);
        blinkAnimator.setDuration(currentMoodTier == 3 ? 260L : 180L);
        blinkAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        blinkAnimator.addUpdateListener(anim -> {
            eyeOpenness = (float) anim.getAnimatedValue();
            invalidate();
        });
        if (doubleBlink) {
            blinkAnimator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    if (animationsActive) {
                        handler.postDelayed(() -> {
                            if (animationsActive) {
                                triggerBlink(false);
                            }
                        }, 105L);
                    }
                }
            });
        }
        blinkAnimator.start();
    }

    public void resumeAnimations() {
        if (animationsActive) {
            return;
        }
        animationsActive = true;

        if (breathAnimator == null) {
            breathAnimator = ValueAnimator.ofFloat(0f, 1f);
            breathAnimator.setDuration(2000L);
            breathAnimator.setRepeatCount(ValueAnimator.INFINITE);
            breathAnimator.setRepeatMode(ValueAnimator.REVERSE);
            breathAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
            breathAnimator.addUpdateListener(anim -> {
                breathPhase = (float) anim.getAnimatedValue();
                breathScale = 0.96f + 0.08f * breathPhase;
                invalidate();
            });
        }
        if (!breathAnimator.isStarted()) {
            breathAnimator.start();
        } else if (breathAnimator.isPaused()) {
            breathAnimator.resume();
        }

        handler.removeCallbacks(blinkScheduler);
        handler.removeCallbacks(idleGlanceScheduler);
        handler.postDelayed(blinkScheduler, 1200L);
        handler.postDelayed(idleGlanceScheduler, 2200L);
    }

    public void pauseAnimations() {
        animationsActive = false;
        handler.removeCallbacks(blinkScheduler);
        handler.removeCallbacks(idleGlanceScheduler);
        if (breathAnimator != null && breathAnimator.isRunning()) {
            breathAnimator.pause();
        }
        if (blinkAnimator != null) {
            blinkAnimator.cancel();
        }
        if (watchAnimator != null) {
            watchAnimator.cancel();
        }
        if (bounceAnimator != null) {
            bounceAnimator.cancel();
        }
        if (rippleAnimator != null) {
            rippleAnimator.cancel();
        }
        if (heartAnimator != null) {
            heartAnimator.cancel();
        }
        eyeOpenness = 1.0f;
        lookOffsetX = 0f;
        lookOffsetY = 0f;
        squashX = 1f;
        squashY = 1f;
        rippleProgress = 0f;
        heartProgress = 0f;
        excitedHappy = false;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (getVisibility() == VISIBLE) {
            resumeAnimations();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        pauseAnimations();
        if (breathAnimator != null) {
            breathAnimator.cancel();
            breathAnimator = null;
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(@NonNull View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == VISIBLE) {
            resumeAnimations();
        } else {
            pauseAnimations();
        }
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);

        float w = getWidth();
        float h = getHeight();
        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float minDim = Math.min(w, h);

        // 1. Expanding sparkle ripple ring
        if (rippleProgress > 0f) {
            float maxR = minDim * 0.49f;
            float startR = minDim * 0.34f;
            float currentR = startR + (maxR - startR) * rippleProgress;
            ripplePaint.setStrokeWidth(Math.max(1.5f, minDim * 0.045f * (1f - rippleProgress)));
            ripplePaint.setAlpha((int) (210 * (1f - rippleProgress)));
            canvas.drawCircle(cx, cy, currentR, ripplePaint);
        }

        float activeScale = breathingOverride > 0f ? breathingOverride : breathScale;
        canvas.save();
        canvas.scale(activeScale * squashX, activeScale * squashY, cx, cy);

        // 2. Soft breathing outer aura
        float auraRadius = minDim * 0.44f;
        canvas.drawCircle(cx, cy, auraRadius, auraPaint);

        float bodyRadius = minDim * (botStyle == PrefsHelper.BOT_STYLE_CAT ? 0.33f : 0.35f);

        // 3. Body silhouette by style
        if (botStyle == PrefsHelper.BOT_STYLE_CAT) {
            drawCatEars(canvas, cx, cy, bodyRadius);
            canvas.drawCircle(cx, cy + bodyRadius * 0.06f, bodyRadius, bodyPaint);
        } else if (botStyle == PrefsHelper.BOT_STYLE_CLOUD) {
            drawCloudBody(canvas, cx, cy, bodyRadius);
        } else {
            canvas.drawCircle(cx, cy, bodyRadius, bodyPaint);
        }

        // 4. Glossy specular highlight (or Cyber glowing visor ring)
        if (botStyle == PrefsHelper.BOT_STYLE_CYBER) {
            ripplePaint.setStrokeWidth(Math.max(1.2f, bodyRadius * 0.06f));
            ripplePaint.setAlpha(150);
            canvas.drawCircle(cx, cy, bodyRadius * 0.94f, ripplePaint);
        } else {
            canvas.drawCircle(
                    cx - bodyRadius * 0.30f,
                    cy - bodyRadius * 0.32f,
                    bodyRadius * 0.16f,
                    glossPaint
            );
        }

        float faceCenterY = cy + (botStyle == PrefsHelper.BOT_STYLE_CAT ? bodyRadius * 0.06f : 0f);
        float shiftX = lookOffsetX * bodyRadius * 0.15f;
        float shiftY = lookOffsetY * bodyRadius * 0.16f;

        // 5. Soft rosy cheeks
        float cheekOffsetX = bodyRadius * 0.55f;
        float cheekOffsetY = bodyRadius * 0.21f;
        float cheekRx = bodyRadius * 0.16f;
        float cheekRy = bodyRadius * 0.095f;
        canvas.drawOval(
                cx - cheekOffsetX - cheekRx + shiftX * 0.7f,
                faceCenterY + cheekOffsetY - cheekRy + shiftY * 0.7f,
                cx - cheekOffsetX + cheekRx + shiftX * 0.7f,
                faceCenterY + cheekOffsetY + cheekRy + shiftY * 0.7f,
                cheekPaint
        );
        canvas.drawOval(
                cx + cheekOffsetX - cheekRx + shiftX * 0.7f,
                faceCenterY + cheekOffsetY - cheekRy + shiftY * 0.7f,
                cx + cheekOffsetX + cheekRx + shiftX * 0.7f,
                faceCenterY + cheekOffsetY + cheekRy + shiftY * 0.7f,
                cheekPaint
        );

        // Cute tiny whiskers for Cozy Cat style
        if (botStyle == PrefsHelper.BOT_STYLE_CAT && minDim >= 64f) {
            drawCatWhiskers(canvas, cx + shiftX * 0.6f, faceCenterY + bodyRadius * 0.18f + shiftY * 0.6f, bodyRadius);
        }

        // 6. Kawaii Eyes (happy "^ ^" arcs when tapped, glossy oval eyes otherwise)
        float eyeSpacing = bodyRadius * 0.37f;
        float eyeY = faceCenterY - bodyRadius * 0.05f + shiftY;
        float eyeWidth = bodyRadius * 0.29f;
        float maxEyeHeight = bodyRadius * 0.42f;
        float currentEyeHeight = Math.max(bodyRadius * 0.07f, maxEyeHeight * eyeOpenness);

        float leftEyeX = cx - eyeSpacing + shiftX;
        float rightEyeX = cx + eyeSpacing + shiftX;

        if (excitedHappy) {
            drawHappyArcEye(canvas, leftEyeX, eyeY, eyeWidth);
            drawHappyArcEye(canvas, rightEyeX, eyeY, eyeWidth);
        } else {
            drawEye(canvas, leftEyeX, eyeY, eyeWidth, currentEyeHeight);
            drawEye(canvas, rightEyeX, eyeY, eyeWidth, currentEyeHeight);

            if (currentMoodTier == 3 && eyeOpenness > 0.35f) {
                float lidBottom = eyeY - currentEyeHeight * 0.12f;
                float lidTop = eyeY - maxEyeHeight * 0.80f;
                canvas.drawRect(leftEyeX - eyeWidth, lidTop, rightEyeX + eyeWidth, lidBottom, eyelidPaint);
            } else if (currentMoodTier == 2) {
                browPaint.setStrokeWidth(Math.max(1.2f, bodyRadius * 0.08f));
                float browY = eyeY - maxEyeHeight * 0.72f;
                float halfB = eyeWidth * 0.55f;
                canvas.drawLine(leftEyeX - halfB, browY + bodyRadius * 0.05f,
                        leftEyeX + halfB, browY - bodyRadius * 0.04f, browPaint);
                canvas.drawLine(rightEyeX - halfB, browY - bodyRadius * 0.04f,
                        rightEyeX + halfB, browY + bodyRadius * 0.05f, browPaint);
            }
        }

        // 7. Cute mouth
        drawMouth(canvas, cx + shiftX * 0.8f, faceCenterY + bodyRadius * 0.29f + shiftY * 0.8f, bodyRadius);

        canvas.restore();

        // 8. Ambient twinkling sparkle (Pearl & Cloud styles on larger views)
        if ((botStyle == PrefsHelper.BOT_STYLE_PEARL || botStyle == PrefsHelper.BOT_STYLE_CLOUD)
                && minDim >= 72f && currentMoodTier < 3) {
            float twinkle = 0.55f + 0.45f * breathPhase;
            sparklePaint.setAlpha((int) (220 * twinkle));
            drawSparkleStar(canvas, cx + bodyRadius * 0.96f, cy - bodyRadius * 0.82f, bodyRadius * 0.16f * twinkle);
        }

        // 9. Floating sleepy "z" when over limit (tier 3)
        if (currentMoodTier == 3 && minDim >= 72f) {
            sleepyTextPaint.setTextSize(bodyRadius * 0.36f);
            sleepyTextPaint.setAlpha((int) (130 + 110 * breathPhase));
            float zY = cy - bodyRadius * (0.85f + 0.22f * breathPhase);
            canvas.drawText("z", cx + bodyRadius * 0.92f, zY, sleepyTextPaint);
        }

        // 10. Floating cute heart puff when tapped
        if (heartProgress > 0f && minDim >= 64f) {
            heartPaint.setAlpha((int) (255 * (1f - heartProgress)));
            float hx = cx + bodyRadius * 0.70f;
            float hy = cy - bodyRadius * (0.75f + 0.50f * heartProgress);
            float hs = bodyRadius * (0.20f + 0.10f * heartProgress);
            drawTinyHeart(canvas, hx, hy, hs);
        }
    }

    private void drawCatEars(Canvas canvas, float cx, float cy, float r) {
        earPath.reset();
        earPath.moveTo(cx - r * 0.82f, cy - r * 0.25f);
        earPath.lineTo(cx - r * 0.68f, cy - r * 1.12f);
        earPath.lineTo(cx - r * 0.12f, cy - r * 0.72f);
        earPath.close();
        canvas.drawPath(earPath, bodyPaint);

        earPath.reset();
        earPath.moveTo(cx - r * 0.70f, cy - r * 0.42f);
        earPath.lineTo(cx - r * 0.62f, cy - r * 0.90f);
        earPath.lineTo(cx - r * 0.28f, cy - r * 0.68f);
        earPath.close();
        canvas.drawPath(earPath, accentEarPaint);

        earPath.reset();
        earPath.moveTo(cx + r * 0.82f, cy - r * 0.25f);
        earPath.lineTo(cx + r * 0.68f, cy - r * 1.12f);
        earPath.lineTo(cx + r * 0.12f, cy - r * 0.72f);
        earPath.close();
        canvas.drawPath(earPath, bodyPaint);

        earPath.reset();
        earPath.moveTo(cx + r * 0.70f, cy - r * 0.42f);
        earPath.lineTo(cx + r * 0.62f, cy - r * 0.90f);
        earPath.lineTo(cx + r * 0.28f, cy - r * 0.68f);
        earPath.close();
        canvas.drawPath(earPath, accentEarPaint);
    }

    private void drawCatWhiskers(Canvas canvas, float cx, float cy, float r) {
        whiskerPaint.setStrokeWidth(Math.max(1f, r * 0.045f));
        // Left whiskers
        canvas.drawLine(cx - r * 0.72f, cy - r * 0.03f, cx - r * 1.02f, cy - r * 0.10f, whiskerPaint);
        canvas.drawLine(cx - r * 0.72f, cy + r * 0.08f, cx - r * 1.00f, cy + r * 0.14f, whiskerPaint);
        // Right whiskers
        canvas.drawLine(cx + r * 0.72f, cy - r * 0.03f, cx + r * 1.02f, cy - r * 0.10f, whiskerPaint);
        canvas.drawLine(cx + r * 0.72f, cy + r * 0.08f, cx + r * 1.00f, cy + r * 0.14f, whiskerPaint);
    }

    private void drawCloudBody(Canvas canvas, float cx, float cy, float r) {
        canvas.drawCircle(cx, cy + r * 0.08f, r * 0.92f, bodyPaint);
        canvas.drawCircle(cx - r * 0.56f, cy + r * 0.22f, r * 0.56f, bodyPaint);
        canvas.drawCircle(cx + r * 0.56f, cy + r * 0.22f, r * 0.56f, bodyPaint);
        canvas.drawCircle(cx - r * 0.36f, cy - r * 0.34f, r * 0.52f, bodyPaint);
        canvas.drawCircle(cx + r * 0.36f, cy - r * 0.34f, r * 0.52f, bodyPaint);
    }

    private void drawHappyArcEye(Canvas canvas, float ex, float ey, float eyeWidth) {
        mouthPaint.setStrokeWidth(Math.max(1.5f, eyeWidth * 0.24f));
        float halfW = eyeWidth * 0.54f;
        eyeRect.set(ex - halfW, ey - halfW * 0.5f, ex + halfW, ey + halfW * 0.9f);
        canvas.drawArc(eyeRect, 200f, 140f, false, mouthPaint);
    }

    private void drawEye(Canvas canvas, float ex, float ey, float eyeWidth, float eyeHeight) {
        float halfW = eyeWidth * 0.5f;
        float halfH = eyeHeight * 0.5f;
        eyeRect.set(ex - halfW, ey - halfH, ex + halfW, ey + halfH);
        float cornerRadius = Math.min(halfW, halfH);
        canvas.drawRoundRect(eyeRect, cornerRadius, cornerRadius, eyePaint);

        if (eyeOpenness > 0.45f) {
            // Soft bottom-iris glossy reflection
            canvas.drawCircle(ex, ey + halfH * 0.42f, halfW * 0.48f, eyeGlowPaint);
            // Primary sparkle catchlight
            float r1 = eyeWidth * 0.22f;
            canvas.drawCircle(ex - halfW * 0.24f, ey - halfH * 0.34f, r1, catchlightPaint);
            // Tiny secondary sparkle
            float r2 = eyeWidth * 0.10f;
            canvas.drawCircle(ex + halfW * 0.26f, ey + halfH * 0.26f, r2, catchlightPaint);
        }
    }

    private void drawMouth(Canvas canvas, float mx, float my, float bodyRadius) {
        mouthPaint.setStrokeWidth(Math.max(1.1f, bodyRadius * 0.075f));
        float mw = bodyRadius * 0.21f;
        float mh = bodyRadius * 0.13f;

        if (excitedHappy) {
            // Big joyful smile
            mouthRect.set(mx - mw * 1.15f, my - mh * 1.1f, mx + mw * 1.15f, my + mh * 0.95f);
            canvas.drawArc(mouthRect, 15f, 150f, false, mouthPaint);
        } else if (currentMoodTier == 3) {
            canvas.drawLine(mx - mw * 0.55f, my, mx + mw * 0.55f, my, mouthPaint);
        } else if (currentMoodTier == 2) {
            mouthRect.set(mx - mw, my - mh * 0.2f, mx + mw, my + mh * 1.4f);
            canvas.drawArc(mouthRect, 200f, 140f, false, mouthPaint);
        } else if (botStyle == PrefsHelper.BOT_STYLE_CAT) {
            // Cute "ω" cat mouth
            mouthRect.set(mx - mw * 1.15f, my - mh * 0.9f, mx, my + mh * 0.7f);
            canvas.drawArc(mouthRect, 10f, 160f, false, mouthPaint);
            mouthRect.set(mx, my - mh * 0.9f, mx + mw * 1.15f, my + mh * 0.7f);
            canvas.drawArc(mouthRect, 10f, 160f, false, mouthPaint);
        } else {
            mouthRect.set(mx - mw, my - mh * 1.1f, mx + mw, my + mh * 0.6f);
            canvas.drawArc(mouthRect, 20f, 140f, false, mouthPaint);
        }
    }

    private void drawSparkleStar(Canvas canvas, float sx, float sy, float r) {
        sparklePath.reset();
        sparklePath.moveTo(sx, sy - r);
        sparklePath.quadTo(sx, sy, sx + r, sy);
        sparklePath.quadTo(sx, sy, sx, sy + r);
        sparklePath.quadTo(sx, sy, sx - r, sy);
        sparklePath.quadTo(sx, sy, sx, sy - r);
        sparklePath.close();
        canvas.drawPath(sparklePath, sparklePaint);
    }

    private void drawTinyHeart(Canvas canvas, float hx, float hy, float s) {
        canvas.drawCircle(hx - s * 0.35f, hy - s * 0.2f, s * 0.42f, heartPaint);
        canvas.drawCircle(hx + s * 0.35f, hy - s * 0.2f, s * 0.42f, heartPaint);
        earPath.reset();
        earPath.moveTo(hx - s * 0.74f, hy - s * 0.04f);
        earPath.lineTo(hx, hy + s * 0.80f);
        earPath.lineTo(hx + s * 0.74f, hy - s * 0.04f);
        earPath.close();
        canvas.drawPath(earPath, heartPaint);
    }
}
