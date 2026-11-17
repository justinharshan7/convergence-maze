package com.convergence.client.ui;

import com.convergence.client.networking.*;

import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.Random;

/** Screen-anchored foliage and dusty webs on the decorative wall margins only. */
final class GardenFramePainter {
    private GardenFramePainter() {}

    static void paint(Graphics2D g, int width, int height, Rectangle2D square) {
        if (square.getX() > 0) {
            edge(g, square.getX(), square.getY(), square.getHeight(), -1, false, 471);
            scatteredWebs(g, 0, 0, square.getX(), height, 913);
        }
        if (square.getMaxX() < width) {
            edge(g, square.getMaxX(), square.getY(), square.getHeight(), 1, false, 820);
            scatteredWebs(g, square.getMaxX(), 0, width - square.getMaxX(), height, 167);
        }
        if (square.getY() > 0) {
            edge(g, square.getY(), square.getX(), square.getWidth(), -1, true, 621);
            scatteredWebs(g, 0, 0, width, square.getY(), 329);
        }
        if (square.getMaxY() < height) {
            edge(g, square.getMaxY(), square.getX(), square.getWidth(), 1, true, 352);
            scatteredWebs(g, 0, square.getMaxY(), width,
                    height - square.getMaxY(), 768);
        }
    }

    // Fixed seeds vary the foliage naturally while keeping every repaint stable.

    static void edge(Graphics2D g, double seam, double start, double length,
                             int direction, boolean horizontal, long seed) {
        Graphics2D vine = (Graphics2D) g.create();
        try {
            if (horizontal) {
                vine.translate(start, seam);
                vine.rotate(Math.PI / 2);
            } else vine.translate(seam, start);
            vine.scale(direction, 1);
            vine.setPaint(new GradientPaint(0, 0, new Color(0, 0, 0, 185),
                    42, 0, new Color(0, 0, 0, 0)));
            vine.fill(new Rectangle2D.Double(0, 0, 42, length));
            Random random = new Random(seed);
            for (int stem = 0; stem < 3; stem++) {
                double phase = random.nextDouble() * Math.PI * 2;
                double base = 7 + stem * 13;
                Path2D line = new Path2D.Double();
                line.moveTo(vineX(base, phase, -20), -20);
                for (int y = -16; y < length + 25; y += 4) {
                    line.lineTo(vineX(base, phase, y), y);
                }
                vine.setStroke(new BasicStroke(stem == 0 ? 3.2f : 1.7f,
                        BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                vine.setColor(new Color(45, 62, 32));
                vine.draw(line);
                for (double y = -12; y < length + 20; y += 14 + random.nextInt(23)) {
                    double x = vineX(base, phase, y);
                    double tipX = Math.max(2, x + (random.nextBoolean() ? 1 : -1)
                            * (10 + random.nextDouble() * 24));
                    double tipY = y - 8 - random.nextDouble() * 20;
                    Path2D branch = new Path2D.Double();
                    branch.moveTo(x, y);
                    branch.quadTo(tipX, y - 5, tipX, tipY);
                    vine.setStroke(new BasicStroke(1));
                    vine.setColor(new Color(56, 77, 38, 210));
                    vine.draw(branch);
                    int count = 1 + random.nextInt(3);
                    for (int n = 0; n < count; n++) {
                        double t = (n + 1.0) / count;
                        double size = 8 + random.nextDouble() * 17;
                        leaf(vine, x + (tipX - x) * t, y + (tipY - y) * t,
                                size, size * (0.35 + random.nextDouble() * 0.25),
                                -2.8 + random.nextDouble() * 5.6);
                    }
                }
            }
        } finally {
            vine.dispose();
        }
    }

    private static double vineX(double base, double phase, double y) {
        return base + Math.sin(y / 51 + phase) * 8 + Math.sin(y / 23 + phase) * 3;
    }

    // Sparse webs use independent positions, sizes and angles rather than mirrored corners.

    private static void scatteredWebs(Graphics2D g, double x, double y,
                                      double width, double height, long seed) {
        if (width < 25 || height < 25) return;
        Random random = new Random(seed);
        int count = Math.max(1, Math.min(5, (int) (width * height / 65000) + 1));
        for (int i = 0; i < count; i++) {
            Graphics2D patch = (Graphics2D) g.create();
            try {
                patch.translate(x + width * (0.15 + random.nextDouble() * 0.7),
                        y + height * (0.1 + random.nextDouble() * 0.8));
                patch.rotate(random.nextDouble() * Math.PI * 2);
                web(patch, 0, 0, 26 + random.nextDouble() * 49, 1, 1);
            } finally {
                patch.dispose();
            }
        }
    }

    private static void leaf(Graphics2D g, double x, double y, double length,
                             double width, double angle) {
        Graphics2D leaf = (Graphics2D) g.create();
        try {
            leaf.translate(x, y);
            leaf.rotate(angle);
            Path2D shape = new Path2D.Double();
            shape.moveTo(0, 0);
            shape.curveTo(length * 0.35, -width, length * 0.8, -width * 0.5, length, 0);
            shape.curveTo(length * 0.65, width * 0.55, length * 0.2, width * 0.75, 0, 0);
            leaf.setPaint(new GradientPaint(0, (float) -width, new Color(38, 61, 35),
                    0, (float) width, new Color(7, 21, 15)));
            leaf.fill(shape);
            leaf.setColor(new Color(86, 107, 55, 70));
            leaf.setStroke(new BasicStroke(0.8f));
            leaf.drawLine(2, 0, (int) length - 4, 0);
        } finally {
            leaf.dispose();
        }
    }

    // Thin translucent strands keep the webs quieter than the playable scene.

    private static void web(Graphics2D g, double x, double y, double radius, int dx, int dy) {
        if (radius < 16) return;
        Graphics2D web = (Graphics2D) g.create();
        try {
            web.translate(x, y);
            web.scale(dx, dy);
            web.setColor(new Color(170, 184, 175, 58));
            web.setStroke(new BasicStroke(0.8f));
            for (int spoke = 0; spoke <= 6; spoke++) {
                double angle = spoke * Math.PI / 12;
                web.drawLine(0, 0, (int) (Math.cos(angle) * radius),
                        (int) (Math.sin(angle) * radius));
            }
            for (double r = radius * 0.22; r <= radius; r += radius * 0.22) {
                Path2D strand = new Path2D.Double();
                strand.moveTo(r, 0);
                for (int spoke = 1; spoke <= 6; spoke++) {
                    double angle = spoke * Math.PI / 12;
                    double mid = angle - Math.PI / 24;
                    strand.quadTo(Math.cos(mid) * r * 0.87, Math.sin(mid) * r * 0.87,
                            Math.cos(angle) * r, Math.sin(angle) * r);
                }
                web.draw(strand);
            }
        } finally {
            web.dispose();
        }
    }
}
