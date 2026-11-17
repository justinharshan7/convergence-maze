package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import static org.junit.Assert.*;

public class GatePresentationTest {
    @Test public void promptSitsBesideTheFaceAndDoesNotInterceptClicks() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            for (Dimension size : new Dimension[]{new Dimension(1600, 900), new Dimension(740, 600)}) {
                QuestionPanel q = new QuestionPanel(); q.setVisible(false);
                MazePanel maze = new MazePanel();
                WizardPlayArea area = new WizardPlayArea(maze, q);
                area.setSize(size); area.doLayout();
                InteractionPrompt hint = null;
                for (Component child : area.getComponents()) {
                    if (child instanceof InteractionPrompt candidate) hint = candidate;
                }
                assertNotNull(hint);
                int square = Math.min(maze.getWidth(), maze.getHeight());
                int centre = maze.getX() + maze.getWidth() / 2;
                assertTrue(hint.getX() >= centre + square / 10);
                assertTrue(hint.getX() + hint.getWidth() <= centre + square / 2);
                assertFalse(hint.contains(5, 5));
            }
        });
    }
    @Test public void gatePanelUsesAButtonAndDoesNotAskForATypedAnswer() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            QuestionPanel panel = new QuestionPanel(); panel.setKind("GATE");
            assertFalse(panel.answer.isVisible()); assertFalse(panel.hint.isVisible());
            assertEquals("Place Keys", panel.submit.getText());
            panel.answer.setText("forged"); assertEquals("PLACE_KEYS", panel.submission());
            panel.setKind("KEY"); assertTrue(panel.answer.isVisible());
            assertEquals("Answer", panel.submit.getText());
            assertTrue(GatekeeperAssets.PORTRAIT.getColorModel().hasAlpha());
        });
    }
    @Test public void menuCardIsTranslucentAndPavingNeverOverwritesTheMaze() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JPanel card = MenuScene.card("Lobby"); card.setSize(400, 300);
            BufferedImage image = new BufferedImage(400, 300, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics(); card.paint(g); g.dispose();
            int alpha = image.getRGB(200, 150) >>> 24;
            assertTrue(alpha > 0 && alpha < 255); assertFalse(card.isOpaque());
            BufferedImage margins = new BufferedImage(900, 600, BufferedImage.TYPE_INT_ARGB);
            g = margins.createGraphics();
            MasonryBackgroundPainter.paint(g, 900, 600, new Rectangle(150, 0, 600, 600));
            g.dispose();
            assertEquals(0, margins.getRGB(450, 300));
        });
    }
    @Test public void gamePanelSendsPlaceKeysThroughExistingAnswerCommand() throws Exception {
        MenuUiTest.RecordingClient client = new MenuUiTest.RecordingClient();
        GamePanel[] game = new GamePanel[1];
        SwingUtilities.invokeAndWait(() -> game[0] = new GamePanel("A", client));
        client.session().handle("START");
        SwingUtilities.invokeAndWait(() -> {});
        game[0].receive("QUESTION q99 GATE Place your three keys here.");
        SwingUtilities.invokeAndWait(() -> {});
        SwingUtilities.invokeAndWait(() -> {
            QuestionPanel question = findQuestion(game[0]);
            assertNotNull(question); question.submit.doClick();
            assertTrue(client.sent.contains("ANSWER q99 PLACE_KEYS"));
            game[0].stop();
        });
    }

    private QuestionPanel findQuestion(Container root) {
        for (Component child : root.getComponents()) {
            if (child instanceof QuestionPanel question) return question;
            if (child instanceof Container container) {
                QuestionPanel result = findQuestion(container);
                if (result != null) return result;
            }
        }
        return null;
    }

    @Test public void openingProgressIsSmoothRetainedAndResettable() {
        GateOpeningAnimation animation = new GateOpeningAnimation();
        assertEquals(1, animation.progress(1, 0), 0);
        animation.start(1, 100);
        assertEquals(0, animation.progress(1, 100), 0);
        assertEquals(0.5, animation.progress(1, 550000100L), 0.001);
        animation.start(1, 550000100L);
        assertEquals(1, animation.progress(1, 1100000100L), 0);
        assertFalse(animation.active(1100000100L));
        animation.clear(); assertEquals(1, animation.progress(1, 0), 0);
    }
}
