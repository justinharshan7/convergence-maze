package com.convergence.client;

import java.awt.*;
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;

/** Decorative ruined walls outside the unchanged playable square. */
final class MasonryBackgroundPainter {
    private MasonryBackgroundPainter() {}

    // Clip every decoration to the margins; never cover or shrink the maze.

    static void paint(Graphics2D graphics, int width, int height, Rectangle2D mazeSquare) {
        Area margins = new Area(new Rectangle(0, 0, width, height));
        margins.subtract(new Area(mazeSquare));
        if (margins.isEmpty()) return;
        Graphics2D stone = (Graphics2D) graphics.create();
        try {
            stone.clip(margins);
            stone.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            stone.setColor(new Color(12, 17, 17));
            stone.fillRect(0, 0, width, height);
            for (int row = 0; row * 82 < height; row++) {
                for (int col = -1; col * 148 < width; col++) {
                    int x = col * 148 + (row % 2) * 74;
                    int y = row * 82;
                    var block = new Rectangle2D.Double(x + 3, y + 3, 142, 76);
                    EnvironmentTextures.paint(stone, EnvironmentTextures.Material.CHARCOAL_STONE,
                            new Rectangle2D.Double(x, y, 190, 150), block);
                    stone.setColor(new Color(2, 9, 10, 135));
                    stone.fill(block);
                    stone.setColor(new Color(109, 122, 112, 55));
                    stone.drawLine(x + 5, y + 4, x + 142, y + 4);
                    stone.setColor(new Color(0, 0, 0, 130));
                    stone.drawLine(x + 4, y + 78, x + 145, y + 78);
                }
            }
            GardenFramePainter.paint(stone, width, height, mazeSquare);
        } finally {
            stone.dispose();
        }
    }
}
