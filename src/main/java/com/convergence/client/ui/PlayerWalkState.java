package com.convergence.client.ui;

import com.convergence.client.networking.*;

/** Short cosmetic walk pulses driven only by confirmed adjacent positions. */
final class PlayerWalkState {
    private static final long FRAME_NANOS = 110_000_000L;
    private static final long TAIL_NANOS = 220_000_000L;
    private boolean known, moving;
    private int row, col;
    private long started, until;

    // Repeated views preserve the current pulse; snaps always stop it immediately.

    void observe(int nextRow, int nextCol, boolean snap, long now) {
        int distance = Math.abs(nextRow - row) + Math.abs(nextCol - col);
        if (known && !snap && distance == 1) {
            if (!active(now)) started = now;
            moving = true;
            until = now + TAIL_NANOS;
        } else if (!known || snap || distance > 1) {
            stop();
        }
        known = true;
        row = nextRow;
        col = nextCol;
    }

    void step(long now) {
        if (!active(now)) started = now;
        moving = true;
        until = now + TAIL_NANOS;
    }

    boolean active(long now) {
        return moving && now >= started && now < until;
    }

    int frame(long now) {
        return active(now) ? (int) ((now - started) / FRAME_NANOS % 2) : -1;
    }

    void stop() {
        moving = false;
    }
}
