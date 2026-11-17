package com.convergence.client.ui;

import com.convergence.client.networking.*;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;

/** Fixed foliage hides the camera buffer without showing a surrounding stone wall. */
final class VineViewportFrame {
    private VineViewportFrame() {}

    static void paint(Graphics2D graphics, int side, double width) {
        Graphics2D foliage = (Graphics2D) graphics.create();
        try {
            foliage.clip(new Rectangle2D.Double(0, 0, side, side));
            foliage.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            Area rim = new Area(new Rectangle2D.Double(0, 0, side, side));
            rim.subtract(new Area(new Rectangle2D.Double(width, width,
                    side - 2 * width, side - 2 * width)));
            EnvironmentTextures.paint(foliage, EnvironmentTextures.Material.GRASS,
                    new Rectangle2D.Double(0, 0, side / 2.0, side / 2.0), rim);
            foliage.setColor(new Color(3, 16, 9, 85));
            foliage.fill(rim);

            // Reuse the garden's winding stems and mixed leaves, scaled to a narrow edge.

            double scale = width / 42;
            foliage.scale(scale, scale);
            double length = side / scale;
            GardenFramePainter.edge(foliage, 0, 0, length, 1, false, 471);
            GardenFramePainter.edge(foliage, length, 0, length, -1, false, 820);
            // Horizontal stems run left from their start: anchor at the right-hand corner.

            GardenFramePainter.edge(foliage, 0, length, length, 1, true, 621);
            GardenFramePainter.edge(foliage, length, length, length, -1, true, 352);
        } finally {
            foliage.dispose();
        }
    }
}
