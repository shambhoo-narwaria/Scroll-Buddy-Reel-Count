package com.scrollbuddy.app.utils;

/** Counts stable transitions, including revisits. Transient identities never count. */
public final class ShortPageTracker {
    public static final long SETTLE_MS = 150;
    private String settled = "";
    private String pending = "";
    private long since;

    public void reset() { settled = ""; pending = ""; since = 0; }

    public boolean observe(String identity, long now) {
        if (identity == null || identity.isEmpty() || identity.equals(settled)) {
            pending = "";
            return false;
        }
        if (!identity.equals(pending)) {
            pending = identity;
            since = now;
            return false;
        }
        if (now - since < SETTLE_MS) return false;
        boolean count = !settled.isEmpty();
        settled = identity;
        pending = "";
        return count;
    }

    public boolean hasPending() { return !pending.isEmpty(); }
    public long remaining(long now) { return Math.max(1, SETTLE_MS - (now - since)); }
}
