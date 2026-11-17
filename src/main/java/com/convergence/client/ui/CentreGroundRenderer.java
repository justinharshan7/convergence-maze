package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.common.FinaleCircle;
import com.convergence.game.TileType;
import java.awt.*;
import java.awt.geom.*;

/** Filled gold finale seal, clipped to received floor and anchored to the shared centre. */
final class CentreGroundRenderer {
    private CentreGroundRenderer() { }

    static void paint(Graphics2D graphics, char[][] view, int size) {
        for (int row = 0; row < view.length; row++) for (int col = 0; col < view[row].length; col++) {
            if (view[row][col] == TileType.FINAL_PUZZLE) {
                paint(graphics, view, size, row, col);
                return;
            }
        }
    }

    static void paint(Graphics2D graphics, char[][] view, int size, int row, int col) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            Area floor = new Area();
            for (int r = 0; r < view.length; r++) for (int c = 0; c < view[r].length; c++) {
                char kind = TileType.kind(view[r][c]);
                if (kind == TileType.PATH || kind == TileType.FINAL_PUZZLE) {
                    floor.add(new Area(new Rectangle2D.Double(c * size, r * size, size, size)));
                }
            }
            g.clip(floor);
            double cx = (col + FinaleCircle.CENTRE_X) * size;
            double cy = (row + FinaleCircle.CENTRE_Y) * size;
            double rx = FinaleCircle.RADIUS_X * size, ry = FinaleCircle.RADIUS_Y * size;
            Ellipse2D seal = new Ellipse2D.Double(cx - rx, cy - ry, rx * 2, ry * 2);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setPaint(new LinearGradientPaint((float) (cx - rx), (float) (cy - ry),
                    (float) (cx + rx), (float) (cy + ry), new float[]{0, .35f, .60f, 1},
                    new Color[]{new Color(174, 128, 48), new Color(222, 182, 88),
                            new Color(165, 119, 40), new Color(103, 71, 26)}));
            g.fill(seal);

            // Engraved borders remain legible across the complete gold surface.

            for (double radius : new double[]{.72, .82, FinaleCircle.RADIUS_X}) {
                Shape ring = new Ellipse2D.Double(cx - radius * size, cy - radius * size * .65,
                        radius * size * 2, radius * size * 1.3);
                engrave(g, ring);
            }
            for (int i = 0; i < 8; i++) {
                double angle = i * Math.PI / 4;
                Shape spoke = new Line2D.Double(cx + Math.cos(angle) * size * .84,
                        cy + Math.sin(angle) * size * .55,
                        cx + Math.cos(angle) * size * 1.24, cy + Math.sin(angle) * size * .8);
                engrave(g, spoke);
            }
        } finally { g.dispose(); }
    }

    private static void engrave(Graphics2D g, Shape line) {
        g.setColor(new Color(73, 43, 12, 220));
        g.setStroke(new BasicStroke(2.8f)); g.draw(line);
        g.setColor(new Color(255, 225, 142));
        g.setStroke(new BasicStroke(.9f)); g.draw(line);
    }
}
