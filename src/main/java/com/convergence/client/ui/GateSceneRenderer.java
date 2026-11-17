package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.game.TileType;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;

/** Corridor-aware perspective and grass-side pillars, using only authorised visible tiles. */
final class GateSceneRenderer {
    private static final double ANGLE = Math.toRadians(75);

    private GateSceneRenderer() {}

    // A left/right passage needs a gate plane across its north/south banks.

    static boolean horizontalPassage(char[][] view, int row, int col) {
        boolean banks = wall(view, row - 1, col) && wall(view, row + 1, col);
        boolean northSouth = wall(view, row, col - 1) && wall(view, row, col + 1);
        return banks && !northSouth;
    }

    static void paint(Graphics2D graphics, char[][] view, int size, boolean finaleWon) {
        paint(graphics, view, size, finaleWon, number -> 1);
    }

    static void paint(Graphics2D graphics, char[][] view, int size, boolean finaleWon,
                      java.util.function.IntToDoubleFunction opening) {
        paint(graphics, view, size, finaleWon, opening, finaleWon ? 1 : 0);
    }

    static void paint(Graphics2D graphics, char[][] view, int size, boolean finaleWon,
                      java.util.function.IntToDoubleFunction opening, double finalOpening) {
        paint(graphics, view, size, finaleWon, opening, finalOpening, true);
    }

    static void paint(Graphics2D graphics, char[][] view, int size, boolean finaleWon,
                      java.util.function.IntToDoubleFunction opening, double finalOpening,
                      boolean includeFinal) {
        for (int row = 0; row < view.length; row++) {
            for (int col = 0; col < view[row].length; col++) {
                char kind = TileType.kind(view[row][col]);
                if (!includeFinal && kind == TileType.FINAL_PUZZLE) continue;
                if (kind == TileType.GATE || kind == TileType.OPEN_GATE
                        || kind == TileType.FINAL_PUZZLE) {
                    paintGate(graphics, view, row, col, size, finaleWon, opening, finalOpening);
                }
            }
        }
    }

    // Unknown neighbours never create pillars or reveal corridor geometry outside the view.

    private static boolean wall(char[][] view, int row, int col) {
        return row >= 0 && row < view.length && col >= 0 && col < view[row].length
                && TileType.kind(view[row][col]) == TileType.WALL;
    }

    private static void paintGate(Graphics2D graphics, char[][] view, int row, int col,
                                  int size, boolean finaleWon,
                                  java.util.function.IntToDoubleFunction opening, double finalOpening) {
        if (view[row][col] == TileType.FINAL_PUZZLE) {
            paintFinalGate(graphics, view, row, col, size, finalOpening);
            return;
        }
        boolean across = horizontalPassage(view, row, col);
        int dr = across ? 1 : 0, dc = across ? 0 : 1;
        boolean first = wall(view, row - dr, col - dc);
        boolean second = wall(view, row + dr, col + dc);
        double x = col * (double) size, y = row * (double) size;
        Graphics2D scene = (Graphics2D) graphics.create();
        try {
            Area allowed = new Area(new Rectangle2D.Double(x, y, size, size));
            if (first) allowed.add(new Area(new Rectangle2D.Double(
                    x - dc * size, y - dr * size, size, size)));
            if (second) allowed.add(new Area(new Rectangle2D.Double(
                    x + dc * size, y + dr * size, size, size)));
            // An opened leaf swings over a known neighbouring passage, never unseen terrain.

            for (int nr = row - 1; nr <= row + 1; nr++) {
                for (int nc = col - 1; nc <= col + 1; nc++) {
                    if (nr >= 0 && nr < view.length && nc >= 0 && nc < view[nr].length) {
                        allowed.add(new Area(new Rectangle2D.Double(nc * (double) size,
                                nr * (double) size, size, size)));
                    }
                }
            }
            scene.clip(allowed);
            scene.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            boolean gold = TileType.kind(view[row][col]) == TileType.FINAL_PUZZLE;
            double dx = across ? Math.cos(ANGLE) * 0.625 : 0.60;
            double dy = across ? Math.sin(ANGLE) * 0.625 : 0.06;

            // Paint the far support before the gate and the near support afterwards.

            if (across && first) pillar(scene, x + (0.5 + dx) * size,
                    y + (0.5 - dy) * size, size, gold);
            if (!across && first) pillar(scene, x - 0.10 * size,
                    y + 0.56 * size, size, gold);
            Graphics2D plane = (Graphics2D) scene.create();
            try {
                plane.translate(x + size * 0.5, y + size * 0.5);
                if (across) {
                    plane.transform(new AffineTransform(Math.cos(ANGLE) * size / 43.2,
                            -Math.sin(ANGLE) * size / 43.2, 0, size * 0.60 / 80, 0, 0));
                } else {
                    plane.transform(new AffineTransform(size * 1.2 / 54,
                            size * 0.12 / 54, 0, size * 0.75 / 80, 0, 0));
                }
                plane.translate(-40, -69);
                double progress = TileType.kind(view[row][col]) == TileType.OPEN_GATE
                        ? opening.applyAsDouble(TileType.number(view[row][col]))
                        : gold ? finalOpening : 0;
                double axisX = across ? Math.cos(ANGLE) / 43.2 : 1.2 / 54;
                double axisY = across ? -Math.sin(ANGLE) / 43.2 : 0.12 / 54;
                double vertical = across ? 0.60 / 80 : 0.75 / 80;
                double depthX = -axisY / axisX;
                double depthY = (axisX - axisY * depthX) / vertical;
                GateArtworkRenderer.paintProjected(plane, view[row][col], 0, 0, 80,
                        progress, depthX, depthY);
            } finally {
                plane.dispose();
            }
            if (across && second) pillar(scene, x + (0.5 - dx) * size,
                    y + (0.5 + dy) * size, size, gold);
            if (!across && second) pillar(scene, x + 1.10 * size,
                    y + 0.56 * size, size, gold);
        } finally {
            scene.dispose();
        }
    }

    // A front-facing centre gate sits behind the players; it never changes the walkable map.

    private static void paintFinalGate(Graphics2D graphics, char[][] view, int row, int col,
                                       int size, double progress) {
        FinalGateBoundaryRenderer.paint(graphics, view, row, col, size, progress);
    }

    // Stone blocks have a lit cap, a darker side and a grounded shadow.

    private static void pillar(Graphics2D graphics, double x, double foot,
                               double size, boolean gold) {
        Graphics2D stone = (Graphics2D) graphics.create();
        try {
            stone.translate(x, foot);
            stone.scale(size / 80.0, size / 80.0);
            stone.setColor(new Color(15, 20, 17, 65));
            stone.fill(new Ellipse2D.Double(-10, -3, 26, 8));
            stone.setPaint(new GradientPaint(-8, -27, gold ? new Color(124, 127, 111) : new Color(47, 52, 48),
                    8, 0, gold ? new Color(58, 65, 59) : new Color(11, 16, 15)));
            stone.fill(new Rectangle2D.Double(-8, -27, 16, 27));
            stone.setColor(gold ? new Color(44, 51, 46) : new Color(6, 11, 10));
            Path2D side = new Path2D.Double();
            side.moveTo(8, -27); side.lineTo(12, -31);
            side.lineTo(12, -4); side.lineTo(8, 0); side.closePath(); stone.fill(side);
            stone.setColor(gold ? new Color(157, 158, 133) : new Color(71, 76, 66));
            Path2D cap = new Path2D.Double();
            cap.moveTo(-10, -27); cap.lineTo(-6, -32);
            cap.lineTo(13, -32); cap.lineTo(9, -27); cap.closePath(); stone.fill(cap);
            stone.setColor(new Color(40, 49, 42, 160));
            stone.drawLine(-8, -9, 8, -9); stone.drawLine(-8, -18, 8, -18);
            stone.drawLine(-1, -27, -1, -18); stone.drawLine(3, -18, 3, -9);
            stone.setColor(gold ? new Color(208, 165, 61) : new Color(58, 67, 64));
            stone.fillRect(-9, -25, 18, 2);
            stone.setColor(new Color(62, 101, 36, 190));
            stone.drawLine(-9, -2, -11, -7); stone.drawLine(-8, -2, -6, -6);
        } finally {
            stone.dispose();
        }
    }
}
