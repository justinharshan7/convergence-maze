package com.convergence.client;

import javax.swing.*;
import java.awt.*;

/** Wizard portrait and parchment controls; GameWindow retains all network/action handling. */
final class QuestionPanel extends JPanel {
    final JTextArea prompt = new JTextArea(4, 12);
    final JTextField answer = new AnswerField();
    final JTextArea status = new JTextArea(3, 12);
    final JButton submit = new JButton("Answer");
    final JButton hint = new JButton("Need a hint?");
    final JTextArea hintText = new JTextArea(3, 12);
    final JButton cancel = new JButton("Cancel");
    private final Timer feedbackClose = new Timer(1600, event -> { });
    private final JScrollPane scroll;
    private String kind = "KEY";
    private final WizardPortrait portrait = new WizardPortrait();
    private final JLabel title = new JLabel("The Riddle Keeper", JLabel.CENTER);
    private final JTextArea introduction = new JTextArea("Answer my riddle to claim the key.", 2, 12);

    QuestionPanel() {
        super(null);
        setOpaque(false);
        setMinimumSize(new Dimension(0, 0));
        portrait.setPreferredSize(new Dimension(300, 280));
        add(portrait);
        ParchmentPanel parchment = new ParchmentPanel();
        JPanel heading = new JPanel(new GridLayout(0, 1, 0, 7));
        heading.setOpaque(false);
        title.setFont(new Font(Font.SERIF, Font.BOLD, 23));
        title.setForeground(new Color(47, 31, 16));
        introduction.setFont(new Font(Font.SERIF, Font.ITALIC, 13));
        introduction.setForeground(new Color(76, 51, 25));
        introduction.setEditable(false);
        introduction.setFocusable(false);
        introduction.setOpaque(false);
        introduction.setLineWrap(true);
        introduction.setWrapStyleWord(true);
        heading.add(title);
        heading.add(introduction);
        parchment.add(heading, BorderLayout.NORTH);

        // Questions stay real wrapped text; artwork never contains question content.

        prompt.setEditable(false);
        prompt.setFocusable(false);
        prompt.setLineWrap(true);
        prompt.setWrapStyleWord(true);
        prompt.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 17));
        prompt.setForeground(new Color(45, 30, 18));
        prompt.setOpaque(false);
        parchment.add(prompt, BorderLayout.CENTER);
        GameTheme.input(answer);
        answer.setFont(new Font(Font.SERIF, Font.PLAIN, 16));
        answer.getAccessibleContext().setAccessibleName("Your answer");
        answer.setToolTipText("Type your answer, then press Enter or Answer.");
        GameTheme.button(submit);
        GameTheme.button(cancel);
        for (JButton button : new JButton[]{submit, cancel}) {
            button.setFont(new Font(Font.SERIF, Font.BOLD, 16));
            button.setPreferredSize(new Dimension(0, 38));
        }
        JPanel controls = new JPanel(new BorderLayout(0, 9));
        controls.setOpaque(false);
        answer.setPreferredSize(new Dimension(0, 34));
        JPanel entry = new JPanel(new BorderLayout(0, 7));
        entry.setOpaque(false);
        JPanel guidance = new JPanel(new BorderLayout(0, 5));
        guidance.setOpaque(false);
        GameTheme.button(hint);
        hint.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        hint.setToolTipText("Request optional guidance. No time penalty.");
        hintText.setEditable(false);
        hintText.setFocusable(false);
        hintText.setOpaque(false);
        hintText.setLineWrap(true);
        hintText.setWrapStyleWord(true);
        hintText.setForeground(new Color(45, 30, 18));
        hintText.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        hintText.setVisible(false);
        guidance.add(hint, BorderLayout.NORTH);
        guidance.add(hintText, BorderLayout.CENTER);
        entry.add(guidance, BorderLayout.NORTH);
        entry.add(answer, BorderLayout.SOUTH);
        controls.add(entry, BorderLayout.NORTH);
        JPanel buttons = new JPanel(new GridLayout(1, 2, 9, 0));
        buttons.setOpaque(false);
        buttons.add(submit);
        buttons.add(cancel);
        controls.add(buttons, BorderLayout.CENTER);
        status.setEditable(false);
        status.setFocusable(false);
        status.setOpaque(false);
        status.setLineWrap(true);
        status.setWrapStyleWord(true);
        status.setFont(new Font(Font.SERIF, Font.PLAIN, 13));
        status.setForeground(new Color(71, 46, 24));
        controls.add(status, BorderLayout.SOUTH);
        parchment.add(controls, BorderLayout.SOUTH);
        scroll = new JScrollPane(parchment);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        GameTheme.history(scroll);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        add(scroll);
        feedbackClose.setRepeats(false);
    }

    void setKind(String kind) {
        feedbackClose.stop();
        this.kind = kind;
        hint.setVisible(kind.equals("KEY") || kind.equals("FINAL"));
        hint.setEnabled(true);
        hintText.setText("");
        hintText.setVisible(false);
        portrait.react(WizardPortrait.Reaction.NEUTRAL);
        answer.setEnabled(true);
        submit.setEnabled(true);
        cancel.setEnabled(true);
        String text = switch (kind) {
            case "CLUE" -> "A riddle to guide your partner.";
            case "FINAL" -> "Together, complete the final challenge.";
            case "WIN" -> "Your shared adventure awaits.";
            default -> "Answer my riddle to claim the key.";
        };
        introduction.setText(text);
    }

    @Override public void setVisible(boolean visible) {
        boolean opening = visible && !isVisible();
        if (!visible) feedbackClose.stop();
        super.setVisible(visible);
        if (opening && portrait != null) portrait.appear();
    }

    // Reactions use only server feedback; clue correctness is never inferred by the client.

    void showHint(String guidance) {
        hintText.setText("Hint: " + guidance);
        hintText.setVisible(true);
        hint.setEnabled(false);
        revalidate();
        repaint();
    }

    void retryReaction() {
        if (!kind.equals("CLUE")) portrait.react(WizardPortrait.Reaction.WRONG);
    }

    void correctReaction() { portrait.react(WizardPortrait.Reaction.CORRECT); }

    void finishReaction(boolean clue, Runnable close) {
        feedbackClose.stop();
        portrait.react(clue ? WizardPortrait.Reaction.SUBMITTED : WizardPortrait.Reaction.CORRECT);
        answer.setEnabled(false);
        submit.setEnabled(false);
        cancel.setEnabled(false);
        hint.setEnabled(false);
        for (var listener : feedbackClose.getActionListeners()) {
            feedbackClose.removeActionListener(listener);
        }
        feedbackClose.addActionListener(event -> close.run());
        feedbackClose.start();
    }

    WizardPortrait.Reaction reaction() { return portrait.reaction(); }

    @Override public void removeNotify() {
        feedbackClose.stop();
        super.removeNotify();
    }

    @Override public boolean isOptimizedDrawingEnabled() { return false; }

    @Override public void doLayout() {
        title.setFont(new Font(Font.SERIF, Font.BOLD,
                Math.max(16, Math.min(23, getWidth() / 15))));
        int portraitHeight = Math.max(0, (int) Math.min(getHeight() * 0.36, getWidth() * 1.02));
        portrait.setBounds(0, 0, getWidth(), portraitHeight);

        // Overlap the transparent top margin of the scroll with the wizard's robe.

        int paperY = Math.max(0, portraitHeight - 18);
        scroll.setBounds(0, paperY, getWidth(), Math.max(0, getHeight() - paperY));
        setComponentZOrder(scroll, 0);
    }
}
