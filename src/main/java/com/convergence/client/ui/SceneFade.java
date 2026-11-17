package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.swing.*;
import java.awt.*;
import java.util.function.BooleanSupplier;

/** A cancellable cosmetic fade; it never changes server progress or round state. */
final class SceneFade extends JComponent {
    private Timer timer;
    private float opacity;
    private static final long HALF_NANOS = 450_000_000L;

    SceneFade() {
        setOpaque(false); setFocusable(true); setVisible(false);
        addMouseListener(new java.awt.event.MouseAdapter() {});
        addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {});
    }

    void start(BooleanSupplier current, Runnable changeScene) {
        cancel(); setVisible(true); requestFocusInWindow();
        long began = System.nanoTime();
        boolean[] changed = {false};
        timer = new Timer(16, event -> {
            if (!current.getAsBoolean()) { cancel(); return; }
            double elapsed = (System.nanoTime() - began) / (double) HALF_NANOS;
            if (elapsed >= 1 && !changed[0]) { changed[0] = true; changeScene.run(); }
            opacity = (float) Math.max(0, Math.min(1, elapsed <= 1 ? elapsed : 2 - elapsed));
            repaint();
            if (elapsed >= 2) cancel();
        });
        timer.start();
    }

    void cancel() {
        if (timer != null) { timer.stop(); timer = null; }
        opacity = 0; setVisible(false); repaint();
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setComposite(AlphaComposite.SrcOver.derive(opacity));
        g.setColor(new Color(2, 9, 16)); g.fillRect(0, 0, getWidth(), getHeight()); g.dispose();
    }
}
