package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.swing.BorderFactory;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.awt.geom.Path2D;

/** Ornate gold frame and teal title strip shared by notifications and team chat. */
final class DungeonSectionBorder extends TitledBorder {
    DungeonSectionBorder(String title) {
        super(BorderFactory.createEmptyBorder(), title, LEADING, TOP,
                new Font(Font.SERIF, Font.BOLD, 21), GameTheme.TEXT);
    }

    @Override public Insets getBorderInsets(Component component) {
        return new Insets(42, 10, 10, 10);
    }

    @Override public Insets getBorderInsets(Component component, Insets insets) {
        insets.set(42, 10, 10, 10);
        return insets;
    }

    @Override public void paintBorder(Component component, Graphics graphics,
                                      int x, int y, int width, int height) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.translate(x, y);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setPaint(new GradientPaint(0, 3, new Color(31, 51, 49),
                    0, 38, new Color(9, 22, 25)));
            g.fillRoundRect(3, 3, width - 6, 35, 8, 8);
            g.setColor(GameTheme.GOLD);
            g.drawRoundRect(2, 2, width - 5, height - 5, 9, 9);
            g.setColor(new Color(106, 79, 37));
            g.drawRoundRect(5, 5, width - 11, height - 11, 7, 7);
            g.setColor(GameTheme.GOLD);
            g.drawLine(9, 37, width - 10, 37);
            g.setFont(getTitleFont());
            g.setColor(GameTheme.GOLD);
            g.drawString(getTitle(), 23, 26);
            for (int cx : new int[]{10, width - 11}) {
                for (int cy : new int[]{10, height - 11}) {
                    Path2D diamond = new Path2D.Double();
                    diamond.moveTo(cx, cy - 4); diamond.lineTo(cx + 4, cy);
                    diamond.lineTo(cx, cy + 4); diamond.lineTo(cx - 4, cy);
                    diamond.closePath();
                    g.setColor(GameTheme.GOLD);
                    g.draw(diamond);
                }
            }
        } finally {
            g.dispose();
        }
    }
}
