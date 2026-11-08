package com.convergence.client;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;

/** OWNER: Harshan. Decorative masonry outside the viewport; never map data or collision. */
final class MasonryBackgroundPainter {
    private MasonryBackgroundPainter() {}

    // Clip out the exact existing maze square rather than making room for decoration.

    static void paint(Graphics2D graphics, int width, int height, Rectangle2D mazeSquare) {
        Area margins = new Area(new Rectangle(0, 0, width, height));
        margins.subtract(new Area(mazeSquare));
        if (margins.isEmpty()) return;
        Graphics2D stone = (Graphics2D) graphics.create();
        try {
            stone.clip(margins);
            EnvironmentTextures.paint(stone, EnvironmentTextures.Material.SIDE_BRICK,
                    new Rectangle2D.Double(0, 0, 344, 344), new Rectangle(0, 0, width, height));
        } finally {
            stone.dispose();
        }
    }
}
