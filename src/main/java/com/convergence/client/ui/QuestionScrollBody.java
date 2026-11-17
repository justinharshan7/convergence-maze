package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.swing.*;
import java.awt.*;

/** Width-wrapped question and hint content; the surrounding portrait and parchment never scroll. */
final class QuestionScrollBody extends JPanel implements Scrollable {
    private final JTextArea question;
    private final JButton hint;
    private final JTextArea guidance;
    private static final int GAP = 9;

    QuestionScrollBody(JTextArea question, JButton hint, JTextArea guidance) {
        super(null);
        this.question = question;
        this.hint = hint;
        this.guidance = guidance;
        setOpaque(false);
        add(question);
        add(hint);
        add(guidance);
    }

    private int textHeight(JTextArea text, int width) {
        text.setSize(Math.max(1, width), Short.MAX_VALUE);
        return text.getPreferredSize().height;
    }

    @Override public Dimension getPreferredSize() {
        int width = getParent() instanceof JViewport viewport
                ? viewport.getExtentSize().width : getWidth();
        if (width <= 0) width = 230;
        int height = textHeight(question, width);
        if (hint.isVisible()) height += GAP + hint.getPreferredSize().height;
        if (guidance.isVisible()) height += GAP + textHeight(guidance, width);
        return new Dimension(width, height);
    }

    @Override public void doLayout() {
        int width = getWidth();
        int height = textHeight(question, width);
        question.setBounds(0, 0, width, height);
        if (hint.isVisible()) {
            int buttonHeight = hint.getPreferredSize().height;
            hint.setBounds(0, height + GAP, width, buttonHeight);
            height += GAP + buttonHeight;
        }
        if (guidance.isVisible()) {
            guidance.setBounds(0, height + GAP, width, textHeight(guidance, width));
        }
    }

    @Override public Dimension getPreferredScrollableViewportSize() { return new Dimension(230, 180); }

    @Override public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
        return 20;
    }

    @Override public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        return Math.max(20, visible.height - 30);
    }

    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }
}
