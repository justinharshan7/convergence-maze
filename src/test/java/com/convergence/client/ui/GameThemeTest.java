package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

/** Offscreen model/focus rendering checks; no claim of live keyboard or mouse testing. */
public class GameThemeTest {
    private static class FocusButton extends JButton {
        boolean testFocus;
        FocusButton() { super("Answer"); }
        @Override public boolean hasFocus() { return testFocus; }
    }

    private BufferedImage paint(JComponent component) {
        component.setSize(120, 34);
        BufferedImage image = new BufferedImage(120, 34, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        component.paint(graphics); graphics.dispose();
        return image;
    }

    @Test public void buttonStatesAndFocusAreDistinctWithoutChangingSizeOrActions() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            FocusButton button = new FocusButton();
            Dimension original = button.getPreferredSize();
            GameTheme.button(button);
            assertEquals(original, button.getPreferredSize());
            assertEquals(GameTheme.CONTROL.getRGB(), paint(button).getRGB(5, 5));
            button.getModel().setRollover(true);
            assertEquals(GameTheme.HOVER.getRGB(), paint(button).getRGB(5, 5));
            button.getModel().setArmed(true); button.getModel().setPressed(true);
            assertEquals(GameTheme.PRESSED.getRGB(), paint(button).getRGB(5, 5));
            button.getModel().setArmed(false); button.getModel().setPressed(false);
            button.testFocus = true;
            assertEquals(GameTheme.TEXT.getRGB(), paint(button).getRGB(2, 2));
            button.setEnabled(false);
            assertEquals(GameTheme.SURFACE.getRGB(), paint(button).getRGB(5, 5));
            assertNotEquals(GameTheme.TEXT.getRGB(), paint(button).getRGB(2, 2));
            int[] clicks = {0}; button.addActionListener(event -> clicks[0]++);
            button.doClick(); assertEquals(0, clicks[0]);
            button.setEnabled(true); button.doClick(); assertEquals(1, clicks[0]);
        });
    }

    @Test public void questionControlsKeepMultiwordTextEnterAndCancelActions() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            QuestionPanel panel = new QuestionPanel();
            List<String> actions = new ArrayList<>();
            panel.answer.addActionListener(event -> actions.add(panel.answer.getText()));
            panel.submit.addActionListener(event -> actions.add(panel.answer.getText()));
            panel.cancel.addActionListener(event -> actions.add("cancel"));
            panel.answer.setText(" Deck of Cards ");
            panel.answer.postActionEvent(); panel.submit.doClick(); panel.cancel.doClick();
            assertEquals(List.of(" Deck of Cards ", " Deck of Cards ", "cancel"), actions);
            assertTrue(panel.prompt.getLineWrap()); assertTrue(panel.prompt.getWrapStyleWord());
            assertEquals(GameTheme.TEXT, panel.answer.getForeground());
            assertEquals(GameTheme.GOLD, panel.answer.getCaretColor());
            assertEquals(GameTheme.MUTED, panel.answer.getDisabledTextColor());
            assertNotNull(panel.answer.getInputMap().get(KeyStroke.getKeyStroke("ENTER")));
        });
    }

    @Test public void inputsKeepGeometryAndCheckpointFeedbackStaysCompactAndNeutral() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JTextField input = new JTextField("chat");
            Insets original = input.getInsets();
            Dimension size = input.getPreferredSize();
            GameTheme.input(input);
            assertEquals(original, input.getInsets());
            assertEquals(size, input.getPreferredSize());
            CheckpointPanel checkpoint = new CheckpointPanel();
            checkpoint.setStatus(1, false, false, false);
            assertTrue(checkpoint.getPreferredSize().height < 30);
            assertEquals(GameTheme.SURFACE, checkpoint.getBackground());
            checkpoint.setStatus(1, true, true, true);
            assertEquals(GameTheme.SURFACE, checkpoint.getBackground());
            JLabel label = (JLabel) checkpoint.getComponent(0);
            assertEquals(GameTheme.GOLD, label.getForeground());
            checkpoint.setStatus(0, false, false, true);
            assertFalse(checkpoint.isVisible());
        });
    }
}
