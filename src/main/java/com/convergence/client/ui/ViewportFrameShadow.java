package com.convergence.client.ui;

import com.convergence.client.networking.*;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

/** OWNER: Harshan. A weak screen-frame shadow only beside actual decorative brick margins. */
final class ViewportFrameShadow {
    static final int LEFT = 1, RIGHT = 2, TOP = 4, BOTTOM = 8;
    private static final double OPACITY = 0.10, WIDTH_IN_TILES = 0.045;

    private ViewportFrameShadow() {}

    static int visibleEdges(int width, int height, Rectangle2D square) {
        return (square.getX() > 0 ? LEFT : 0) | (square.getMaxX() < width ? RIGHT : 0)
                | (square.getY() > 0 ? TOP : 0) | (square.getMaxY() < height ? BOTTOM : 0);
    }

    // Maximum coverage avoids stacking at frame corners; the low opacity limits contact overlap.

    static void paint(Graphics2D graphics, int side, int tile, int edges) {
        if (edges == 0) return;
        double reach = tile * WIDTH_IN_TILES;
        BufferedImage image = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB_PRE);
        for (int y = 0; y < side; y++) for (int x = 0; x < side; x++) {
            double distance = Double.POSITIVE_INFINITY;
            if ((edges & LEFT) != 0) distance = Math.min(distance, x + 0.5);
            if ((edges & RIGHT) != 0) distance = Math.min(distance, side - x - 0.5);
            if ((edges & TOP) != 0) distance = Math.min(distance, y + 0.5);
            if ((edges & BOTTOM) != 0) distance = Math.min(distance, side - y - 0.5);
            double t = Math.min(1, distance / reach);
            int alpha = (int) Math.round(OPACITY * (1 - t * t * (3 - 2 * t)) * 255);
            if (alpha > 0) image.setRGB(x, y, (alpha << 24) | 0x141516);
        }
        Graphics2D frame = (Graphics2D) graphics.create();
        try {
            frame.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            frame.drawImage(image, 0, 0, null);
        } finally {
            frame.dispose();
        }
    }
}
