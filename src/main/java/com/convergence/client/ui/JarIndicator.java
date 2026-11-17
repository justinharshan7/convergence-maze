package com.convergence.client.ui;

import com.convergence.client.networking.*;

import java.awt.*;
import java.awt.geom.*;

/** Premium crystal reliquary with a server-driven purple fill, cached artwork and pedestal. */
public class JarIndicator {
    private int completed;
    public void setProgress(int value) { completed = Math.max(0, Math.min(3, value)); }
    public void paint(Graphics2D graphics, int x, int y, int size) {
        paint(graphics, x, y, size, completed / 3.0);
    }

    void paint(Graphics2D graphics, int x, int y, int size, double fill) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.translate(x, y); g.scale(size / 100.0, size / 100.0);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            int width = (int)Math.round(94.0 * FinaleAssets.ELIXIR.getWidth() / FinaleAssets.ELIXIR.getHeight());
            g.drawImage(FinaleAssets.ELIXIR, (100-width)/2, 0, width, 94, null);
            Graphics2D liquid = (Graphics2D) g.create();
            try {
                // Leave all engraved gold and jewels outside the animated glass chamber.

                liquid.clip(new Ellipse2D.Double(34, 29, 32, 38));
                double level = 67 - 38 * Math.max(0, Math.min(1, fill));
                liquid.setPaint(new GradientPaint(30, (float) level, new Color(190, 35, 128, 210),
                        65, 67, new Color(64, 7, 68, 230)));
                liquid.fill(new Rectangle2D.Double(25, level, 50, 68 - level));
                if (fill > 0) {
                    liquid.setColor(new Color(255, 139, 218, 180));
                    liquid.fill(new Ellipse2D.Double(34, level - 1.5, 32, 3));
                }
                liquid.setColor(new Color(255, 239, 255, 70));
                liquid.draw(new Arc2D.Double(32, 39, 30, 23, 100, 65, Arc2D.OPEN));
            } finally { liquid.dispose(); }
            g.setColor(new Color(8, 22, 24, 235)); g.fillRoundRect(18, 89, 64, 11, 3, 3);
            g.setColor(GameTheme.GOLD); g.setStroke(new BasicStroke(.7f));
            g.drawRoundRect(18, 89, 64, 11, 3, 3);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 8));
            String label = "Elixir " + completed + "/3";
            g.drawString(label, 50 - g.getFontMetrics().stringWidth(label) / 2, 97);
        } finally { g.dispose(); }
    }
}
