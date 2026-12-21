package com.scrollbuddy.app.utils;

import android.content.Context;
import android.os.Build;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

/**
 * Centralized accessibility-usage haptic feedback helper so vibrations fire reliably
 * even while Instagram Reels or YouTube Shorts is in the foreground.
 */
public final class HapticHelper {

    private HapticHelper() {}

    /** Hard double-thump for Dynamic Island left <-> right glide pattern interrupt. */
    public static void vibrateIslandGlideHard(Context context, PrefsHelper prefs) {
        if (!canVibrate(context, prefs)) return;
        int amp = scaledAmplitude(prefs, 255);
        int ampSoft = scaledAmplitude(prefs, 235);
        long[] timings = new long[]{0L, 95L, 55L, 130L};
        int[] amplitudes = new int[]{0, ampSoft, 0, amp};
        perform(context, VibrationEffect.createWaveform(timings, amplitudes, -1));
    }

    /** Crisp pop-out buzz when CuteBot jumps out of the Dynamic Island. */
    public static void vibratePopOut(Context context, PrefsHelper prefs) {
        if (!canVibrate(context, prefs)) return;
        int amp1 = scaledAmplitude(prefs, 185);
        int amp2 = scaledAmplitude(prefs, 245);
        long[] timings = new long[]{0L, 42L, 45L, 95L};
        int[] amplitudes = new int[]{0, amp1, 0, amp2};
        perform(context, VibrationEffect.createWaveform(timings, amplitudes, -1));
    }

    /** Rhythmic stepping buzz as CuteBot walks across the bottom of the screen. */
    public static void vibrateWalkStep(Context context, PrefsHelper prefs) {
        if (!canVibrate(context, prefs)) return;
        int amp = scaledAmplitude(prefs, 200);
        long[] timings = new long[]{0L, 40L, 85L, 45L};
        int[] amplitudes = new int[]{0, amp, 0, amp};
        perform(context, VibrationEffect.createWaveform(timings, amplitudes, -1));
    }

    /** Sharp "knock-knock" double buzz when CuteBot peeks from the left or right screen edge. */
    public static void vibrateEdgeKnock(Context context, PrefsHelper prefs) {
        if (!canVibrate(context, prefs)) return;
        int amp1 = scaledAmplitude(prefs, 225);
        int amp2 = scaledAmplitude(prefs, 255);
        long[] timings = new long[]{0L, 58L, 70L, 105L};
        int[] amplitudes = new int[]{0, amp1, 0, amp2};
        perform(context, VibrationEffect.createWaveform(timings, amplitudes, -1));
    }

    /** Bouncy thump when CuteBot lands a zigzag hop across the screen. */
    public static void vibrateHopBounce(Context context, PrefsHelper prefs) {
        if (!canVibrate(context, prefs)) return;
        int amp = scaledAmplitude(prefs, 220);
        perform(context, VibrationEffect.createOneShot(60L, amp));
    }

    /** Escalating tension pulse across the 3 Puff-Up / Almost-Burst stages (stage 1..3). */
    public static void vibratePuffTension(Context context, PrefsHelper prefs, int stage) {
        if (!canVibrate(context, prefs)) return;
        int baseAmp = stage >= 3 ? 255 : stage == 2 ? 225 : 175;
        long dur = stage >= 3 ? 135L : stage == 2 ? 90L : 55L;
        int amp = scaledAmplitude(prefs, baseAmp);
        if (stage >= 3) {
            long[] timings = new long[]{0L, 65L, 45L, 125L};
            int[] amps = new int[]{0, scaledAmplitude(prefs, 235), 0, amp};
            perform(context, VibrationEffect.createWaveform(timings, amps, -1));
        } else {
            perform(context, VibrationEffect.createOneShot(dur, amp));
        }
    }

    /** Playful quick whoosh-deflate tap when CuteBot shrinks back instead of bursting. */
    public static void vibratePuffDeflate(Context context, PrefsHelper prefs) {
        if (!canVibrate(context, prefs)) return;
        long[] timings = new long[]{0L, 32L, 40L, 28L};
        int[] amps = new int[]{0, scaledAmplitude(prefs, 175), 0, scaledAmplitude(prefs, 120)};
        perform(context, VibrationEffect.createWaveform(timings, amps, -1));
    }

    /** Lively triple-pulse zip waveform when CuteBot launches into Spin-Dash / Zoomies. */
    public static void vibrateZoomiesZip(Context context, PrefsHelper prefs) {
        if (!canVibrate(context, prefs)) return;
        int amp1 = scaledAmplitude(prefs, 195);
        int amp2 = scaledAmplitude(prefs, 235);
        int amp3 = scaledAmplitude(prefs, 255);
        long[] timings = new long[]{0L, 45L, 40L, 55L, 40L, 85L};
        int[] amps = new int[]{0, amp1, 0, amp2, 0, amp3};
        perform(context, VibrationEffect.createWaveform(timings, amps, -1));
    }

    /** Cheerful confirmation tap when the user catches/taps CuteBot. */
    public static void vibrateCatchTap(Context context, PrefsHelper prefs) {
        if (!canVibrate(context, prefs)) return;
        VibrationEffect effect = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                ? VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
                : VibrationEffect.createOneShot(25L, scaledAmplitude(prefs, 160));
        perform(context, effect);
    }

    /** Soft comforting purr when petting CuteBot on the dashboard or Companion Stage. */
    public static void vibrateSoftPurr(Context context, PrefsHelper prefs) {
        if (!canVibrate(context, prefs)) return;
        int a1 = scaledAmplitude(prefs, 95);
        int a2 = scaledAmplitude(prefs, 125);
        long[] timings = new long[]{0L, 28L, 34L, 32L, 34L, 28L};
        int[] amps = new int[]{0, a1, 0, a2, 0, a1};
        perform(context, VibrationEffect.createWaveform(timings, amps, -1));
    }

    /** Calm lub-dub heartbeat nudge for mindful pause / Wave & Sign routine. */
    public static void vibrateHeartbeat(Context context, PrefsHelper prefs) {
        if (!canVibrate(context, prefs)) return;
        int lub = scaledAmplitude(prefs, 175);
        int dub = scaledAmplitude(prefs, 225);
        long[] timings = new long[]{0L, 55L, 95L, 75L};
        int[] amps = new int[]{0, lub, 0, dub};
        perform(context, VibrationEffect.createWaveform(timings, amps, -1));
    }

    /** Single crisp low-tick for Stage 1 velocity burst or inhale pacing (API 31+ Composition). */
    public static void vibrateLowTick(Context context, PrefsHelper prefs, float scale0to1) {
        if (!canVibrate(context, prefs)) return;
        float clamped = Math.max(0.2f, Math.min(1.0f, scale0to1));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            VibrationEffect effect = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, clamped)
                    .compose();
            perform(context, effect);
        } else {
            perform(context, VibrationEffect.createOneShot(24L, scaledAmplitude(prefs, Math.round(180 * clamped))));
        }
    }

    /** Quick double-tick cue at the 3.0s-4.5s physiological sigh top-off inhale. */
    public static void vibrateSighTopOff(Context context, PrefsHelper prefs) {
        if (!canVibrate(context, prefs)) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            VibrationEffect effect = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.55f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.70f, 80)
                    .compose();
            perform(context, effect);
        } else {
            long[] t = new long[]{0L, 28L, 65L, 36L};
            int[] a = new int[]{0, scaledAmplitude(prefs, 140), 0, scaledAmplitude(prefs, 185)};
            perform(context, VibrationEffect.createWaveform(t, a, -1));
        }
    }

    /** Soft organic thud on 10s physiological sigh completion or Cooldown Dock start. */
    public static void vibrateSoftThud(Context context, PrefsHelper prefs) {
        if (!canVibrate(context, prefs)) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            VibrationEffect effect = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.40f)
                    .compose();
            perform(context, effect);
        } else {
            perform(context, VibrationEffect.createOneShot(45L, scaledAmplitude(prefs, 145)));
        }
    }

    /** Good Vibrations final-reel primer (100ms on, 100ms off, 100ms on) when landing on 1 left. */
    public static void vibrateFinalReelDoublePulse(Context context, PrefsHelper prefs) {
        if (!canVibrate(context, prefs)) return;
        int amp = scaledAmplitude(prefs, 150);
        long[] timings = new long[]{0L, 100L, 100L, 100L};
        int[] amps = new int[]{0, amp, 0, amp};
        perform(context, VibrationEffect.createWaveform(timings, amps, -1));
    }

    /** Crisp 2-beat ascending reward chime for 1-tap Mindful Exits (+15 Spark). */
    public static void vibrateSparkExitChime(Context context, PrefsHelper prefs) {
        if (!canVibrate(context, prefs)) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            VibrationEffect effect = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.5f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.8f, 65)
                    .compose();
            perform(context, effect);
        } else {
            long[] t = new long[]{0L, 26L, 60L, 34L};
            int[] a = new int[]{0, scaledAmplitude(prefs, 130), 0, scaledAmplitude(prefs, 190)};
            perform(context, VibrationEffect.createWaveform(t, a, -1));
        }
    }

    private static boolean canVibrate(Context context, PrefsHelper prefs) {
        return context != null && prefs != null && prefs.isHapticsEnabled();
    }

    private static int scaledAmplitude(PrefsHelper prefs, int baseAmplitude) {
        float scale = MindfulLogic.hapticScale(prefs.getHapticIntensity());
        return Math.max(40, Math.min(255, Math.round(baseAmplitude * scale)));
    }

    private static void perform(Context context, VibrationEffect effect) {
        try {
            Vibrator vibrator;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager vm = (VibratorManager) context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                vibrator = vm != null ? vm.getDefaultVibrator() : null;
            } else {
                vibrator = context.getSystemService(Vibrator.class);
            }
            if (vibrator == null || !vibrator.hasVibrator()) return;

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                VibrationAttributes attrs = new VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_ACCESSIBILITY)
                        .build();
                vibrator.vibrate(effect, attrs);
            } else {
                vibrator.vibrate(effect);
            }
        } catch (Exception ignored) {
        }
    }
}
