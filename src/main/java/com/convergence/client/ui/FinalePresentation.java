package com.convergence.client.ui;

import com.convergence.client.networking.*;

/** Cosmetic timeline follows authoritative progress; restore settles without replaying effects. */
final class FinalePresentation {
    static final int VICTORY_HOLD_MS = 6500;
    private int completed;
    private double from;
    private long fillStarted;
    private long wonAt;

    void update(int value, boolean animate, long now) {
        int next = Math.max(0, Math.min(3, value));
        if (!animate) {
            completed = next; from = next / 3.0; fillStarted = 0; wonAt = 0;
            return;
        }
        if (next <= completed) return;
        from = fill(now);
        completed = next;
        fillStarted = now;
        if (next == 3) wonAt = now;
    }

    double fill(long now) {
        double target = completed / 3.0;
        if (fillStarted == 0) return target;
        return from + (target - from) * ease((now - fillStarted) / 800_000_000.0);
    }

    void openGate(boolean animate, long now) { wonAt = animate ? now : 0; }

    double gate(long now) {
        if (completed < 3) return 0;
        return wonAt == 0 ? 1 : ease((now - wonAt - 850_000_000L) / 1_800_000_000.0);
    }

    boolean active(long now) {
        return fillStarted != 0 && now - fillStarted < 800_000_000L
                || wonAt != 0 && now - wonAt < 2_650_000_000L;
    }

    private static double ease(double value) {
        double t = Math.max(0, Math.min(1, value));
        return t * t * (3 - 2 * t);
    }
}
