package com.convergence.client.ui;

import com.convergence.client.networking.*;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.HashSet;
import java.util.Set;

/** One brief, world-anchored effect per server-confirmed key; no gameplay state is changed. */
final class KeyCollectionEffect {
    static final long DURATION = 850_000_000L;
    private final Set<Integer> confirmed = new HashSet<>();
    private int row, col;
    private long started;
    private boolean playing;

    // Duplicate confirmations cannot restart the sparkle effect.

    boolean start(int number, int row, int col, long now) {
        if (!confirmed.add(number)) return false;
        this.row = row;
        this.col = col;
        started = now;
        playing = true;
        return true;
    }

    void reset() { confirmed.clear(); playing = false; }

    boolean active(long now) {
        return playing && now - started < DURATION;
    }

    boolean covers(int row, int col, long now) {
        return active(now) && this.row == row && this.col == col;
    }

    // Paint only when the collected location is still inside the current authorised view.

    void paint(Graphics2D graphics, int top, int left, int rows, int columns,
               double tile, long now) {
        if (!active(now)) return;
        int r = row - top, c = col - left;
        if (r < 0 || r >= rows || c < 0 || c >= columns) return;
        double progress = Math.max(0, (now - started) / (double) DURATION);
        double x = (c + 0.5) * tile;
        double y = (r - 0.02 - 0.25 * progress) * tile;
        Graphics2D effect = (Graphics2D) graphics.create();
        try {
            effect.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            float opacity = (float) Math.max(0, 1 - progress / 0.65);
            effect.setComposite(AlphaComposite.SrcOver.derive(opacity));
            MazeObjectRenderer.paintFloatingKey(effect, x - tile * 0.25,
                    y - tile * 0.25, tile * 0.5);
            effect.setComposite(AlphaComposite.SrcOver);
            effect.setColor(new Color(255, 220, 113, (int) (230 * (1 - progress))));
            for (int i = 0; i < 10; i++) {
                double angle = i * Math.PI * 2 / 10;
                double radius = tile * (0.04 + progress * 0.22);
                int px = (int) Math.round(x + Math.cos(angle) * radius);
                int py = (int) Math.round(y + Math.sin(angle) * radius * 0.65);
                int arm = Math.max(1, (int) (tile * 0.025 * (1 - progress)));
                effect.drawLine(px - arm, py, px + arm, py);
                effect.drawLine(px, py - arm, px, py + arm);
            }
        } finally {
            effect.dispose();
        }
    }
}
