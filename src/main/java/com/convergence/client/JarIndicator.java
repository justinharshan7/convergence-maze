package com.convergence.client;

import java.awt.Color;
import java.awt.Graphics2D;

/** OWNER: Member 1. Static shared-jar display; detailed fill animation is deferred. */
public class JarIndicator {
    private int completed;

    public void setProgress(int completed) {
        this.completed = Math.max(0, Math.min(3, completed));
    }

    // Draw in maze tile coordinates without reserving any window layout space.

    public void paint(Graphics2D graphics, int x, int y, int tileSize) {
        int width = tileSize / 2;
        int height = tileSize * 3 / 5;
        x += (tileSize - width) / 2;
        y += tileSize / 10;
        graphics.setColor(new Color(238, 245, 250));
        graphics.fillRect(x, y, width, height);
        int fill = height * completed / 3;
        graphics.setColor(new Color(45, 160, 210));
        graphics.fillRect(x, y + height - fill, width, fill);
        graphics.setColor(Color.DARK_GRAY);
        graphics.drawRect(x, y, width, height);
        graphics.drawLine(x - 3, y - 3, x + width + 3, y - 3);
        String label = "Jar: " + completed + "/3";
        int labelWidth = graphics.getFontMetrics().stringWidth(label);
        graphics.drawString(label, x + (width - labelWidth) / 2,
                y + height + graphics.getFontMetrics().getAscent() + 3);
    }
}
