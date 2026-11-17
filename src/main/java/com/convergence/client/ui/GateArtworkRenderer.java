package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.game.TileType;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/** Cosmetic steel/gold gates; collision and route unlocking remain server-controlled. */
final class GateArtworkRenderer {
    private GateArtworkRenderer() {}

    // Open gate leaves remain visible after the server permits passage.

    static void paint(Graphics2D graphics, char tile, double x, double y,
                      double size, boolean finaleWon) {
        paintOpening(graphics, tile, x, y, size,
                TileType.kind(tile) == TileType.OPEN_GATE || finaleWon ? 1 : 0);
    }

    static void paintOpening(Graphics2D graphics, char tile, double x, double y,
                             double size, double progress) {
        paintProjected(graphics, tile, x, y, size, progress, 0, 1);
    }

    // Project the hinged leaves into corridor depth, rather than flattening their artwork.

    static void paintProjected(Graphics2D graphics, char tile, double x, double y,
                               double size, double progress, double depthX, double depthY) {
        char kind = TileType.kind(tile);
        if (kind != TileType.GATE && kind != TileType.OPEN_GATE
                && kind != TileType.FINAL_PUZZLE) return;
        boolean gold = kind == TileType.FINAL_PUZZLE;
        Graphics2D gate = (Graphics2D) graphics.create();
        try {
            gate.translate(x, y);
            gate.scale(size / 80.0, size / 80.0);
            gate.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            gate.setColor(new Color(20, 17, 14, 55));
            gate.fill(new Ellipse2D.Double(10, 67, 63, 8));
            paintFrame(gate, gold);
            // Split the same barred artwork at the centre and swing both halves at their hinges.

            for (int side : new int[]{-1, 1}) {
                Graphics2D leaf = (Graphics2D) gate.create();
                try {
                    leaf.transform(leafTransform(side, progress, depthX, depthY));
                    leaf.clip(new java.awt.geom.Rectangle2D.Double(side < 0 ? 13 : 40, 0, 27, 75));
                    paintClosedBars(leaf, gold);
                } finally { leaf.dispose(); }
            }
        } finally {
            gate.dispose();
        }
    }

    // Each hinge stays fixed; the two centre edges rotate towards corridor depth.

    static java.awt.geom.AffineTransform leafTransform(int side, double progress,
                                                       double depthX, double depthY) {
        double angle = Math.max(0, Math.min(1, progress)) * Math.toRadians(85);
        double hinge = side < 0 ? 17 : 63;
        double xx = Math.cos(angle) - side * depthX * Math.sin(angle);
        double yx = -side * depthY * Math.sin(angle);
        return new java.awt.geom.AffineTransform(xx, yx, 0, 1,
                hinge * (1 - xx), -hinge * yx);
    }

    // A shaded arch frames the transparent opening instead of filling it with a black block.

    private static void paintFrame(Graphics2D gate, boolean gold) {
        Path2D arch = new Path2D.Double();
        arch.moveTo(13, 69); arch.lineTo(13, 31);
        arch.curveTo(13, 1, 67, 1, 67, 31); arch.lineTo(67, 69);
        gate.setStroke(new BasicStroke(9, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_ROUND));
        gate.setColor(gold ? new Color(95, 59, 13) : new Color(5, 7, 9));
        gate.draw(arch);
        gate.setStroke(new BasicStroke(6));
        gate.setPaint(metal(gold)); gate.draw(arch);
        gate.setStroke(new BasicStroke(1));
        gate.setColor(gold ? new Color(255, 233, 154) : new Color(104, 116, 126));
        gate.draw(arch);
        if (gold) {
            Path2D jewel = new Path2D.Double();
            jewel.moveTo(40, 4); jewel.lineTo(45, 10);
            jewel.lineTo(40, 17); jewel.lineTo(35, 10); jewel.closePath();
            gate.setColor(new Color(255, 219, 92)); gate.fill(jewel);
        }
    }

    private static GradientPaint metal(boolean gold) {
        return new GradientPaint(16, 16,
                gold ? new Color(255, 222, 119) : new Color(61, 73, 83),
                65, 65, gold ? new Color(153, 95, 16) : new Color(4, 6, 8));
    }

    // Bars, rails and lock share the same black/silver or gold material.

    private static void paintClosedBars(Graphics2D gate, boolean gold) {
        for (int x = 22; x <= 58; x += 9) {
            double top = 16 + Math.abs(x - 40) * 0.43;
            if (!gold) {
                Path2D spear = new Path2D.Double();
                spear.moveTo(x, top - 5); spear.lineTo(x + 3, top + 2);
                spear.lineTo(x - 3, top + 2); spear.closePath();
                gate.setPaint(metal(false));
                gate.fill(spear);
            }
            gate.setStroke(new BasicStroke(5));
            gate.setColor(gold ? new Color(102, 65, 15) : new Color(3, 5, 7));
            gate.draw(new java.awt.geom.Line2D.Double(x, top, x, 68));
            gate.setStroke(new BasicStroke(2.5f));
            gate.setPaint(metal(gold));
            gate.draw(new java.awt.geom.Line2D.Double(x - 0.5, top, x - 0.5, 68));
        }
        gate.setStroke(new BasicStroke(5)); gate.setPaint(metal(gold));
        gate.drawLine(17, 43, 63, 43); gate.drawLine(17, 61, 63, 61);
        gate.setColor(gold ? new Color(247, 195, 67) : new Color(28, 35, 41));
        gate.fill(new RoundRectangle2D.Double(33, 38, 14, 17, 3, 3));
        gate.setColor(new Color(37, 29, 17));
        gate.fillOval(38, 42, 4, 4); gate.fillRect(39, 45, 2, 5);
        if (!gold) {
            gate.setColor(new Color(125, 36, 32));
            gate.fillOval(35, 41, 3, 2); gate.fillOval(42, 41, 3, 2);
            gate.setColor(new Color(76, 86, 93));
            gate.drawLine(35, 51, 44, 51);
        }
    }

}
