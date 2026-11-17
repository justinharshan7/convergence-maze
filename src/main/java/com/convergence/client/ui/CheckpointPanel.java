package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Dimension;

/** OWNER: Member 1. Persistent checkpoint feedback; server fields decide release. */
public class CheckpointPanel extends JPanel {
    private final JLabel status = new JLabel(" ");

    public CheckpointPanel() {
        super(new BorderLayout());
        GameTheme.surface(this);
        GameTheme.label(status, true);
        add(status, BorderLayout.CENTER);
        setMinimumSize(new Dimension(0, 0));
        setVisible(false);
    }

    public void setStatus(int number, boolean submitted, boolean hintReady, boolean released) {
        setVisible(number != 0);
        if (number == 0) { status.setText(" "); return; }
        String action;
        if (released) action = "Released. Follow your hint.";
        else if (!submitted && !hintReady) action = "Answer (E); waiting for hint.";
        else if (!submitted) action = "Hint ready. Answer (E).";
        else action = "Submitted. Waiting for hint.";
        status.setText("Checkpoint " + number + ": " + action);
    }
}
