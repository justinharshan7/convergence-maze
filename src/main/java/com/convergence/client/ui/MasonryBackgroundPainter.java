package com.convergence.client.ui;

import com.convergence.client.networking.*;

import java.awt.*;
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;

/** Decorative overgrown margins outside the unchanged playable square. */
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
            EnvironmentTextures.paint(stone, EnvironmentTextures.Material.GRASS,
                    new Rectangle2D.Double(0, 0, 320, 320), margins);
            stone.setColor(new Color(3, 14, 9, 105));
            stone.fill(margins);
            MarginStonePatches.paint(stone, width, height);
            GardenFramePainter.paint(stone, width, height, mazeSquare);
        } finally {
            stone.dispose();
        }
    }
}
