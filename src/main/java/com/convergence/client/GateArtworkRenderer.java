package com.convergence.client;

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

    // Closed route gates disappear when the authoritative tile becomes floor.

    static void paint(Graphics2D graphics, char tile, double x, double y,
                      double size, boolean finaleWon) {
        char kind = TileType.kind(tile);
        if (kind != TileType.GATE && kind != TileType.FINAL_PUZZLE) return;
        boolean gold = kind == TileType.FINAL_PUZZLE;
        Graphics2D gate = (Graphics2D) graphics.create();
        try {
            gate.clip(new java.awt.geom.Rectangle2D.Double(x, y, size, size));
            gate.translate(x, y);
            gate.scale(size / 80.0, size / 80.0);
            gate.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            gate.setColor(new Color(20, 17, 14, 55));
            gate.fill(new Ellipse2D.Double(10, 67, 63, 8));
            paintFrame(gate, gold);
            if (gold && finaleWon) {
                paintOpenLeaves(gate);
            } else {
                paintClosedBars(gate, gold);
            }
        } finally {
            gate.dispose();
        }
    }

    // A shaded arch frames the transparent opening instead of filling it with a black block.

    private static void paintFrame(Graphics2D gate, boolean gold) {
        Path2D arch = new Path2D.Double();
        arch.moveTo(13, 69); arch.lineTo(13, 31);
        arch.curveTo(13, 1, 67, 1, 67, 31); arch.lineTo(67, 69);
        gate.setStroke(new BasicStroke(9, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_ROUND));
        gate.setColor(gold ? new Color(95, 59, 13) : new Color(29, 33, 38));
        gate.draw(arch);
        gate.setStroke(new BasicStroke(6));
        gate.setPaint(metal(gold)); gate.draw(arch);
        gate.setStroke(new BasicStroke(1));
        gate.setColor(gold ? new Color(255, 233, 154) : new Color(216, 225, 232));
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
                gold ? new Color(255, 222, 119) : new Color(185, 198, 209),
                65, 65, gold ? new Color(153, 95, 16) : new Color(37, 43, 51));
    }

    // Bars, rails and lock share the same black/silver or gold material.

    private static void paintClosedBars(Graphics2D gate, boolean gold) {
        for (int x = 22; x <= 58; x += 9) {
            double top = 16 + Math.abs(x - 40) * 0.43;
            gate.setStroke(new BasicStroke(5));
            gate.setColor(gold ? new Color(102, 65, 15) : new Color(24, 28, 33));
            gate.draw(new java.awt.geom.Line2D.Double(x, top, x, 68));
            gate.setStroke(new BasicStroke(2.5f));
            gate.setPaint(metal(gold));
            gate.draw(new java.awt.geom.Line2D.Double(x - 0.5, top, x - 0.5, 68));
        }
        gate.setStroke(new BasicStroke(5)); gate.setPaint(metal(gold));
        gate.drawLine(17, 43, 63, 43); gate.drawLine(17, 61, 63, 61);
        gate.setColor(gold ? new Color(247, 195, 67) : new Color(146, 159, 169));
        gate.fill(new RoundRectangle2D.Double(33, 38, 14, 17, 3, 3));
        gate.setColor(new Color(37, 29, 17));
        gate.fillOval(38, 42, 4, 4); gate.fillRect(39, 45, 2, 5);
    }

    // Victory shows a static open pose; interpolation and opening effects are deferred.

    private static void paintOpenLeaves(Graphics2D gate) {
        gate.setPaint(metal(true));
        gate.setStroke(new BasicStroke(3));
        for (int edge : new int[]{18, 62}) {
            gate.drawLine(edge, 26, edge, 68);
            int inner = edge == 18 ? 24 : 56;
            gate.drawLine(inner, 30, inner, 64);
            gate.drawLine(edge, 41, inner, 43);
            gate.drawLine(edge, 61, inner, 59);
        }
    }
}
