package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.swing.JTextField;
import java.awt.*;

/** Placeholder is visual only; the actual answer text is never modified. */
final class AnswerField extends JTextField {
    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (!getText().isEmpty() || hasFocus()) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setFont(getFont().deriveFont(Font.ITALIC));
            g.setColor(new Color(159, 151, 129));
            FontMetrics metrics = g.getFontMetrics();
            g.drawString("Your answer...", getInsets().left + 6,
                    (getHeight() - metrics.getHeight()) / 2 + metrics.getAscent());
        } finally {
            g.dispose();
        }
    }
}
