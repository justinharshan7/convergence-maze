package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import javax.swing.*;
import static org.junit.Assert.*;

/** Recovery updates the existing panel; tests run on Swing without opening a window. */
public class RecoveryUiTest {
    @Test public void recoveryShowsMissedHintsAndDeduplicatesAlreadyDisplayedDirections() throws Exception {
        MenuUiTest.RecordingClient client = new MenuUiTest.RecordingClient();
        GamePanel[] game = new GamePanel[1];
        SwingUtilities.invokeAndWait(() -> game[0] = new GamePanel("A", client));
        try {
            game[0].receive("HINT At Choice 1, go LEFT.");
            client.session().handle("RESTORE_BEGIN");
            game[0].receive("HINT At Choice 1, go LEFT.");
            game[0].receive("HINT At Choice 2, go DOWN.");
            client.session().handle("RESTORE_END");
            game[0].receive("HINT At Choice 2, go DOWN.");
            MenuUiTest.flush();
            SwingUtilities.invokeAndWait(() -> assertEquals(
                    "[hint] At Choice 1, go LEFT.\n[hint] At Choice 2, go DOWN.\n",
                    notices(game[0]).getText()));
        } finally { SwingUtilities.invokeAndWait(game[0]::stop); }
    }

    @Test public void freshRoundAllowsTheSameDirectionToBeDisplayedAgain() throws Exception {
        MenuUiTest.RecordingClient client = new MenuUiTest.RecordingClient();
        GamePanel[] game = new GamePanel[1];
        SwingUtilities.invokeAndWait(() -> game[0] = new GamePanel("A", client));
        try {
            game[0].receive("HINT At Choice 1, go LEFT.");
            client.session().handle("ROUND_END LOSE");
            client.session().handle("RESTART LOBBY");
            client.session().handle("RESTORE_BEGIN");
            game[0].receive("HINT At Choice 1, go LEFT.");
            client.session().handle("RESTORE_END");
            MenuUiTest.flush();
            SwingUtilities.invokeAndWait(() -> assertEquals(
                    "[hint] At Choice 1, go LEFT.\n", notices(game[0]).getText()));
        } finally { SwingUtilities.invokeAndWait(game[0]::stop); }
    }

    @Test public void sameRoundRecoveryPreservesTheOpenQuestionAndTypedAnswer() throws Exception {
        MenuUiTest.RecordingClient client = new MenuUiTest.RecordingClient();
        GamePanel[] game = new GamePanel[1];
        SwingUtilities.invokeAndWait(() -> game[0] = new GamePanel("A", client));
        try {
            client.session().handle("START");
            game[0].receive("QUESTION keyA1 KEY What freezes at zero Celsius?");
            MenuUiTest.flush();
            SwingUtilities.invokeAndWait(() -> {
                QuestionPanel question = MenuUiTest.find(game[0], QuestionPanel.class);
                question.answer.setText("water");
            });
            client.session().handle("RESTORE_BEGIN");
            game[0].receive("WELCOME 1 0");
            game[0].receive("VIEW 2 3 ...../...../...../...../.....");
            client.session().handle("RESTORE_END");
            client.session().handle("RESUME");
            MenuUiTest.flush();
            SwingUtilities.invokeAndWait(() -> {
                QuestionPanel question = MenuUiTest.find(game[0], QuestionPanel.class);
                assertTrue(question.isVisible());
                assertEquals("water", question.answer.getText());
                assertTrue(question.submit.isEnabled());
                question.submit.doClick();
            });
            assertTrue(client.sent.contains("ANSWER keyA1 water"));
        } finally { SwingUtilities.invokeAndWait(game[0]::stop); }
    }

    private static JTextArea notices(GamePanel game) {
        return MenuUiTest.find(MenuUiTest.find(game, NotificationPanel.class), JTextArea.class);
    }
}
