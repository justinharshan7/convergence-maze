package com.convergence.client.ui;

import com.convergence.client.networking.*;

/** Cosmetic direction only; never changes authoritative movement. */
enum PlayerFacing {
    DOWN(0), UP(1), LEFT(2), RIGHT(3);

    final int cell;

    PlayerFacing(int cell) {
        this.cell = cell;
    }

    // Only adjacent confirmed steps describe a direction; teleports retain the old pose.

    static PlayerFacing afterStep(PlayerFacing previous, int dr, int dc) {
        if (Math.abs(dr) + Math.abs(dc) != 1) return previous;
        if (dr < 0) return UP;
        if (dr > 0) return DOWN;
        return dc < 0 ? LEFT : RIGHT;
    }
}
