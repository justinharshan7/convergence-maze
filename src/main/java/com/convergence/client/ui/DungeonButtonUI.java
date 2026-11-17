package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicGraphicsUtils;
import java.awt.Graphics;
import java.awt.Rectangle;

/** OWNER: Harshan. Shared button states with normal Swing actions and keyboard bindings. */
final class DungeonButtonUI extends BasicButtonUI {
    @Override public void paint(Graphics graphics, JComponent component) {
        AbstractButton button = (AbstractButton) component;
        var model = button.getModel();
        graphics.setColor(!button.isEnabled() ? GameTheme.SURFACE
                : model.isArmed() && model.isPressed() ? GameTheme.PRESSED
                : model.isRollover() ? GameTheme.HOVER : GameTheme.CONTROL);
        graphics.fillRect(0, 0, button.getWidth(), button.getHeight());

        // A restrained inner bevel complements the existing focus and state border.

        graphics.setColor(new java.awt.Color(223, 184, 102, button.isEnabled() ? 110 : 35));
        graphics.drawRect(3, 3, button.getWidth() - 7, button.getHeight() - 7);
        graphics.setColor(new java.awt.Color(0, 0, 0, 85));
        graphics.drawLine(4, button.getHeight() - 5, button.getWidth() - 5, button.getHeight() - 5);
        super.paint(graphics, component);
    }

    @Override protected void paintText(Graphics graphics, JComponent component,
                                       Rectangle bounds, String text) {
        AbstractButton button = (AbstractButton) component;
        graphics.setColor(button.isEnabled() ? GameTheme.TEXT : GameTheme.MUTED);
        BasicGraphicsUtils.drawStringUnderlineCharAt(graphics, text,
                button.getDisplayedMnemonicIndex(), bounds.x,
                bounds.y + graphics.getFontMetrics().getAscent());
    }
}
