package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.text.DefaultCaret;
import java.awt.Dimension;

/** OWNER: Member 1. Wrapped history shared by chat and notifications. */
final class MessageHistory extends JScrollPane {
    private final JTextArea text = new JTextArea();

    MessageHistory() {
        text.setEditable(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        ((DefaultCaret) text.getCaret()).setUpdatePolicy(DefaultCaret.NEVER_UPDATE);
        setViewportView(text);
        GameTheme.text(text);
        text.setFont(new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 16));
        text.setMargin(new java.awt.Insets(12, 12, 12, 12));
        GameTheme.history(this);
        setHorizontalScrollBarPolicy(HORIZONTAL_SCROLLBAR_NEVER);
        setMinimumSize(new Dimension(0, 0));
    }

    // Follow new entries only when the reader was at the bottom and has not scrolled away.

    void clear() { text.setText(""); }

    void addMessage(String line) {
        var bar = getVerticalScrollBar();
        int previous = bar.getValue();
        boolean follow = !bar.getValueIsAdjusting()
                && previous + bar.getVisibleAmount() >= bar.getMaximum() - 2;
        text.append(line + "\n");
        if (follow) SwingUtilities.invokeLater(() -> {
            if (!bar.getValueIsAdjusting() && bar.getValue() == previous) {
                bar.setValue(bar.getMaximum());
            }
        });
    }
}
