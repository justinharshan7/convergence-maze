package com.convergence.client;

import com.convergence.game.TileType;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

/** OWNER: Harshan. Contact depth on visible sand; no inferred neighbours or gameplay state. */
final class GrassPathEdgeRenderer {
    private static final int[][] SIDES = {{-1, 0}, {0, -1}, {1, 0}, {0, 1}};
    private static final int[][] CORNERS = {{-1, -1}, {-1, 1}, {1, -1}, {1, 1}};

    // Tune contact colour, peak opacity and fade width together here; width starts at the fringe.

    private static final int SHADOW_RGB = 0x141516;
    private static final double SHADOW_OPACITY = 0.32;
    private static final double SHADOW_WIDTH_RATIO = 0.05;
    private static final double[] LIGHTING = {1.0, 1.0, 0.65, 0.65};

    private GrassPathEdgeRenderer() {}

    static void paint(Graphics2D graphics, char[][] view, int top, int left, int size) {
        int columns = 0;
        for (char[] row : view) columns = Math.max(columns, row.length);
        BufferedImage overlay = new BufferedImage(columns * size, view.length * size,
                BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D edges = overlay.createGraphics();
        try {
            for (int row = 0; row < view.length; row++) {
                for (int col = 0; col < view[row].length; col++) {
                    if (sand(view, row, col)) {
                        paintCell(edges, view, row, col, top + row, left + col, size);
                    }
                }
            }
        } finally {
            edges.dispose();
        }

        // Scale once after joining tiles; premultiplied transparent pixels cannot bleed green seams.

        Graphics2D joined = (Graphics2D) graphics.create();
        try {
            joined.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            joined.drawImage(overlay, 0, 0, null);
        } finally {
            joined.dispose();
        }
    }

    private static boolean known(char[][] view, int row, int col) {
        return row >= 0 && row < view.length && col >= 0 && col < view[row].length;
    }

    private static boolean wall(char[][] view, int row, int col) {
        return known(view, row, col) && TileType.kind(view[row][col]) == TileType.WALL;
    }

    private static boolean sand(char[][] view, int row, int col) {
        if (!known(view, row, col)) return false;
        char kind = TileType.kind(view[row][col]);
        return kind == TileType.PATH || kind == TileType.START_A || kind == TileType.START_B;
    }

    // Hash smooth world-space samples, so blades do not change with repaint or camera position.

    private static double fringe(double along, int boundary, int side, int size) {
        double sample = along * 9;
        long point = (long) Math.floor(sample);
        double fraction = sample - point;
        fraction = fraction * fraction * (3 - 2 * fraction);
        double first = noise(point, boundary, side), second = noise(point + 1, boundary, side);
        return size * (0.018 + 0.028 * (first + (second - first) * fraction));
    }

    private static double noise(long point, int boundary, int side) {
        long value = point * 73428767L + boundary * 912931L + side * 19349663L;
        value = (value ^ (value >>> 13)) * 1274126177L;
        return ((value ^ (value >>> 16)) & 0xffff) / 65535.0;
    }

    private static double fade(double distance, double reach) {
        double position = Math.min(1, Math.max(0, distance / reach));
        return 1 - position * position * (3 - 2 * position);
    }

    private static void paintCell(Graphics2D graphics, char[][] view, int row, int col,
                                  int worldRow, int worldCol, int size) {
        boolean[] sides = new boolean[4], corners = new boolean[4];
        boolean visibleEdge = false;
        double[][] depths = new double[4][size];
        for (int side = 0; side < SIDES.length; side++) {
            sides[side] = wall(view, row + SIDES[side][0], col + SIDES[side][1]);
            visibleEdge |= sides[side];
            if (!sides[side]) continue;
            boolean horizontal = SIDES[side][0] != 0;
            int boundary = horizontal ? worldRow + (side == 2 ? 1 : 0)
                    : worldCol + (side == 3 ? 1 : 0);
            for (int pixel = 0; pixel < size; pixel++) {
                double along = (horizontal ? worldCol : worldRow) + (pixel + 0.5) / size;
                depths[side][pixel] = fringe(along, boundary, side, size);
            }
        }

        // Round a known diagonal grass corner only when both adjoining cells are visible sand.

        for (int corner = 0; corner < CORNERS.length; corner++) {
            int dr = CORNERS[corner][0], dc = CORNERS[corner][1];
            corners[corner] = wall(view, row + dr, col + dc)
                    && sand(view, row + dr, col) && sand(view, row, col + dc);
            visibleEdge |= corners[corner];
        }
        if (!visibleEdge) return;

        BufferedImage shadow = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB_PRE);
        BufferedImage grass = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D sample = grass.createGraphics();
        EnvironmentTextures.paint(sample, EnvironmentTextures.Material.GRASS,
                new Rectangle2D.Double(-worldCol * (double) size, -worldRow * (double) size,
                        4 * size, 4 * size), new Rectangle(0, 0, size, size));
        sample.dispose();
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            double shade = 0, coverage = 0;
            for (int side = 0; side < SIDES.length; side++) {
                if (!sides[side]) continue;
                double distance = switch (side) {
                    case 0 -> y + 0.5;
                    case 1 -> x + 0.5;
                    case 2 -> size - y - 0.5;
                    default -> size - x - 0.5;
                };
                int along = SIDES[side][0] != 0 ? x : y;
                double fringeDepth = depths[side][along];
                shade = Math.max(shade, SHADOW_OPACITY * LIGHTING[side]
                        * fade(distance - fringeDepth, size * SHADOW_WIDTH_RATIO));
                coverage = Math.max(coverage, fringeDepth - distance + 0.5);
            }
            for (int corner = 0; corner < CORNERS.length; corner++) {
                if (!corners[corner]) continue;
                double dx = CORNERS[corner][1] < 0 ? x + 0.5 : size - x - 0.5;
                double dy = CORNERS[corner][0] < 0 ? y + 0.5 : size - y - 0.5;
                double distance = Math.hypot(dx, dy);
                double lighting = corner == 0 ? LIGHTING[0] : corner == 3 ? LIGHTING[2]
                        : (LIGHTING[0] + LIGHTING[2]) / 2;
                double fringeDepth = size * 0.032;
                shade = Math.max(shade, SHADOW_OPACITY * lighting
                        * fade(distance - fringeDepth, size * SHADOW_WIDTH_RATIO));
                coverage = Math.max(coverage, fringeDepth - distance + 0.5);
            }

            // Composite each pixel once per layer; intersecting edges never double the shadow.

            int shadowAlpha = (int) Math.round(shade * 255);
            shadow.setRGB(x, y, shadowAlpha == 0 ? 0 : (shadowAlpha << 24) | SHADOW_RGB);
            int alpha = (int) Math.round(Math.min(1, Math.max(0, coverage)) * 255);
            grass.setRGB(x, y, alpha == 0 ? 0 : (alpha << 24) | (grass.getRGB(x, y) & 0xffffff));
        }
        graphics.drawImage(shadow, col * size, row * size, null);
        graphics.drawImage(grass, col * size, row * size, null);
    }
}
