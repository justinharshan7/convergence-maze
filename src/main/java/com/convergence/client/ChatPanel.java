package com.convergence.client;

import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.function.Consumer;

/** OWNER: Member 1. Cross-team chat box (basic version works). */
public class ChatPanel extends JPanel {
    private final JTextArea log = new JTextArea(8, 22);
    private final JTextField input = new JTextField();

    public ChatPanel(Consumer<String> onSend, Runnable onDone) {
        super(new BorderLayout());
        log.setEditable(false);
        log.setLineWrap(true);
        add(new JScrollPane(log), BorderLayout.CENTER);
        add(input, BorderLayout.SOUTH);
        setPreferredSize(new Dimension(220, 200));
        input.addActionListener(e -> {
            String text = input.getText().trim();
            if (!text.isEmpty()) onSend.accept(text);
            input.setText("");
            onDone.run();
        });
    }

    public void addMessage(String line) {
        log.append(line + "\n");
        log.setCaretPosition(log.getDocument().getLength());
    }
}
