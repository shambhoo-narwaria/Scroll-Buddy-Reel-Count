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
    private final Paint footPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint accentDetailPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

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
    private int accessory;
    private float spin;
    private long lastTap;
    private ValueAnimator glanceAnimator, spinAnimator;
    private ValueAnimator moodAnimator;
    private float moodScale = 1f;
    private final Runnable resetHappy = () -> { excitedHappy = false; invalidate(); };
    private final android.content.BroadcastReceiver screenReceiver = new android.content.BroadcastReceiver() {
        @Override public void onReceive(Context context, android.content.Intent intent) {
            if (android.content.Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) pauseAnimations();
            else if (isShown() && getWindowVisibility() == VISIBLE) resumeAnimations();
        }
    };

    private int cachedW = -1;
    private int cachedH = -1;
    private int currentMoodTier = 0;
    private int botStyle = PrefsHelper.BOT_STYLE_PEARL;
    private boolean chargingDockMode = false;
    private boolean finalReelFlag = false;
    private boolean nightCapAuto = false;

    private boolean animationsActive = false;

    private ValueAnimator breathAnimator;
    private ValueAnimator blinkAnimator;
    private ValueAnimator watchAnimator;
    private ValueAnimator bounceAnimator;
    private ValueAnimator rippleAnimator;
    private ValueAnimator heartAnimator;
    private ValueAnimator walkAnimator;
    private ValueAnimator puffTrembleAnimator;
    private ValueAnimator zoomiesAnimator;
    private boolean walkingMode = false;
    private float walkPhase = 0f;
    private boolean peekMode = false;
    private boolean peekFromLeft = true;
    private float puffTension = 0f;
    private float puffTremblePhase = 0f;
    private float zoomiesSpinDeg = 0f;
    private int expression = com.scrollbuddy.app.utils.MindfulLogic.EXPR_NEUTRAL;
    private float exprBlend = 1f;
    private ValueAnimator exprAnimator;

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

    public void setAccessory(int value) {
        accessory = PrefsHelper.validAccessory(value);
        invalidate();
    }

    public void setBotStyle(int style) {
        style = PrefsHelper.validBotStyle(style);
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
            if (animationsActive) {
                if (moodAnimator != null) moodAnimator.cancel();
                moodAnimator = ValueAnimator.ofFloat(.94f, 1f);
                moodAnimator.setDuration(420);
                moodAnimator.setInterpolator(new OvershootInterpolator(1.4f));
                moodAnimator.addUpdateListener(a -> { moodScale = (float) a.getAnimatedValue(); invalidate(); });
                moodAnimator.start();
            }
        }
        invalidate();
    }

    public void setBreathingOverride(float scale) {
        this.breathingOverride = scale;
        invalidate();
    }

    public void setWalkingMode(boolean walking, float directionX) {
        this.walkingMode = walking;
        if (walking) {
            this.peekMode = false;
            this.lookOffsetX = Math.max(-0.55f, Math.min(0.55f, directionX * 0.45f));
            this.lookOffsetY = 0.08f;
            if (walkAnimator == null) {
                walkAnimator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2.0));
                walkAnimator.setDuration(520L);
                walkAnimator.setRepeatCount(ValueAnimator.INFINITE);
                walkAnimator.setInterpolator(new android.view.animation.LinearInterpolator());
                walkAnimator.addUpdateListener(anim -> {
                    walkPhase = (float) anim.getAnimatedValue();
                    invalidate();
                });
            }
            if (!walkAnimator.isStarted()) {
                walkAnimator.start();
            } else if (walkAnimator.isPaused()) {
                walkAnimator.resume();
            }
        } else {
            if (walkAnimator != null) {
                walkAnimator.cancel();
            }
            walkPhase = 0f;
            invalidate();
        }
    }

    public void setPeekMode(boolean peeking, boolean fromLeftEdge) {
        this.peekMode = peeking;
        this.peekFromLeft = fromLeftEdge;
        if (peeking) {
            setWalkingMode(false, 0f);
            this.lookOffsetX = fromLeftEdge ? 0.48f : -0.48f;
            this.lookOffsetY = 0.05f;
        }
        invalidate();
    }

    /**
     * Controls the "Puff-Up / Almost-Burst" tension (0f = calm, 1f = max tremble & glow).
     */
    public void setPuffTension(float tension) {
        this.puffTension = Math.max(0f, Math.min(1f, tension));
        if (this.puffTension > 0.01f) {
            setWalkingMode(false, 0f);
            this.peekMode = false;
            if (puffTrembleAnimator == null) {
                puffTrembleAnimator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2.0));
                puffTrembleAnimator.setDuration(140L);
                puffTrembleAnimator.setRepeatCount(ValueAnimator.INFINITE);
                puffTrembleAnimator.setInterpolator(new android.view.animation.LinearInterpolator());
                puffTrembleAnimator.addUpdateListener(anim -> {
                    puffTremblePhase = (float) anim.getAnimatedValue();
                    invalidate();
                });
            }
            if (!puffTrembleAnimator.isStarted()) {
                puffTrembleAnimator.start();
            } else if (puffTrembleAnimator.isPaused()) {
                puffTrembleAnimator.resume();
            }
        } else {
            if (puffTrembleAnimator != null) puffTrembleAnimator.cancel();
            puffTremblePhase = 0f;
        }
        invalidate();
    }

    /** Continuous rapid spin for the "Spin-Dash / Zoomies" skill. */
    public void setZoomiesSpin(boolean spinning) {
        if (spinning) {
            setWalkingMode(false, 0f);
            setPuffTension(0f);
            this.peekMode = false;
            if (zoomiesAnimator == null) {
                zoomiesAnimator = ValueAnimator.ofFloat(0f, 360f);
                zoomiesAnimator.setDuration(420L);
                zoomiesAnimator.setRepeatCount(ValueAnimator.INFINITE);
                zoomiesAnimator.setInterpolator(new android.view.animation.LinearInterpolator());
                zoomiesAnimator.addUpdateListener(anim -> {
                    zoomiesSpinDeg = (float) anim.getAnimatedValue();
                    invalidate();
                });
            }
            if (!zoomiesAnimator.isStarted()) {
                zoomiesAnimator.start();
            } else if (zoomiesAnimator.isPaused()) {
                zoomiesAnimator.resume();
            }
        } else {
            if (zoomiesAnimator != null) zoomiesAnimator.cancel();
            zoomiesSpinDeg = 0f;
            invalidate();
        }
    }

    /** Sets CuteBot v2's facial expression with a smooth 180ms blend transition. */
    public void setExpression(int expr) {
        int clamped = (expr >= 0 && expr <= com.scrollbuddy.app.utils.MindfulLogic.EXPR_PLEADING)
                ? expr : com.scrollbuddy.app.utils.MindfulLogic.EXPR_NEUTRAL;
        if (this.expression == clamped) return;
        this.expression = clamped;
        if (exprAnimator != null) exprAnimator.cancel();
        exprAnimator = ValueAnimator.ofFloat(0f, 1f);
        exprAnimator.setDuration(180L);
        exprAnimator.setInterpolator(new DecelerateInterpolator());
        exprAnimator.addUpdateListener(a -> {
            exprBlend = (float) a.getAnimatedValue();
            invalidate();
        });
        exprAnimator.start();
    }

    public int getExpression() {
        return expression;
    }

    public void clearBreathingOverride() {
        this.breathingOverride = -1f;
        invalidate();
    }

    /** Shows a cozy violet charging dock pad beneath CuteBot during Stage 5 Cooldown. */
    public void setChargingDockMode(boolean enabled) {
        if (this.chargingDockMode == enabled) return;
        this.chargingDockMode = enabled;
        invalidate();
    }

    /** Shows a tiny coral flag beside CuteBot when on the final daily or extension clip. */
    public void setFinalReelFlag(boolean enabled) {
        if (this.finalReelFlag == enabled) return;
        this.finalReelFlag = enabled;
        invalidate();
    }

    /** Automatically overlays the cozy Sleep Cap during the configured night window. */
    public void setNightCapAuto(boolean enabled) {
        if (this.nightCapAuto == enabled) return;
        this.nightCapAuto = enabled;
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
                        if (botStyle == PrefsHelper.BOT_STYLE_BUNNY) edgeColor = 0xFFFBCFE8;
                        if (botStyle == PrefsHelper.BOT_STYLE_FROG) edgeColor = 0xFFBBF7D0;
                        if (botStyle == PrefsHelper.BOT_STYLE_FOX) edgeColor = 0xFFFED7AA;
                        if (botStyle == PrefsHelper.BOT_STYLE_PIXEL) edgeColor = 0xFFC4B5FD;
                        if (botStyle == PrefsHelper.BOT_STYLE_MOCHI) {
                            centerColor = 0xFFFFFBF7;
                            edgeColor = 0xFFFFD6E8;
                            auraColor = 0x66FF6FA5;
                            rippleColor = 0xFFFF6FA5;
                        } else if (botStyle == PrefsHelper.BOT_STYLE_AXOLOTL) {
                            centerColor = 0xFFFFEEF6;
                            edgeColor = 0xFFFFA8CE;
                            auraColor = 0x66FF6FA5;
                            rippleColor = 0xFFE8488A;
                        } else if (botStyle == PrefsHelper.BOT_STYLE_MUSHROOM) {
                            centerColor = 0xFFFFF8EE;
                            edgeColor = 0xFFFCE2C4;
                            auraColor = 0x66FF5D6C;
                            rippleColor = 0xFFFF5D6C;
                        } else {
                            rippleColor = botStyle == PrefsHelper.BOT_STYLE_CAT
                                    ? Color.parseColor("#EC4899")
                                    : Color.parseColor("#6F4DF5");
                        }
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
        long now = android.os.SystemClock.uptimeMillis();
        if (lastTap != 0 && now - lastTap < 350 && animationsActive) {
            if (spinAnimator != null) spinAnimator.cancel();
            spinAnimator = ValueAnimator.ofFloat(0f, 360f);
            spinAnimator.setDuration(600);
            spinAnimator.setInterpolator(new OvershootInterpolator(.7f));
            spinAnimator.addUpdateListener(a -> { spin = (float) a.getAnimatedValue(); invalidate(); });
            spinAnimator.start();
        }
        lastTap = now;
        reactInternal(true);
    }

    private void reactInternal(boolean showHeartAndHappyEyes) {
        if (!animationsActive && isShown()) {
            resumeAnimations();
        }
        if (!animationsActive) return;

        excitedHappy = showHeartAndHappyEyes;
        handler.removeCallbacks(resetHappy);
        handler.postDelayed(resetHappy, showHeartAndHappyEyes ? 760L : 520L);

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
        if (glanceAnimator != null) glanceAnimator.cancel();
        final float startX = lookOffsetX;
        final float startY = lookOffsetY;
        ValueAnimator glance = ValueAnimator.ofFloat(0f, 1f);
        glanceAnimator = glance;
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
        android.os.PowerManager power = (android.os.PowerManager) getContext().getSystemService(Context.POWER_SERVICE);
        if (!isAttachedToWindow() || !isShown() || getWindowVisibility() != VISIBLE
                || (power != null && !power.isInteractive())) return;
        float animScale = android.provider.Settings.Global.getFloat(
                getContext().getContentResolver(),
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        if (animScale == 0f) return;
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
        handler.removeCallbacksAndMessages(null);
        if (glanceAnimator != null) glanceAnimator.cancel();
        if (spinAnimator != null) spinAnimator.cancel();
        if (moodAnimator != null) moodAnimator.cancel();
        moodScale = 1f;
        spin = 0f;
        excitedHappy = false;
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
        if (walkAnimator != null) {
            walkAnimator.cancel();
        }
        if (puffTrembleAnimator != null) {
            puffTrembleAnimator.cancel();
        }
        if (zoomiesAnimator != null) {
            zoomiesAnimator.cancel();
        }
        if (exprAnimator != null) {
            exprAnimator.cancel();
        }
        walkingMode = false;
        peekMode = false;
        walkPhase = 0f;
        puffTension = 0f;
        puffTremblePhase = 0f;
        zoomiesSpinDeg = 0f;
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
        android.content.IntentFilter filter = new android.content.IntentFilter();
        filter.addAction(android.content.Intent.ACTION_SCREEN_OFF);
        filter.addAction(android.content.Intent.ACTION_SCREEN_ON);
        getContext().registerReceiver(screenReceiver, filter);
        if (getVisibility() == VISIBLE) {
            resumeAnimations();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        getContext().unregisterReceiver(screenReceiver);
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
        if (isAttachedToWindow() && isShown() && getWindowVisibility() == VISIBLE) {
            resumeAnimations();
        } else {
            pauseAnimations();
        }
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE && isAttachedToWindow() && isShown()) resumeAnimations();
        else pauseAnimations();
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
        float walkBobY = walkingMode ? (float) (-Math.abs(Math.sin(walkPhase)) * minDim * 0.055f) : 0f;
        float puffJitterX = puffTension > 0.01f
                ? (float) (Math.sin(puffTremblePhase * 3.0) * minDim * 0.042f * puffTension)
                : 0f;
        float puffJitterY = puffTension > 0.01f
                ? (float) (Math.cos(puffTremblePhase * 2.0) * minDim * 0.025f * puffTension)
                : 0f;
        float exprTilt = (expression == com.scrollbuddy.app.utils.MindfulLogic.EXPR_CURIOUS) ? 5.5f * exprBlend
                : (expression == com.scrollbuddy.app.utils.MindfulLogic.EXPR_SMUG) ? -4.0f * exprBlend : 0f;
        float roamTilt = walkingMode
                ? (float) (Math.sin(walkPhase) * 8.5f)
                : (peekMode ? (peekFromLeft ? 14f : -14f) : exprTilt);

        // Soft ground shadow beneath CuteBot (squashes gently with breathing/walking lift)
        if (minDim >= 56f) {
            float liftFactor = Math.max(0.62f, 1f - Math.abs(walkBobY) / Math.max(1f, minDim * 0.14f)
                    - (breathPhase * 0.08f));
            shadowPaint.setStyle(Paint.Style.FILL);
            shadowPaint.setColor(0x282B2540);
            float shW = minDim * 0.28f * liftFactor;
            float shH = minDim * 0.055f * liftFactor;
            float shY = cy + minDim * 0.42f;
            canvas.drawOval(cx - shW, shY - shH, cx + shW, shY + shH, shadowPaint);
        }

        // Swelling warm-coral tension halo during "Puff-Up / Almost-Burst"
        if (puffTension > 0.01f) {
            ripplePaint.setStyle(Paint.Style.STROKE);
            ripplePaint.setColor(0xFFF43F5E);
            ripplePaint.setStrokeWidth(Math.max(2f, minDim * (0.03f + 0.04f * puffTension)));
            ripplePaint.setAlpha((int) (110 + 135 * puffTension));
            canvas.drawCircle(cx + puffJitterX, cy + puffJitterY, minDim * (0.43f + 0.04f * puffTension), ripplePaint);
        }

        // Cute stepping feet beneath the orb when walking across the screen
        if (walkingMode) {
            float footR = minDim * 0.068f;
            float leftLift = (float) (Math.max(0.0, Math.sin(walkPhase)) * minDim * 0.045f);
            float rightLift = (float) (Math.max(0.0, -Math.sin(walkPhase)) * minDim * 0.045f);
            float baseFootY = cy + minDim * 0.36f;
            footPaint.setStyle(Paint.Style.FILL);
            footPaint.setColor(0xD9334155);
            canvas.drawCircle(cx - minDim * 0.14f, baseFootY - leftLift, footR, footPaint);
            canvas.drawCircle(cx + minDim * 0.14f, baseFootY - rightLift, footR, footPaint);
        }

        canvas.save();
        canvas.translate(puffJitterX, walkBobY + puffJitterY);
        canvas.scale(activeScale * squashX * moodScale, activeScale * squashY * moodScale, cx, cy);
        canvas.rotate(spin + roamTilt + zoomiesSpinDeg, cx, cy);

        // 2. Soft breathing outer aura
        float auraRadius = minDim * 0.44f;
        canvas.drawCircle(cx, cy, auraRadius, auraPaint);

        float bodyRadius = minDim * (botStyle == PrefsHelper.BOT_STYLE_CAT ? 0.33f : 0.35f);

        // 3. Body silhouette by style
        drawStyleBehind(canvas, cx, cy, bodyRadius);
        if (botStyle == PrefsHelper.BOT_STYLE_CAT) {
            drawCatEars(canvas, cx, cy, bodyRadius);
            canvas.drawCircle(cx, cy + bodyRadius * 0.06f, bodyRadius, bodyPaint);
        } else if (botStyle == PrefsHelper.BOT_STYLE_CLOUD) {
            drawCloudBody(canvas, cx, cy, bodyRadius);
        } else if (botStyle == PrefsHelper.BOT_STYLE_PIXEL) {
            mouthRect.set(cx-bodyRadius, cy-bodyRadius*.85f, cx+bodyRadius, cy+bodyRadius*.85f);
            canvas.drawRoundRect(mouthRect, bodyRadius*.18f, bodyRadius*.18f, bodyPaint);
        } else if (botStyle == PrefsHelper.BOT_STYLE_MOCHI) {
            // Squishy soft wide rice-cake silhouette
            mouthRect.set(cx - bodyRadius * 1.08f, cy - bodyRadius * 0.84f,
                    cx + bodyRadius * 1.08f, cy + bodyRadius * 0.92f);
            canvas.drawRoundRect(mouthRect, bodyRadius * 0.78f, bodyRadius * 0.72f, bodyPaint);
        } else if (botStyle == PrefsHelper.BOT_STYLE_MUSHROOM) {
            // Cream face stem + punchy coral spotted toadstool cap
            mouthRect.set(cx - bodyRadius * 0.78f, cy - bodyRadius * 0.35f,
                    cx + bodyRadius * 0.78f, cy + bodyRadius * 0.92f);
            canvas.drawRoundRect(mouthRect, bodyRadius * 0.56f, bodyRadius * 0.52f, bodyPaint);
            accentDetailPaint.setStyle(Paint.Style.FILL);
            accentDetailPaint.setColor(0xFFFF5D6C);
            mouthRect.set(cx - bodyRadius * 1.12f, cy - bodyRadius * 1.06f,
                    cx + bodyRadius * 1.12f, cy + bodyRadius * 0.06f);
            canvas.drawArc(mouthRect, 180f, 180f, true, accentDetailPaint);
            accentDetailPaint.setColor(0xFFFFF8F3);
            canvas.drawCircle(cx - bodyRadius * 0.48f, cy - bodyRadius * 0.56f, bodyRadius * 0.16f, accentDetailPaint);
            canvas.drawCircle(cx + bodyRadius * 0.36f, cy - bodyRadius * 0.68f, bodyRadius * 0.13f, accentDetailPaint);
            canvas.drawCircle(cx + bodyRadius * 0.04f, cy - bodyRadius * 0.32f, bodyRadius * 0.10f, accentDetailPaint);
        } else {
            canvas.drawCircle(cx, cy, bodyRadius, bodyPaint);
        }
        drawStyleDetails(canvas, cx, cy, bodyRadius);
        drawAccessory(canvas, cx, cy, bodyRadius);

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

        if (excitedHappy || expression == com.scrollbuddy.app.utils.MindfulLogic.EXPR_HAPPY
                || expression == com.scrollbuddy.app.utils.MindfulLogic.EXPR_EXCITED) {
            drawHappyArcEye(canvas, leftEyeX, eyeY, eyeWidth);
            drawHappyArcEye(canvas, rightEyeX, eyeY, eyeWidth);
        } else if (expression == com.scrollbuddy.app.utils.MindfulLogic.EXPR_DIZZY) {
            drawDizzyEye(canvas, leftEyeX, eyeY, eyeWidth * 0.56f);
            drawDizzyEye(canvas, rightEyeX, eyeY, eyeWidth * 0.56f);
        } else {
            float exprEyeH = expression == com.scrollbuddy.app.utils.MindfulLogic.EXPR_PLEADING
                    ? currentEyeHeight * (1f + 0.18f * exprBlend) : currentEyeHeight;
            if (botStyle == PrefsHelper.BOT_STYLE_PIXEL) {
                drawPixelEye(canvas, leftEyeX, eyeY, eyeWidth, exprEyeH);
                drawPixelEye(canvas, rightEyeX, eyeY, eyeWidth, exprEyeH);
            } else {
                drawEye(canvas, leftEyeX, eyeY, eyeWidth, exprEyeH);
                drawEye(canvas, rightEyeX, eyeY, eyeWidth, exprEyeH);
            }
            if (expression == com.scrollbuddy.app.utils.MindfulLogic.EXPR_PLEADING && eyeOpenness > 0.45f) {
                // Extra shimmering puppy-eye sparkle
                canvas.drawCircle(leftEyeX + eyeWidth * 0.16f, eyeY - exprEyeH * 0.14f, eyeWidth * 0.11f, catchlightPaint);
                canvas.drawCircle(rightEyeX + eyeWidth * 0.16f, eyeY - exprEyeH * 0.14f, eyeWidth * 0.11f, catchlightPaint);
            }

            if ((currentMoodTier == 3 || expression == com.scrollbuddy.app.utils.MindfulLogic.EXPR_SLEEPY
                    || expression == com.scrollbuddy.app.utils.MindfulLogic.EXPR_SMUG) && eyeOpenness > 0.35f) {
                float lidBottom = eyeY - exprEyeH * (expression == com.scrollbuddy.app.utils.MindfulLogic.EXPR_SMUG ? 0.22f : 0.12f);
                float lidTop = eyeY - maxEyeHeight * 0.80f;
                canvas.drawRect(leftEyeX - eyeWidth, lidTop, rightEyeX + eyeWidth, lidBottom, eyelidPaint);
            } else if (currentMoodTier == 2 || expression == com.scrollbuddy.app.utils.MindfulLogic.EXPR_WORRIED) {
                browPaint.setStrokeWidth(Math.max(1.2f, bodyRadius * 0.08f));
                float browY = eyeY - maxEyeHeight * 0.72f;
                float halfB = eyeWidth * 0.55f;
                canvas.drawLine(leftEyeX - halfB, browY + bodyRadius * 0.05f,
                        leftEyeX + halfB, browY - bodyRadius * 0.04f, browPaint);
                canvas.drawLine(rightEyeX - halfB, browY - bodyRadius * 0.04f,
                        rightEyeX + halfB, browY + bodyRadius * 0.05f, browPaint);
            } else if (expression == com.scrollbuddy.app.utils.MindfulLogic.EXPR_CURIOUS) {
                browPaint.setStrokeWidth(Math.max(1.2f, bodyRadius * 0.07f));
                float browY = eyeY - maxEyeHeight * 0.78f;
                canvas.drawLine(rightEyeX - eyeWidth * 0.45f, browY,
                        rightEyeX + eyeWidth * 0.45f, browY - bodyRadius * 0.07f, browPaint);
            }
        }

        // 7. Cute mouth
        drawMouth(canvas, cx + shiftX * 0.8f, faceCenterY + bodyRadius * 0.29f + shiftY * 0.8f, bodyRadius);

        canvas.restore();

        // 8. Ambient twinkling sparkle (Pearl, Cloud, Mochi, Proud/Excited expressions)
        if ((botStyle == PrefsHelper.BOT_STYLE_PEARL || botStyle == PrefsHelper.BOT_STYLE_CLOUD
                || botStyle == PrefsHelper.BOT_STYLE_MOCHI
                || expression == com.scrollbuddy.app.utils.MindfulLogic.EXPR_PROUD
                || expression == com.scrollbuddy.app.utils.MindfulLogic.EXPR_EXCITED)
                && minDim >= 72f && currentMoodTier < 3) {
            float twinkle = 0.55f + 0.45f * breathPhase;
            sparklePaint.setAlpha((int) (220 * twinkle));
            drawSparkleStar(canvas, cx + bodyRadius * 0.96f, cy - bodyRadius * 0.82f, bodyRadius * 0.16f * twinkle);
        }

        // 9. Floating sleepy "z" when over limit (tier 3) or Sleepy expression
        if ((currentMoodTier == 3 || expression == com.scrollbuddy.app.utils.MindfulLogic.EXPR_SLEEPY) && minDim >= 72f) {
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
        if (spin > 0f && spin < 360f && minDim >= 72f) {
            sleepyTextPaint.setTextSize(bodyRadius * .28f);
            sleepyTextPaint.setAlpha(255);
            canvas.drawText("Yay!", cx, cy - bodyRadius * 1.22f, sleepyTextPaint);
        }

        // 11. Stage 5 Charging Dock pad beneath CuteBot during Cooldown
        if (chargingDockMode && minDim >= 56f) {
            float dockW = bodyRadius * 1.32f;
            float dockH = bodyRadius * 0.24f;
            float dockY = cy + bodyRadius * 0.90f;
            accentDetailPaint.setStyle(Paint.Style.FILL);
            accentDetailPaint.setColor(0xFF4C1D95);
            eyeRect.set(cx - dockW, dockY - dockH * 0.5f, cx + dockW, dockY + dockH * 0.5f);
            canvas.drawRoundRect(eyeRect, dockH * 0.5f, dockH * 0.5f, accentDetailPaint);
            float pulse = 0.55f + 0.45f * breathPhase;
            accentDetailPaint.setColor(0xFFA78BFA);
            accentDetailPaint.setAlpha((int) (140 + 110 * pulse));
            canvas.drawCircle(cx, dockY, Math.max(2f, dockH * 0.28f), accentDetailPaint);
            accentDetailPaint.setAlpha(255);
        }

        // 12. Final-Reel tiny coral flag badge (last daily or extension clip)
        if (finalReelFlag && minDim >= 36f) {
            float fx = cx + bodyRadius * 0.86f;
            float fTop = cy - bodyRadius * 0.98f;
            float fBot = cy - bodyRadius * 0.16f;
            accentDetailPaint.setStyle(Paint.Style.STROKE);
            accentDetailPaint.setStrokeWidth(Math.max(1.5f, bodyRadius * 0.07f));
            accentDetailPaint.setColor(0xFFFECDD3);
            canvas.drawLine(fx, fTop, fx, fBot, accentDetailPaint);
            accentDetailPaint.setStyle(Paint.Style.FILL);
            accentDetailPaint.setColor(0xFFF43F5E);
            earPath.reset();
            earPath.moveTo(fx, fTop);
            earPath.lineTo(fx + bodyRadius * 0.48f, fTop + bodyRadius * 0.18f);
            earPath.lineTo(fx, fTop + bodyRadius * 0.36f);
            earPath.close();
            canvas.drawPath(earPath, accentDetailPaint);
        }
    }

    private void drawStyleBehind(Canvas c, float x, float y, float r) {
        if (botStyle == PrefsHelper.BOT_STYLE_BUNNY) {
            float twitch = breathPhase * r * .10f;
            c.drawOval(x-r*.68f,y-r*1.55f+twitch,x-r*.23f,y-r*.50f,bodyPaint);
            c.drawOval(x+r*.23f,y-r*1.55f-twitch,x+r*.68f,y-r*.50f,bodyPaint);
            c.drawOval(x-r*.57f,y-r*1.38f+twitch,x-r*.34f,y-r*.69f,accentEarPaint);
            c.drawOval(x+r*.34f,y-r*1.38f-twitch,x+r*.57f,y-r*.69f,accentEarPaint);
        } else if (botStyle == PrefsHelper.BOT_STYLE_FOX) {
            drawCatEars(c,x,y-r*.12f,r);
        } else if (botStyle == PrefsHelper.BOT_STYLE_FROG) {
            c.drawCircle(x-r*.52f,y-r*.62f,r*.32f,bodyPaint);
            c.drawCircle(x+r*.52f,y-r*.62f,r*.32f,bodyPaint);
        } else if (botStyle == PrefsHelper.BOT_STYLE_PEARL) {
            ripplePaint.setStrokeWidth(Math.max(1f,r*.025f));
            ripplePaint.setAlpha(110);
            c.drawCircle(x,y,r*1.08f,ripplePaint);
        } else if (botStyle == PrefsHelper.BOT_STYLE_AXOLOTL) {
            // 3 feathery swaying gills on left & right
            accentDetailPaint.setStyle(Paint.Style.FILL);
            accentDetailPaint.setColor(0xFFE8488A);
            float sway = (breathPhase - 0.5f) * r * 0.14f;
            float[] gillY = {-0.38f, -0.05f, 0.26f};
            for (float gy : gillY) {
                c.drawOval(x - r * 1.42f, y + r * gy - r * 0.11f + sway,
                        x - r * 0.82f, y + r * gy + r * 0.11f + sway, accentDetailPaint);
                c.drawOval(x + r * 0.82f, y + r * gy - r * 0.11f - sway,
                        x + r * 1.42f, y + r * gy + r * 0.11f - sway, accentDetailPaint);
            }
        }
    }

    private void drawStyleDetails(Canvas c, float x, float y, float r) {
        if (botStyle == PrefsHelper.BOT_STYLE_FROG) {
            c.drawOval(x-r*.46f,y-r*1.04f,x+r*.46f,y-r*.83f,sparklePaint);
        } else if (botStyle == PrefsHelper.BOT_STYLE_MOCHI) {
            // Cute pink cherry leaf tucked atop the squishy mochi
            accentDetailPaint.setStyle(Paint.Style.FILL);
            accentDetailPaint.setColor(0xFF27D3A2);
            c.drawOval(x - r * 0.12f, y - r * 1.04f, x + r * 0.34f, y - r * 0.78f, accentDetailPaint);
            accentDetailPaint.setColor(0xFFFF6FA5);
            c.drawCircle(x - r * 0.08f, y - r * 0.84f, r * 0.11f, accentDetailPaint);
        } else if (botStyle == PrefsHelper.BOT_STYLE_PIXEL) {
            ripplePaint.setStrokeWidth(Math.max(1f,r*.06f));
            ripplePaint.setAlpha(180);
            mouthRect.set(x-r*.88f,y-r*.78f,x+r*.88f,y+r*.78f);
            c.drawRoundRect(mouthRect,r*.16f,r*.16f,ripplePaint);
        } else if (botStyle == PrefsHelper.BOT_STYLE_CYBER) {
            ripplePaint.setStrokeWidth(Math.max(1f,r*.025f));
            ripplePaint.setAlpha(90);
            float line = y-r*.65f+breathPhase*r*.3f;
            c.drawLine(x-r*.60f,line,x+r*.60f,line,ripplePaint);
        } else if (botStyle == PrefsHelper.BOT_STYLE_FOX) {
            c.drawCircle(x+r*1.03f,y-r*.75f+breathPhase*r*.14f,r*.13f,sparklePaint);
        }
    }

    private void drawAccessory(Canvas c, float x, float y, float r) {
        if (accessory == 1) {
            earPath.reset();
            earPath.moveTo(x-r*.38f,y-r*.90f);
            earPath.lineTo(x-r*.46f,y-r*1.23f);
            earPath.lineTo(x-r*.16f,y-r*1.08f);
            earPath.lineTo(x,y-r*1.34f);
            earPath.lineTo(x+r*.16f,y-r*1.08f);
            earPath.lineTo(x+r*.46f,y-r*1.23f);
            earPath.lineTo(x+r*.38f,y-r*.90f);
            earPath.close();
            c.drawPath(earPath,sparklePaint);
        } else if (accessory == 2) {
            c.drawOval(x-r*.35f,y-r*1.25f,x,y-r*.96f,accentEarPaint);
            c.drawOval(x,y-r*1.30f,x+r*.35f,y-r*.96f,sparklePaint);
        } else if (accessory == 3) {
            ripplePaint.setStrokeWidth(r*.09f);
            ripplePaint.setAlpha(230);
            mouthRect.set(x-r*1.02f,y-r*1.02f,x+r*1.02f,y+r*1.02f);
            c.drawArc(mouthRect,185,170,false,ripplePaint);
            c.drawOval(x-r*1.10f,y-r*.12f,x-r*.83f,y+r*.37f,accentEarPaint);
            c.drawOval(x+r*.83f,y-r*.12f,x+r*1.10f,y+r*.37f,accentEarPaint);
        } else if (accessory == 4 || (accessory == 0 && nightCapAuto)) {
            mouthRect.set(x-r*.58f,y-r*1.22f,x+r*.58f,y-r*.72f);
            c.drawArc(mouthRect,180,180,true,accentEarPaint);
            c.drawCircle(x+r*.49f,y-r*.95f,r*.12f,sparklePaint);
        } else if (accessory == 5) {
            // Cozy Scarf wrapped softly beneath the chin
            accentDetailPaint.setStyle(Paint.Style.FILL);
            accentDetailPaint.setColor(0xFFFF5D6C);
            mouthRect.set(x - r * 0.84f, y + r * 0.56f, x + r * 0.84f, y + r * 0.92f);
            c.drawRoundRect(mouthRect, r * 0.18f, r * 0.18f, accentDetailPaint);
            accentDetailPaint.setColor(0xFFFFC857);
            mouthRect.set(x + r * 0.24f, y + r * 0.72f, x + r * 0.58f, y + r * 1.18f);
            c.drawRoundRect(mouthRect, r * 0.12f, r * 0.12f, accentDetailPaint);
        } else if (accessory == 6) {
            // Tiny Round Glasses
            accentDetailPaint.setStyle(Paint.Style.STROKE);
            accentDetailPaint.setStrokeWidth(Math.max(1.5f, r * 0.065f));
            accentDetailPaint.setColor(0xFF2B2540);
            float ey = y - r * 0.05f;
            float sp = r * 0.37f;
            float gr = r * 0.24f;
            c.drawCircle(x - sp, ey, gr, accentDetailPaint);
            c.drawCircle(x + sp, ey, gr, accentDetailPaint);
            c.drawLine(x - sp + gr, ey, x + sp - gr, ey, accentDetailPaint);
        } else if (accessory == 7) {
            // Festive Party Hat
            accentDetailPaint.setStyle(Paint.Style.FILL);
            accentDetailPaint.setColor(0xFF6F4DF5);
            earPath.reset();
            earPath.moveTo(x - r * 0.42f, y - r * 0.84f);
            earPath.lineTo(x + r * 0.08f, y - r * 1.56f);
            earPath.lineTo(x + r * 0.46f, y - r * 0.80f);
            earPath.close();
            c.drawPath(earPath, accentDetailPaint);
            accentDetailPaint.setColor(0xFFFFB020);
            c.drawCircle(x + r * 0.08f, y - r * 1.58f, r * 0.14f, accentDetailPaint);
        } else if (accessory == 8) {
            // Cute Daisy Flower tucked on top-right
            float fx = x + r * 0.62f;
            float fy = y - r * 0.74f;
            float pr = r * 0.13f;
            accentDetailPaint.setStyle(Paint.Style.FILL);
            accentDetailPaint.setColor(0xFFFFFFFF);
            for (int k = 0; k < 5; k++) {
                double ang = (Math.PI * 2.0 * k) / 5.0;
                c.drawCircle(fx + (float) Math.cos(ang) * pr * 1.15f,
                        fy + (float) Math.sin(ang) * pr * 1.15f, pr, accentDetailPaint);
            }
            accentDetailPaint.setColor(0xFFFFB020);
            c.drawCircle(fx, fy, pr * 0.85f, accentDetailPaint);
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

    private void drawDizzyEye(Canvas canvas, float ex, float ey, float radius) {
        mouthPaint.setStrokeWidth(Math.max(1.4f, radius * 0.26f));
        eyeRect.set(ex - radius, ey - radius, ex + radius, ey + radius);
        canvas.drawArc(eyeRect, 0f, 300f, false, mouthPaint);
        float inner = radius * 0.48f;
        eyeRect.set(ex - inner, ey - inner, ex + inner, ey + inner);
        canvas.drawArc(eyeRect, 60f, 280f, false, mouthPaint);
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

    private void drawPixelEye(Canvas canvas, float x, float y, float w, float h) {
        canvas.drawRect(x-w*.5f, y-h*.5f, x+w*.5f, y+h*.5f, eyePaint);
        if (eyeOpenness > .45f) {
            canvas.drawRect(x-w*.32f, y-h*.35f, x-w*.02f, y-h*.05f, catchlightPaint);
        }
    }

    private void drawMouth(Canvas canvas, float mx, float my, float bodyRadius) {
        mouthPaint.setStrokeWidth(Math.max(1.1f, bodyRadius * 0.075f));
        float mw = bodyRadius * 0.21f;
        float mh = bodyRadius * 0.13f;

        if (excitedHappy || expression == com.scrollbuddy.app.utils.MindfulLogic.EXPR_HAPPY
                || expression == com.scrollbuddy.app.utils.MindfulLogic.EXPR_EXCITED
                || expression == com.scrollbuddy.app.utils.MindfulLogic.EXPR_PROUD) {
            // Big joyful smile
            mouthRect.set(mx - mw * 1.15f, my - mh * 1.1f, mx + mw * 1.15f, my + mh * 0.95f);
            canvas.drawArc(mouthRect, 15f, 150f, false, mouthPaint);
        } else if (expression == com.scrollbuddy.app.utils.MindfulLogic.EXPR_CURIOUS) {
            // Tiny curious "o"
            canvas.drawCircle(mx, my + mh * 0.1f, mw * 0.36f, mouthPaint);
        } else if (expression == com.scrollbuddy.app.utils.MindfulLogic.EXPR_DIZZY) {
            // Wavy dizzy mouth
            mouthRect.set(mx - mw, my - mh * 0.6f, mx, my + mh * 0.6f);
            canvas.drawArc(mouthRect, 0f, 180f, false, mouthPaint);
            mouthRect.set(mx, my - mh * 0.6f, mx + mw, my + mh * 0.6f);
            canvas.drawArc(mouthRect, 180f, 180f, false, mouthPaint);
        } else if (expression == com.scrollbuddy.app.utils.MindfulLogic.EXPR_SMUG) {
            // Playful half-smirk
            mouthRect.set(mx - mw * 0.6f, my - mh * 0.9f, mx + mw * 1.1f, my + mh * 0.6f);
            canvas.drawArc(mouthRect, 10f, 110f, false, mouthPaint);
        } else if (expression == com.scrollbuddy.app.utils.MindfulLogic.EXPR_PLEADING) {
            // Tiny sweet pleading pout
            mouthRect.set(mx - mw * 0.72f, my - mh * 0.1f, mx + mw * 0.72f, my + mh * 1.15f);
            canvas.drawArc(mouthRect, 205f, 130f, false, mouthPaint);
        } else if (currentMoodTier == 3 || expression == com.scrollbuddy.app.utils.MindfulLogic.EXPR_SLEEPY) {
            canvas.drawLine(mx - mw * 0.55f, my, mx + mw * 0.55f, my, mouthPaint);
        } else if (currentMoodTier == 2 || expression == com.scrollbuddy.app.utils.MindfulLogic.EXPR_WORRIED) {
            mouthRect.set(mx - mw, my - mh * 0.2f, mx + mw, my + mh * 1.4f);
            canvas.drawArc(mouthRect, 200f, 140f, false, mouthPaint);
        } else if (botStyle == PrefsHelper.BOT_STYLE_CAT || botStyle == PrefsHelper.BOT_STYLE_AXOLOTL) {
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
