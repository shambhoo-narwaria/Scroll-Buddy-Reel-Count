package com.scrollbuddy.app.utils;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 100% offline Discounted Thompson Sampling + HeartSteps Dosage Penalty bandit
 * persisted in local SharedPreferences (~1 KB).
 *
 * Equations (§2.4):
 * - Cold-start priors: alpha = 1.5, beta = 1.5, dosage = 0.0
 * - Score_i(n) = Beta(alpha_i, beta_i) - 0.12 * dosage_i - 1.0 * I(n - lastShown <= 1)
 * - Composite reward: r = 0.25 * tapped + 0.75 * sustained_exit_180s
 * - Discounted posterior (gamma = 0.90): alpha <- 1 + gamma*(alpha - 1) + r
 * - Recursive dosage (lambda = 0.70): dosage_i <- lambda * dosage_i + I(i == chosen)
 */
public final class ReplacementBandit {

    private static final String PREFS_NAME = "scrollbuddy_replacement_bandit";
    public static final double GAMMA = 0.90;
    public static final double LAMBDA = 0.70;
    public static final double ETA = 0.12;
    private static final double INIT_ALPHA = 1.5;
    private static final double INIT_BETA = 1.5;

    private final SharedPreferences prefs;
    private final Random rng;

    public ReplacementBandit(Context context) {
        this(context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE), new Random());
    }

    public ReplacementBandit(SharedPreferences prefs, Random rng) {
        this.prefs = prefs;
        this.rng = rng != null ? rng : new Random();
    }

    public boolean isOptedOut(String itemId) {
        return prefs.getBoolean("optout_" + itemId, false);
    }

    public void optOut(String itemId) {
        if (itemId != null && !itemId.isEmpty()) {
            prefs.edit().putBoolean("optout_" + itemId, true).apply();
        }
    }

    public void undoOptOut(String itemId) {
        if (itemId != null && !itemId.isEmpty()) {
            prefs.edit().remove("optout_" + itemId).apply();
        }
    }

    public void resetOptOuts() {
        SharedPreferences.Editor ed = prefs.edit();
        for (String key : prefs.getAll().keySet()) {
            if (key.startsWith("optout_")) ed.remove(key);
        }
        ed.apply();
    }

    /** Picks up to 2 top-scoring non-opted-out replacements (Primary + Secondary) and updates dosage. */
    public List<ReplacementCatalog.Item> pickTopTwo(
            String triggerId,
            List<ReplacementCatalog.Item> pool,
            boolean recordImpression
    ) {
        List<ReplacementCatalog.Item> active = new ArrayList<>();
        if (pool != null) {
            for (ReplacementCatalog.Item item : pool) {
                if (!isOptedOut(item.id)) active.add(item);
            }
        }
        if (active.isEmpty() && pool != null && !pool.isEmpty()) {
            active.addAll(pool); // fallback if user hid everything
        }
        if (active.isEmpty()) return active;

        int step = prefs.getInt("step_" + triggerId, 0) + 1;
        ReplacementCatalog.Item best1 = null;
        ReplacementCatalog.Item best2 = null;
        double score1 = Double.NEGATIVE_INFINITY;
        double score2 = Double.NEGATIVE_INFINITY;

        for (ReplacementCatalog.Item item : active) {
            String k = triggerId + "_" + item.id;
            double alpha = prefs.getFloat("a_" + k, (float) INIT_ALPHA);
            double beta = prefs.getFloat("b_" + k, (float) INIT_BETA);
            double dosage = prefs.getFloat("x_" + k, 0f);
            int lastShown = prefs.getInt("ls_" + k, -99);

            double sample = sampleBeta(alpha, beta, rng);
            double altPenalty = (step - lastShown <= 1 && active.size() > 2) ? 1.0 : 0.0;
            double score = sample - (ETA * dosage) - altPenalty;

            if (score > score1) {
                best2 = best1;
                score2 = score1;
                best1 = item;
                score1 = score;
            } else if (score > score2) {
                best2 = item;
                score2 = score;
            }
        }

        List<ReplacementCatalog.Item> chosen = new ArrayList<>(2);
        if (best1 != null) chosen.add(best1);
        if (best2 != null) chosen.add(best2);

        if (recordImpression && best1 != null) {
            SharedPreferences.Editor ed = prefs.edit();
            ed.putInt("step_" + triggerId, step);
            for (ReplacementCatalog.Item item : active) {
                String k = triggerId + "_" + item.id;
                double prevX = prefs.getFloat("x_" + k, 0f);
                boolean isPrimary = item.id.equals(best1.id);
                double nextX = LAMBDA * prevX + (isPrimary ? 1.0 : 0.0);
                ed.putFloat("x_" + k, (float) nextX);
                if (isPrimary) {
                    ed.putInt("ls_" + k, step);
                }
            }
            ed.apply();
        }
        return chosen;
    }

    /** Computes composite reward r = 0.25*tapped + 0.75*sustainedExit and updates discounted Beta posterior. */
    public void recordOutcome(String triggerId, String itemId, boolean tapped, boolean sustainedExit180s) {
        if (triggerId == null || itemId == null || itemId.isEmpty()) return;
        double r = computeCompositeReward(tapped, sustainedExit180s);
        String k = triggerId + "_" + itemId;
        double oldA = prefs.getFloat("a_" + k, (float) INIT_ALPHA);
        double oldB = prefs.getFloat("b_" + k, (float) INIT_BETA);
        double newA = 1.0 + GAMMA * (oldA - 1.0) + r;
        double newB = 1.0 + GAMMA * (oldB - 1.0) + (1.0 - r);
        prefs.edit()
                .putFloat("a_" + k, (float) newA)
                .putFloat("b_" + k, (float) newB)
                .apply();
    }

    public static double computeCompositeReward(boolean tapped, boolean sustainedExit180s) {
        return (tapped ? 0.25 : 0.0) + (sustainedExit180s ? 0.75 : 0.0);
    }

    /** Pure-Java Beta(alpha, beta) sampler using Marsaglia-Tsang Gamma generation. */
    public static double sampleBeta(double alpha, double beta, Random rng) {
        double x = sampleGamma(Math.max(0.1, alpha), rng);
        double y = sampleGamma(Math.max(0.1, beta), rng);
        double sum = x + y;
        return sum > 0.0 ? (x / sum) : 0.5;
    }

    private static double sampleGamma(double shape, Random rng) {
        if (shape < 1.0) {
            double u = Math.max(1e-9, rng.nextDouble());
            return sampleGamma(shape + 1.0, rng) * Math.pow(u, 1.0 / shape);
        }
        double d = shape - 1.0 / 3.0;
        double c = 1.0 / Math.sqrt(9.0 * d);
        for (int iter = 0; iter < 64; iter++) {
            double x = rng.nextGaussian();
            double v = 1.0 + c * x;
            if (v <= 0.0) continue;
            v = v * v * v;
            double u = rng.nextDouble();
            if (u < 1.0 - 0.0331 * (x * x) * (x * x)) return d * v;
            if (Math.log(Math.max(1e-9, u)) < 0.5 * x * x + d * (1.0 - v + Math.log(v))) return d * v;
        }
        return d;
    }
}
