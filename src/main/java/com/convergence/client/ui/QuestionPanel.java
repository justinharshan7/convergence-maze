package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.swing.*;
import java.awt.*;

/** Wizard portrait and parchment controls; GamePanel retains all network/action handling. */
final class QuestionPanel extends JPanel {
    final JTextArea prompt = new JTextArea(4, 12);
    final JTextField answer = new AnswerField();
    final JTextArea status = new JTextArea(2, 12);
    final JButton submit = new JButton("Answer");
    final JButton hint = new JButton("Need a hint?");
    final JTextArea hintText = new JTextArea(3, 12);
    final JButton cancel = new JButton("Cancel");
    private final Timer feedbackClose = new Timer(1600, event -> { });
    private final JScrollPane scroll;
    private final ParchmentPanel parchment = new ParchmentPanel();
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
        // Only question and hint content scroll; the parchment and controls stay anchored.

        QuestionScrollBody body = new QuestionScrollBody(prompt, hint, hintText);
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
        scroll = new JScrollPane(body);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        GameTheme.history(scroll);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        parchment.add(scroll, BorderLayout.CENTER);
        add(parchment);
        feedbackClose.setRepeats(false);
    }

    void setKind(String kind) {
        feedbackClose.stop();
        this.kind = kind;
        boolean gate = kind.equals("GATE");
        boolean guide = kind.equals("EXIT");
        boolean celebration = kind.equals("WIN");
        title.setText(gate ? "The Gatekeeper"
                : kind.equals("FINAL") ? "The Final Trial"
                : kind.equals("WIN") ? "Land of Wonders" : guide ? "The Way Forward" : "The Riddle Keeper");
        portrait.finale(kind.equals("FINAL") || kind.equals("WIN") || guide);
        portrait.victory(kind.equals("WIN"));
        portrait.gatekeeper(gate);
        answer.setVisible(!gate && !guide && !celebration);
        submit.setVisible(!guide && !celebration); cancel.setVisible(!celebration); cancel.setText(guide ? "Let's go" : "Cancel");
        submit.setText(gate ? "Place Keys" : "Answer");
        hint.setVisible(false);
        hint.setEnabled(true);
        hintText.setText("");
        hintText.setVisible(false);
        scroll.getViewport().setViewPosition(new Point());
        portrait.react(WizardPortrait.Reaction.NEUTRAL);
        answer.setEnabled(true);
        submit.setEnabled(true);
        cancel.setEnabled(true);
        String text = switch (kind) {
            case "GATE" -> "Three keys for passage. Make your offering.";
            case "CLUE" -> "A riddle to guide your partner.";
            case "FINAL" -> "Together, complete the final challenge.";
            case "WIN" -> "Your shared adventure awaits.";
            case "EXIT" -> "The final trial is complete.";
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

    void setHintAvailable(boolean available) {
        hint.setVisible(available && (kind.equals("KEY") || kind.equals("CLUE") || kind.equals("FINAL")));
        revalidate();
        repaint();
    }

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
        feedbackClose.setInitialDelay(kind.equals("GATE") ? 3200 : 1600);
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

    String submission() { return kind.equals("GATE") ? "PLACE_KEYS" : answer.getText(); }

    WizardPortrait.Reaction reaction() { return portrait.reaction(); }

    @Override public void removeNotify() {
        feedbackClose.stop();
        super.removeNotify();
    }

    @Override public boolean isOptimizedDrawingEnabled() { return false; }

    @Override public void doLayout() {
        title.setFont(new Font(Font.SERIF, Font.BOLD,
                Math.max(16, Math.min(23, getWidth() / 15))));
        double portraitShare = getHeight() < 700 ? 0.26 : 0.36;
        int portraitHeight = Math.max(0, (int) Math.min(getHeight() * portraitShare, getWidth() * 1.02));
        portrait.setBounds(0, 0, getWidth(), portraitHeight);

        // Overlap the transparent top margin of the scroll with the wizard's robe.

        int paperY = Math.max(0, portraitHeight - 18);
        parchment.setBounds(0, paperY, getWidth(), Math.max(0, getHeight() - paperY));
        setComponentZOrder(parchment, 0);
    }
}
