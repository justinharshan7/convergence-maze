package com.convergence.client;

import com.convergence.game.TileType;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

/** OWNER: Harshan. Cosmetic stones on known sand edges; never reads beyond the visible view. */
final class StoneEdgingRenderer {
    private static final int[][] SIDES = {{-1, 0}, {0, -1}, {1, 0}, {0, 1}};
    private static final int STONES_PER_EDGE = 6;

    // Stones sit within the existing grass contact-shadow band; no second shadow is painted.

    private StoneEdgingRenderer() {}

    static void paint(Graphics2D graphics, char[][] view, int top, int left, int size) {
        if (size <= 0 || view.length == 0) return;
        int columns = 0;
        for (char[] row : view) columns = Math.max(columns, row.length);
        if (columns == 0) return;
        BufferedImage overlay = new BufferedImage(columns * size, view.length * size,
                BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D stones = overlay.createGraphics();
        try {
            stones.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            for (int row = 0; row < view.length; row++) {
                for (int col = 0; col < view[row].length; col++) {
                    if (!sand(view, row, col)) continue;
                    paintCell(stones, view, row, col, top + row, left + col, size);
                }
            }
        } finally {
            stones.dispose();
        }

        // Join the edging before scaling so fractional window sizes do not create tile seams.

        Graphics2D joined = (Graphics2D) graphics.create();
        try {
            joined.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            joined.drawImage(overlay, 0, 0, null);
        } finally {
            joined.dispose();
        }
    }

    private static boolean wall(char[][] view, int row, int col) {
        return known(view, row, col) && TileType.kind(view[row][col]) == TileType.WALL;
    }

    private static boolean sand(char[][] view, int row, int col) {
        if (!known(view, row, col)) return false;
        char kind = TileType.kind(view[row][col]);
        return kind == TileType.PATH || kind == TileType.START_A || kind == TileType.START_B;
    }

    private static boolean known(char[][] view, int row, int col) {
        return row >= 0 && row < view.length && col >= 0 && col < view[row].length;
    }

    private static double variation(int row, int col, int item) {
        long value = row * 73428767L + col * 912931L + item * 19349663L;
        value = (value ^ (value >>> 13)) * 1274126177L;
        return ((value ^ (value >>> 16)) & 0xffff) / 65535.0;
    }

    // Shape and texture anchors use world coordinates, independent of the camera and repaint count.

    private static void paintCell(Graphics2D graphics, char[][] view, int row, int col,
                                  int worldRow, int worldCol, int size) {
        Area edging = new Area();
        Area moss = new Area();
        for (int side = 0; side < SIDES.length; side++) {
            if (!wall(view, row + SIDES[side][0], col + SIDES[side][1])) continue;
            for (int index = 0; index < STONES_PER_EDGE; index++) {
                double random = variation(worldRow, worldCol, side * 17 + index);
                double along = (index + 0.5) / STONES_PER_EDGE + (random - 0.5) * 0.018;
                double inset = 0.029 + random * 0.005;
                double x = side == 1 ? inset : side == 3 ? 1 - inset : along;
                double y = side == 0 ? inset : side == 2 ? 1 - inset : along;
                double length = 0.127 + random * 0.025;
                double depth = 0.058 + random * 0.012;
                Shape stone = pebble(x * size, y * size,
                        (side % 2 == 0 ? length : depth) * size,
                        (side % 2 == 0 ? depth : length) * size, random);
                edging.add(new Area(stone));
                if (random > 0.72) {
                    moss.add(new Area(new Ellipse2D.Double((x - 0.035) * size,
                            (y - 0.025) * size, size * 0.05, size * 0.035)));
                }
            }
        }

        // Only round diagonal corners when both adjoining path cells are also authorised.

        for (int dr : new int[]{-1, 1}) for (int dc : new int[]{-1, 1}) {
            if (wall(view, row + dr, col + dc)
                    && sand(view, row + dr, col) && sand(view, row, col + dc)) {
                edging.add(new Area(pebble((dc < 0 ? 0.025 : 0.975) * size,
                        (dr < 0 ? 0.025 : 0.975) * size, size * 0.09, size * 0.09, 0.5)));
            }
        }
        if (edging.isEmpty()) return;
        Graphics2D cell = (Graphics2D) graphics.create();
        try {
            cell.translate(col * size, row * size);
            cell.clip(new Rectangle2D.Double(0, 0, size, size));
            Rectangle2D anchor = new Rectangle2D.Double(-worldCol * (double) size,
                    -worldRow * (double) size, size * 1.7, size * 1.7);
            EnvironmentTextures.paint(cell, EnvironmentTextures.Material.CHARCOAL_STONE,
                    anchor, edging);
            cell.setPaint(new GradientPaint(0, 0, new Color(230, 224, 207, 28),
                    size, size, new Color(15, 18, 20, 35)));
            cell.fill(edging);
            cell.setStroke(new BasicStroke((float) (size * 0.006)));
            cell.setColor(new Color(22, 25, 26, 70));
            cell.draw(edging);
            moss.intersect(edging);
            EnvironmentTextures.paint(cell, EnvironmentTextures.Material.GRASS, anchor, moss);
        } finally {
            cell.dispose();
        }
    }

    // Rounded chipped outlines merge at corners without stacking extra ground shadows.

    private static Shape pebble(double x, double y, double width, double height, double seed) {
        Path2D shape = new Path2D.Double();
        shape.moveTo(x - width * 0.42, y - height * 0.35);
        shape.quadTo(x - width * 0.15, y - height * (0.55 + seed * 0.05),
                x + width * 0.32, y - height * 0.43);
        shape.quadTo(x + width * 0.58, y - height * 0.1,
                x + width * 0.44, y + height * 0.32);
        shape.quadTo(x + width * 0.1, y + height * 0.53,
                x - width * 0.34, y + height * 0.4);
        shape.quadTo(x - width * 0.58, y + height * 0.05,
                x - width * 0.42, y - height * 0.35);
        shape.closePath();
        return shape;
    }
}
