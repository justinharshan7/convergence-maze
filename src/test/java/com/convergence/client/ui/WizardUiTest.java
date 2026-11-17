package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import javax.swing.SwingUtilities;
import java.awt.*;
import static org.junit.Assert.*;

public class WizardUiTest {
    private InteractionPrompt hint(WizardPlayArea area) {
        for (Component child : area.getComponents()) {
            if (child instanceof InteractionPrompt hint) return hint;
        }
        throw new AssertionError("Missing key prompt");
    }

    @Test public void keyHintFollowsAuthoritativeTileAndHidesDuringQuestionsRewardsAndEnd()
            throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            MazePanel maze = new MazePanel();
            maze.setTeam(0);
            QuestionPanel questions = new QuestionPanel();
            questions.setVisible(false);
            WizardPlayArea area = new WizardPlayArea(maze, questions);
            maze.setView(4, 3, "#####/##.##/##1../##.##/#####");
            area.refreshPrompt();
            assertTrue(hint(area).available());
            assertFalse(hint(area).contains(5, 5));
            questions.setVisible(true);
            area.refreshPrompt();
            assertFalse(hint(area).available());
            questions.setVisible(false);
            maze.keyCollected(0, 1);
            area.refreshPrompt();
            assertFalse(hint(area).available());
            maze.setView(4, 4, "#####/##.##/##2../##.##/#####");
            area.refreshPrompt();
            assertTrue(hint(area).available());
            area.endRound();
            assertFalse(hint(area).available());
        });
    }

    @Test public void wideWindowUsesWallMarginWithoutChangingTheMazeBounds() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            MazePanel maze = new MazePanel();
            QuestionPanel questions = new QuestionPanel();
            questions.setVisible(false);
            WizardPlayArea area = new WizardPlayArea(maze, questions);
            area.setSize(1700, 960);
            area.doLayout();
            Rectangle original = maze.getBounds();
            questions.setVisible(true);
            area.doLayout();
            assertEquals(original, maze.getBounds());
            assertTrue(questions.getWidth() >= 300);
            assertEquals(960, questions.getHeight());
            int squareLeft = maze.getX() + (maze.getWidth() - 960) / 2;
            assertTrue(questions.getX() + questions.getWidth() <= squareLeft);
        });
    }

    @Test public void narrowWindowReservesSeparateColumnRatherThanCoveringTheMaze() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            MazePanel maze = new MazePanel();
            QuestionPanel questions = new QuestionPanel();
            WizardPlayArea area = new WizardPlayArea(maze, questions);
            area.setSize(760, 600);
            area.doLayout();
            assertTrue(questions.getWidth() >= 220);
            assertTrue(questions.getX() + questions.getWidth() <= maze.getX());
            assertTrue(maze.getWidth() >= 400);
        });
    }

    @Test public void wizardArtworkIsCachedTransparentAndQuestionTextStaysWrapped() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            assertSame(WizardAssets.PORTRAIT, WizardAssets.PORTRAIT);
            assertTrue(WizardAssets.PORTRAIT.getColorModel().hasAlpha());
            assertTrue(WizardAssets.PORTRAIT.getWidth() <= 640);
            QuestionPanel panel = new QuestionPanel();
            panel.setKind("CLUE");
            panel.status.setText("One submission. Cancel to leave this clue.");
            assertTrue(panel.prompt.getLineWrap());
            assertTrue(panel.status.getLineWrap());
            assertFalse(panel.prompt.isEditable());
            assertTrue(panel.answer.isEditable());
        });
    }

    @Test public void reactionsFollowFeedbackAndNewQuestionsCancelCompletion() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            QuestionPanel panel = new QuestionPanel();
            panel.setKind("KEY");
            panel.retryReaction();
            assertEquals(WizardPortrait.Reaction.WRONG, panel.reaction());
            panel.finishReaction(false, () -> fail("Old completion must be cancelled"));
            assertEquals(WizardPortrait.Reaction.CORRECT, panel.reaction());
            assertFalse(panel.submit.isEnabled());
            panel.setKind("CLUE");
            assertTrue(panel.submit.isEnabled());
            panel.retryReaction();
            assertEquals(WizardPortrait.Reaction.NEUTRAL, panel.reaction());
            panel.finishReaction(true, () -> fail("Clue completion must be cancelled"));
            assertEquals(WizardPortrait.Reaction.SUBMITTED, panel.reaction());
            panel.setKind("FINAL");
            panel.correctReaction();
            assertEquals(WizardPortrait.Reaction.CORRECT, panel.reaction());
            panel.setVisible(false);
        });
    }

    @Test public void transparentOverlapUsesFullRepaintingAndSingleNonBlittingViewport() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            QuestionPanel panel = new QuestionPanel();
            panel.prompt.setText("What is the freezing point of water in Celsius "
                    + "at standard atmospheric pressure?");
            WizardPlayArea area = new WizardPlayArea(new MazePanel(), panel);
            assertFalse(area.isOptimizedDrawingEnabled());
            assertFalse(panel.isOptimizedDrawingEnabled());
            javax.swing.JScrollPane scroll = MenuUiTest.find(panel, javax.swing.JScrollPane.class);
            assertNotNull(scroll);
            assertEquals(javax.swing.JViewport.SIMPLE_SCROLL_MODE, scroll.getViewport().getScrollMode());
            assertTrue(scroll.getViewport().getView() instanceof QuestionScrollBody);
            assertTrue(scroll.getParent() instanceof ParchmentPanel);
            assertEquals(Font.SANS_SERIF, panel.prompt.getFont().getFamily());
            assertSame(WizardAssets.PLEASED, WizardAssets.PLEASED);
            assertTrue(WizardAssets.STERN.getColorModel().hasAlpha());
        });
    }

    @Test public void hintControlsFollowAvailabilityForEveryQuestionKind() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            QuestionPanel panel = new QuestionPanel();
            panel.setKind("KEY");
            assertFalse(panel.hint.isVisible());
            panel.setHintAvailable(true);
            assertTrue(panel.hint.isVisible());
            panel.showHint("Consider a useful pattern.");
            assertTrue(panel.hintText.isVisible());
            assertFalse(panel.hint.isEnabled());
            assertEquals("Hint: Consider a useful pattern.", panel.hintText.getText());
            panel.setKind("FINAL");
            assertTrue(panel.hint.isEnabled());
            assertFalse(panel.hintText.isVisible());
            assertEquals("", panel.hintText.getText());
            panel.setKind("CLUE");
            panel.setHintAvailable(true);
            assertTrue(panel.hint.isVisible());
            panel.setHintAvailable(false);
            assertFalse(panel.hint.isVisible());
            for (String kind : new String[]{"GATE", "WIN"}) {
                panel.setKind(kind);
                panel.setHintAvailable(true);
                assertFalse(panel.hint.isVisible());
            }
        });
    }
}
