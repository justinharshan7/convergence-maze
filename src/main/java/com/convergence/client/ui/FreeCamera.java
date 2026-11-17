package com.convergence.client.ui;

import com.convergence.client.networking.*;

import java.awt.Graphics2D;

/** Follows confirmed motion inside the received tiles; the vine rim conceals the buffer edge. */
final class FreeCamera {
    static final double VISIBLE_TILES = 4.0;
    static final double RIM_TILES = 0.16;
    private static final double RECEIVED_TILES = 5.0;
    private static final double CENTRE = RECEIVED_TILES / 2;
    private static final double MAX_OFFSET = (RECEIVED_TILES - VISIBLE_TILES) / 2 + RIM_TILES;

    record Frame(double x, double y) {
        double translateX(int tile) { return (VISIBLE_TILES / 2 - x) * tile; }
        double translateY(int tile) { return (VISIBLE_TILES / 2 - y) * tile; }
    }

    private FreeCamera() {}

    // Clamp only unusual delayed snapshots; ordinary cell crossings retain the same world camera.

    static Frame follow(double worldX, double worldY, int row, int col) {
        return new Frame(clamp(worldX - col + 2), clamp(worldY - row + 2));
    }

    private static double clamp(double value) {
        return Math.max(CENTRE - MAX_OFFSET, Math.min(CENTRE + MAX_OFFSET, value));
    }

    // This opaque decorative rim is fixed to the screen, with no hidden map data beneath it.

    static void paintRim(Graphics2D graphics, int side) {
        VineViewportFrame.paint(graphics, side, side * RIM_TILES / VISIBLE_TILES);
    }
}
