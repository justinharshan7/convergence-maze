package com.convergence.client;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Dimension;

/** OWNER: Member 1. Persistent gameplay and connection notices, separate from player chat. */
public class NotificationPanel extends JPanel {
    private final MessageHistory history = new MessageHistory();

    public NotificationPanel() {
        super(new BorderLayout());
        setBorder(BorderFactory.createTitledBorder("Notifications"));
        add(history, BorderLayout.CENTER);
        setMinimumSize(new Dimension(0, 80));
    }

    public void addMessage(String line) { history.addMessage(line); }
}
