package com.convergence.client;

import javax.swing.*;
import java.awt.BorderLayout;

/** OWNER: Harshan. Question controls and appearance; GameWindow retains message/action handling. */
final class QuestionPanel extends JPanel {
    final JTextArea prompt = new JTextArea(3, 30);
    final JTextField answer = new JTextField();
    final JLabel status = new JLabel();
    final JButton submit = new JButton("Answer");
    final JButton cancel = new JButton("Cancel");

    QuestionPanel() {
        super(new BorderLayout());
        GameTheme.surface(this);
        prompt.setEditable(false);
        prompt.setLineWrap(true);
        prompt.setWrapStyleWord(true);
        GameTheme.text(prompt);
        GameTheme.input(answer);
        GameTheme.label(status, false);
        GameTheme.button(submit);
        GameTheme.button(cancel);
        add(prompt, BorderLayout.NORTH);
        JPanel controls = new JPanel(new BorderLayout());
        JPanel buttons = new JPanel();
        GameTheme.surface(controls);
        GameTheme.surface(buttons);
        controls.add(answer, BorderLayout.CENTER);
        buttons.add(submit);
        buttons.add(cancel);
        controls.add(buttons, BorderLayout.EAST);
        add(controls, BorderLayout.CENTER);
        add(status, BorderLayout.SOUTH);
    }
}
