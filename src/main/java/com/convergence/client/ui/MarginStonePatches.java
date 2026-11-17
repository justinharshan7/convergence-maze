package com.convergence.client.ui;

import com.convergence.client.networking.*;

import java.awt.*;
import java.awt.geom.*;
import java.util.Random;

/** Seeded, decorative broken paving in the outer margins only; never part of the maze. */
final class MarginStonePatches {
    private MarginStonePatches() {}

    static void paint(Graphics2D graphics, int width, int height) {
        for (int y = -80; y < height + 100; y += 170) {
            for (int x = -70; x < width + 100; x += 210) {
                Random random = new Random(0x5A17L + x * 73856093L + y * 19349663L);
                if (random.nextDouble() < 0.58) continue;
                double cx = x + random.nextInt(100), cy = y + random.nextInt(90);
                Path2D patch = new Path2D.Double();
                for (int n = 0; n < 9; n++) {
                    double angle = n * Math.PI * 2 / 9;
                    double radius = 35 + random.nextInt(32);
                    double px = cx + Math.cos(angle) * radius;
                    double py = cy + Math.sin(angle) * radius * 1.7;
                    if (n == 0) patch.moveTo(px, py); else patch.lineTo(px, py);
                }
                patch.closePath();
                graphics.setColor(new Color(0, 0, 0, 65));
                graphics.setStroke(new BasicStroke(9));
                graphics.draw(patch);
                EnvironmentTextures.paint(graphics, EnvironmentTextures.Material.SAND,
                        new Rectangle2D.Double(0, 0, 300, 300), patch);
                graphics.setColor(new Color(5, 19, 12, 95));
                graphics.fill(patch);
            }
        }
    }
}
