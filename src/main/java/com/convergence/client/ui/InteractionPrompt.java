package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.*;

/** Lightweight pulsing key hint; only this small component repaints while idle. */
final class InteractionPrompt extends JComponent {
    private boolean available;
    private boolean gate;
    private boolean finale;
    private boolean exit;
    private int arrivals;
    void exit(boolean value,int count) { exit=value; arrivals=count; repaint(); }

    void finale(boolean value) { finale = value; repaint(); }

    void gate(boolean value) { gate = value; repaint(); }
    private final Timer pulse = new Timer(90, event -> repaint());

    InteractionPrompt() {
        setOpaque(false);
        setFocusable(false);
        setVisible(false);
    }

    void setAvailable(boolean available) {
        this.available = available;
        setVisible(available);
        if (available && isDisplayable()) pulse.start();
        else pulse.stop();
    }

    boolean available() { return available; }

    @Override public void addNotify() {
        super.addNotify();
        if (available) pulse.start();
    }

    @Override public void removeNotify() {
        pulse.stop();
        super.removeNotify();
    }

    // Mouse clicks pass through to the maze, preserving its click-to-focus behaviour.

    @Override public boolean contains(int x, int y) { return false; }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(9, 20, 22, 235));
            g.fillRoundRect(1, 1, getWidth() - 2, getHeight() - 2, 12, 12);
            g.setColor(GameTheme.GOLD);
            g.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 12, 12);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
            g.setColor(new Color(255, 244, 218));
            centred(g, exit ? "The elixir is complete" : finale ? "The final trial awaits" : gate
                    ? "Three keys for passage" : "Solve a riddle for the key", 23);
            double pulse = 0.94 + 0.06 * Math.sin(System.nanoTime() / 450_000_000.0);
            g.setColor(new Color(247, 211, 129, (int) (pulse * 255)));
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
            centred(g, exit ? (arrivals==1 ? "Waiting for your partner..." : "Stand together on the golden platform") : finale ? "Click inside circle or press E" : gate
                    ? "Press E at the gate" : "Press E to answer", 48);
        } finally {
            g.dispose();
        }
    }

    private void centred(Graphics2D g, String text, int baseline) {
        Font original = g.getFont();
        while (g.getFont().getSize() > 10 && g.getFontMetrics().stringWidth(text) > getWidth() - 10) {
            g.setFont(g.getFont().deriveFont((float) g.getFont().getSize() - 1));
        }
        g.drawString(text, Math.max(4, (getWidth() - g.getFontMetrics().stringWidth(text)) / 2), baseline);
        g.setFont(original);
    }
}
