package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.swing.*;
import java.awt.*;

/** Fixed parchment artwork and controls surrounding the independently scrolling riddle body. */
final class ParchmentPanel extends JPanel implements Scrollable {
    ParchmentPanel() {
        super(new BorderLayout(0, 12));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(48, 35, 42, 35));
    }

    @Override public Dimension getPreferredSize() {
        // Reserve the painted rolls as a proportion, then fit all wrapped content below them.

        Insets insets = getInsets();
        int content = super.getPreferredSize().height - insets.top - insets.bottom;
        return new Dimension(320, Math.max(540, (int) Math.ceil(content / 0.75)));
    }

    @Override public void doLayout() {
        Insets needed = new Insets(Math.max(58, (int) (getHeight() * 0.13)),
                Math.max(26, (int) (getWidth() * 0.14)),
                Math.max(52, (int) (getHeight() * 0.14)),
                Math.max(26, (int) (getWidth() * 0.14)));
        if (!getInsets().equals(needed)) {
            setBorder(BorderFactory.createEmptyBorder(needed.top, needed.left,
                    needed.bottom, needed.right));
        }
        super.doLayout();
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(WizardAssets.SCROLL, 0, 0, getWidth(), getHeight(), null);
        } finally {
            g.dispose();
        }
        super.paintComponent(graphics);
    }

    @Override public Dimension getPreferredScrollableViewportSize() {
        return new Dimension(300, 390);
    }

    @Override public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
        return 20;
    }

    @Override public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        return Math.max(20, visible.height - 30);
    }

    @Override public boolean getScrollableTracksViewportWidth() { return true; }

    @Override public boolean getScrollableTracksViewportHeight() {
        return getParent() != null && getParent().getHeight() >= getPreferredSize().height;
    }
}
