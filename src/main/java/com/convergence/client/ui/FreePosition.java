package com.convergence.client.ui;

import com.convergence.client.networking.*;

/** Short interpolation between confirmed positions only; teleports never animate across the map. */
final class FreePosition {
    private static final long DURATION = 50_000_000L;
    private boolean known;
    private double fromX, fromY, toX, toY;
    private long began;

    boolean observe(double x, double y, boolean snap, long now) {
        if (known && !snap && x == toX && y == toY) return false;
        double oldX = x(now), oldY = y(now);
        boolean moved = known && Math.hypot(x - toX, y - toY) > 0.0001;
        boolean jump = !known || snap || Math.hypot(x - oldX, y - oldY) > 0.4;
        fromX = jump ? x : oldX; fromY = jump ? y : oldY;
        toX = x; toY = y;
        began = jump ? now - DURATION : now;
        known = true;
        return moved && !jump;
    }

    private double progress(long now) { return Math.max(0, Math.min(1, (now - began) / (double) DURATION)); }
    double x(long now) { return fromX + (toX - fromX) * progress(now); }
    double y(long now) { return fromY + (toY - fromY) * progress(now); }
    boolean active(long now) { return known && progress(now) < 1 && (fromX != toX || fromY != toY); }
    void stop(long now) { fromX = toX; fromY = toY; began = now - DURATION; }
}
