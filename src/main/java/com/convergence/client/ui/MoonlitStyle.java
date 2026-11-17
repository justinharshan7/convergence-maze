package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.swing.*;
import javax.swing.border.AbstractBorder;
import javax.swing.plaf.basic.BasicButtonUI;
import java.awt.*;
import java.awt.geom.Path2D;

/** Clean teal glass and polished gold, scoped to menus rather than game controls. */
final class MoonlitStyle {
    static final Color GOLD = new Color(245, 202, 112);
    static final Color IVORY = new Color(255, 244, 217);
    private MoonlitStyle() {}

    static void glass(Graphics2D g, int width, int height, boolean selected) {
        g.setPaint(new GradientPaint(0, 0, new Color(5, 65, 76, 195),
                width, height, new Color(2, 25, 37, 215)));
        g.fillRoundRect(4, 4, width - 8, height - 8, 30, 30);
        frame(g, width, height, selected);
    }

    static void frame(Graphics2D g, int width, int height, boolean selected) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (selected) {
            for (int i = 6; i >= 1; i--) {
                g.setColor(new Color(255, 201, 75, 12 + (6 - i) * 4));
                g.setStroke(new BasicStroke(i * 2f));
                g.drawRoundRect(7, 7, width - 15, height - 15, 25, 25);
            }
        }
        g.setStroke(new BasicStroke(selected ? 2f : 1.25f));
        g.setColor(GOLD);
        g.drawRoundRect(7, 7, width - 15, height - 15, 25, 25);
        g.setColor(new Color(172, 119, 45));
        g.setStroke(new BasicStroke(1));
        g.drawRoundRect(11, 11, width - 23, height - 23, 21, 21);
        // Mirrored small leaf scrolls at every corner, outside the content area.
        for (int x : new int[]{15, width - 16}) for (int y : new int[]{15, height - 16}) {
            Graphics2D corner = (Graphics2D) g.create();
            corner.translate(x, y);
            double ornament = height < 50 || width < 170 ? .55 : 1;
            corner.scale(x == 15 ? ornament : -ornament, y == 15 ? ornament : -ornament);
            Path2D leaf = new Path2D.Double();
            leaf.moveTo(0, 18); leaf.curveTo(0, 3, 13, 16, 16, 0);
            leaf.curveTo(6, 2, 10, 7, 0, 10);
            corner.setColor(GOLD); corner.draw(leaf); corner.dispose();
        }
    }

    static void button(JButton button) {
        button.setUI(new BasicButtonUI() {
            @Override public void paint(Graphics graphics, JComponent component) {
                JButton control = (JButton) component;
                Graphics2D g = (Graphics2D) graphics.create();
                boolean active = control.isEnabled() && (control.getModel().isRollover()
                        || control.getModel().isPressed() || control.hasFocus());
                Color top = !control.isEnabled() ? new Color(31, 47, 50)
                        : control.getModel().isPressed() ? new Color(3, 35, 44)
                        : active ? new Color(12, 91, 104) : new Color(5, 64, 77);
                g.setPaint(new GradientPaint(0, 0, top, 0, component.getHeight(),
                        new Color(2, 25, 37)));
                g.fillRoundRect(3, 3, component.getWidth() - 6, component.getHeight() - 6, 18, 18);
                frame(g, component.getWidth(), component.getHeight(), active);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                        RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                super.paint(g, component); g.dispose();
            }
        });
        button.setBorder(BorderFactory.createEmptyBorder(12, 22, 12, 22));
        button.setForeground(IVORY); button.setOpaque(false);
        button.setContentAreaFilled(false); button.setRolloverEnabled(true);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    static AbstractBorder cardBorder(String title) {
        return new AbstractBorder() {
            @Override public Insets getBorderInsets(Component c) { return new Insets(52, 22, 24, 22); }
            @Override public Insets getBorderInsets(Component c, Insets insets) {
                insets.set(52, 22, 24, 22); return insets;
            }
            @Override public void paintBorder(Component c, Graphics graphics, int x, int y, int w, int h) {
                Graphics2D g = (Graphics2D) graphics.create(); g.translate(x, y);
                frame(g, w, h, false);
                g.setFont(new Font(Font.SERIF, Font.BOLD, 21)); g.setColor(GOLD);
                g.drawString(title, 30, 34); g.drawLine(23, 44, w - 24, 44); g.dispose();
            }
        };
    }
}
