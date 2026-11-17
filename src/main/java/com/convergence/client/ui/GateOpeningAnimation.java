package com.convergence.client.ui;

import com.convergence.client.networking.*;

/** Cosmetic opening starts only on a live server reward; recovered gates appear settled open. */
final class GateOpeningAnimation {
    private final java.util.Map<Integer, Long> starts = new java.util.HashMap<>();
    private static final long DURATION = 1_100_000_000L;

    void start(int gate, long now) { starts.putIfAbsent(gate, now); }
    void clear() { starts.clear(); }
    boolean active(long now) { return starts.values().stream().anyMatch(t -> now - t < DURATION); }
    double progress(int gate, long now) {
        Long start = starts.get(gate);
        if (start == null) return 1;
        double t = Math.max(0, Math.min(1, (now - start) / (double) DURATION));
        return t * t * (3 - 2 * t);
    }
}
