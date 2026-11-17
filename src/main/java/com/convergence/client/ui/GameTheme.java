package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.swing.*;
import javax.swing.border.AbstractBorder;
import javax.swing.text.JTextComponent;
import javax.swing.plaf.basic.BasicSplitPaneUI;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;

/** OWNER: Harshan. Client-only dungeon palette and styles; no gameplay or layout rules. */
final class GameTheme {
    static final Color SURFACE = new Color(18, 30, 30);
    static final Color FIELD = new Color(12, 25, 27);
    static final Color TEXT = new Color(242, 231, 208);
    static final Color MUTED = new Color(158, 151, 140);
    static final Color GOLD = new Color(193, 155, 83);
    static final Color EDGE = new Color(111, 87, 56);
    static final Color CONTROL = new Color(69, 52, 39);
    static final Color HOVER = new Color(98, 73, 45);
    static final Color PRESSED = new Color(46, 35, 29);

    private GameTheme() {}

    static void surface(JPanel panel) { panel.setBackground(SURFACE); }

    static void label(JLabel label, boolean accent) {
        label.setForeground(accent ? GOLD : TEXT);
    }

    static void section(JPanel panel, String title) {
        surface(panel);
        panel.setBorder(new DungeonSectionBorder(title));
    }

    static void text(JTextComponent text) {
        text.setBackground(FIELD);
        text.setForeground(TEXT);
        text.setCaretColor(GOLD);
        text.setSelectionColor(HOVER);
        text.setSelectedTextColor(TEXT);
        text.setDisabledTextColor(MUTED);
    }

    // Preserve native control insets and key bindings while drawing our own focus outline.

    static void input(JTextField input) {
        text(input);
        input.setBorder(new ControlBorder(input.getInsets()));
        repaintOnFocus(input);
    }

    static void button(JButton button) {
        Insets insets = button.getInsets();
        button.setUI(new DungeonButtonUI());
        button.setBorder(new ControlBorder(insets));
        button.setForeground(TEXT);
        button.setRolloverEnabled(true);
        button.setContentAreaFilled(false);
        button.setOpaque(false);
        button.setFocusPainted(true);
        repaintOnFocus(button);
    }

    static void history(JScrollPane scroll) {
        scroll.setBorder(BorderFactory.createLineBorder(EDGE));
        scroll.getViewport().setBackground(FIELD);
        for (JScrollBar bar : new JScrollBar[]{scroll.getVerticalScrollBar(),
                scroll.getHorizontalScrollBar()}) {
            bar.setBackground(SURFACE);
            bar.setForeground(GOLD);
            bar.setUI(new javax.swing.plaf.basic.BasicScrollBarUI() {
                @Override protected void configureScrollBarColors() {
                    thumbColor = EDGE;
                    trackColor = FIELD;
                    thumbHighlightColor = GOLD;
                    thumbDarkShadowColor = SURFACE;
                    thumbLightShadowColor = EDGE;
                }

                @Override protected JButton createDecreaseButton(int orientation) {
                    return arrow(orientation);
                }

                @Override protected JButton createIncreaseButton(int orientation) {
                    return arrow(orientation);
                }

                private JButton arrow(int orientation) {
                    return new javax.swing.plaf.basic.BasicArrowButton(
                            orientation, SURFACE, EDGE, GOLD, FIELD);
                }
            });
        }
    }

    static void divider(JSplitPane split) {
        split.setBackground(SURFACE);
        if (split.getUI() instanceof BasicSplitPaneUI ui) {
            ui.getDivider().setBackground(EDGE);
        }
    }

    private static void repaintOnFocus(JComponent control) {
        control.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent event) { control.repaint(); }
            @Override public void focusLost(FocusEvent event) { control.repaint(); }
        });
    }

    private static final class ControlBorder extends AbstractBorder {
        private final Insets insets;

        ControlBorder(Insets insets) { this.insets = (Insets) insets.clone(); }

        @Override public Insets getBorderInsets(Component component) {
            return (Insets) insets.clone();
        }

        @Override public Insets getBorderInsets(Component component, Insets result) {
            result.set(insets.top, insets.left, insets.bottom, insets.right);
            return result;
        }

        @Override public void paintBorder(Component component, Graphics graphics,
                                          int x, int y, int width, int height) {
            boolean focused = component.isEnabled() && component.hasFocus();
            graphics.setColor(component.isEnabled() ? GOLD : EDGE);
            graphics.drawRect(x, y, width - 1, height - 1);
            if (focused) {
                graphics.setColor(TEXT);
                graphics.drawRect(x + 2, y + 2, width - 5, height - 5);
            }
        }
    }
}
