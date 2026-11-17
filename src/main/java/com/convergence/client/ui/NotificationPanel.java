package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Dimension;

/** OWNER: Member 1. Persistent gameplay and connection notices, separate from player chat. */
public class NotificationPanel extends JPanel {
    private final MessageHistory history = new MessageHistory();

    public NotificationPanel() {
        super(new BorderLayout());
        GameTheme.section(this, "Notifications");
        add(history, BorderLayout.CENTER);
        setMinimumSize(new Dimension(0, 80));
    }

    void clear() { history.clear(); }

    public void addMessage(String line) { history.addMessage(line); }
}
