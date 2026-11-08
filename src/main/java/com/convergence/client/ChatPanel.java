package com.convergence.client;

import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.JButton;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.function.Consumer;

/** OWNER: Member 1. Player-only chat history and shared Enter/Send input action. */
public class ChatPanel extends JPanel {
    private final MessageHistory history = new MessageHistory();
    private final JTextField input = new JTextField();

    public ChatPanel(Consumer<String> onSend, Runnable onDone) {
        super(new BorderLayout());
        GameTheme.section(this, "Team Chat");
        add(history, BorderLayout.CENTER);
        JPanel controls = new JPanel(new BorderLayout(4, 0));
        JButton send = new JButton("Send");
        GameTheme.surface(controls);
        GameTheme.input(input);
        GameTheme.button(send);
        controls.add(input, BorderLayout.CENTER);
        controls.add(send, BorderLayout.EAST);
        add(controls, BorderLayout.SOUTH);
        setPreferredSize(new Dimension(220, 200));
        setMinimumSize(new Dimension(0, 120));
        Runnable sendMessage = () -> {
            String text = input.getText().trim();
            if (!text.isEmpty()) onSend.accept(text);
            input.setText("");
            onDone.run();
        };
        input.addActionListener(e -> sendMessage.run());
        send.addActionListener(e -> sendMessage.run());
    }

    public void addMessage(String line) {
        history.addMessage(line);
    }
}
