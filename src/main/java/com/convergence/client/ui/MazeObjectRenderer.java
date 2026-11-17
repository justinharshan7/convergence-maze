package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.game.TileType;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/** Cosmetic key and clue decorations; the server still owns collection and eligibility. */
final class MazeObjectRenderer {
    private static final double KEY_SCALE = 0.65;

    private MazeObjectRenderer() {}

    // Draw decorations above sandy ground, leaving the tile's centre clear at checkpoints.

    static void paint(Graphics2D graphics, char tile, double x, double y, double size) {
        char kind = TileType.kind(tile);
        if (kind != TileType.KEY && kind != TileType.CLUE && kind != TileType.CHOICE) return;
        Graphics2D detail = (Graphics2D) graphics.create();
        try {
            detail.translate(x, y);
            detail.scale(size / 80.0, size / 80.0);
            detail.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            if (kind == TileType.KEY) {

                // Shrink the key and its shadow together around the tile centre.

                detail.translate(40, 40);
                detail.scale(KEY_SCALE, KEY_SCALE);
                detail.translate(-40, -40);
                paintKey(detail, true);
            } else {
                paintCheckpoint(detail);
            }
        } finally {
            detail.dispose();
        }
    }

    // Floating keys have no ground shadow; their caller places them above the character.

    static void paintFloatingKey(Graphics2D graphics, double x, double y, double size) {
        Graphics2D key = (Graphics2D) graphics.create();
        try {
            key.translate(x, y);
            key.scale(size / 80.0, size / 80.0);
            key.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            paintKey(key, false);
        } finally {
            key.dispose();
        }
    }

    // Use the same cached artwork for grounded, above-head and collection-effect keys.

    private static void paintKey(Graphics2D graphics, boolean grounded) {
        KeyArtwork.paint(graphics, grounded);
    }

    // Gold indicates a checkpoint, never the correctness of its clue answer.

    private static void paintCheckpoint(Graphics2D graphics) {
        var outline = new RoundRectangle2D.Double(8, 8, 64, 64, 7, 7);
        for (int width = 12; width >= 4; width -= 2) {
            graphics.setStroke(new BasicStroke(width));
            graphics.setColor(new Color(255, 188, 39, 10));
            graphics.draw(outline);
        }
        graphics.setStroke(new BasicStroke(1.5f));
        graphics.setColor(new Color(255, 226, 131, 230));
        graphics.draw(outline);
        for (int x : new int[]{8, 72}) for (int y : new int[]{8, 72}) {
            Path2D diamond = new Path2D.Double();
            diamond.moveTo(x, y - 3); diamond.lineTo(x + 3, y);
            diamond.lineTo(x, y + 3); diamond.lineTo(x - 3, y); diamond.closePath();
            graphics.fill(diamond);
        }
    }
}
