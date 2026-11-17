package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.game.*;
import com.convergence.net.NetTestClient;
import com.convergence.net.server.host.HostedServer;
import com.convergence.net.server.recovery.GameLines;
import com.convergence.server.QuestionBank;
import org.junit.Test;
import javax.swing.SwingUtilities;
import static org.junit.Assert.*;

/** Hint availability comes from the server; numeric answer text never leaves it. */
public class QuestionHintAvailabilityTest {
    @Test public void clueHintsDoNotConsumeCluesSendDirectionsOrReleaseCheckpoints() throws Exception {
        QuestionBank bank = new QuestionBank(); bank.load();
        GameState state = new GameState(bank);
        Player a = state.addPlayer("A"), b = state.addPlayer("B");
        Maze maze = Maze.load();
        for (Player player : new Player[]{a, b}) for (int n = 1; n <= 3; n++) {
            MapObject clue = maze.object(player.team, TileType.CLUE, n);
            player.row = clue.row(); player.col = clue.col();
            var question = state.interact(player.id);
            assertEquals("CLUE", question.kind());
            var before = state.checkpointFor(player.id);
            assertFalse(before.submitted());
            for (int retry = 0; retry < 2; retry++) {
                var hint = state.questionHint(player.id, question.id());
                assertEquals("QUESTION_HINT", hint.status());
                assertFalse(hint.text().isBlank());
                assertNull(hint.hint());
                assertEquals(before, state.checkpointFor(player.id));
                assertEquals(question, state.interact(player.id));
                assertTrue(state.hintsForRoute(1 - player.team).isEmpty());
            }
        }
    }

    @Test public void numericKeyIsDeniedEvenWhenItsPromptHasStoredWordGuidance() throws Exception {
        QuestionBank bank = new QuestionBank(); bank.load();
        var key = bank.questions(QuestionBank.Category.KEY).stream()
                .filter(q -> !bank.hint(q).isBlank()).findFirst().orElseThrow();
        assertEquals("", bank.hint(new QuestionBank.Question(key.text, "42")));
        assertFalse(bank.hint(key).isBlank());
    }

    @Test public void uiUsesOnlyMatchingAvailabilityAndDoesNotCarryItToTheNextQuestion() throws Exception {
        MenuUiTest.RecordingClient client = new MenuUiTest.RecordingClient();
        GamePanel[] game = new GamePanel[1];
        SwingUtilities.invokeAndWait(() -> game[0] = new GamePanel("A", client));
        try {
            client.session().handle("START");
            game[0].receive("QUESTION word CLUE What has hands but cannot clap?");
            game[0].receive("QUESTION_HINT_AVAILABLE word 1"); MenuUiTest.flush();
            SwingUtilities.invokeAndWait(() -> {
                QuestionPanel panel = MenuUiTest.find(game[0], QuestionPanel.class);
                assertTrue(panel.hint.isVisible()); panel.hint.doClick();
            });
            assertTrue(client.sent.contains("REQUEST_HINT word"));
            game[0].receive("QUESTION numeric KEY What is 12 + 8?");
            game[0].receive("QUESTION_HINT_AVAILABLE numeric 0");
            game[0].receive("QUESTION_HINT_AVAILABLE word 1"); MenuUiTest.flush();
            SwingUtilities.invokeAndWait(() ->
                    assertFalse(MenuUiTest.find(game[0], QuestionPanel.class).hint.isVisible()));
        } finally { SwingUtilities.invokeAndWait(game[0]::stop); }
    }

    @Test public void realServerReportsNumericAndWordOptionsAndKeepsClueHintsPrivate() throws Exception {
        try (HostedServer host = HostedServer.start(0, false);
             NetTestClient a = new NetTestClient(host.port());
             NetTestClient b = new NetTestClient(host.port());
             NetTestClient observer = new NetTestClient(host.port())) {
            a.send("JOIN A"); a.until("SESSION "); b.send("JOIN B"); b.until("SESSION ");
            a.send("READY"); b.send("READY"); a.until("START"); b.until("START");
            GameState state = host.server().getState();
            Player player = state.getPlayer(1); Maze maze = Maze.load();
            QuestionBank solutions = new QuestionBank(); solutions.load();
            for (int n = 1; n <= 9; n++) {
                MapObject key = maze.object(0, TileType.KEY, n);
                player.row = key.row(); player.col = key.col();
                a.send("INTERACT"); String[] question = a.until("QUESTION ").split(" ", 4);
                var assigned = solutions.questions(QuestionBank.Category.KEY).stream()
                        .filter(q -> q.text.equals(question[3])).findFirst().orElseThrow();
                boolean available = !solutions.hint(assigned).isBlank();
                assertEquals("QUESTION_HINT_AVAILABLE " + question[1] + " " + (available ? 1 : 0),
                        a.until("QUESTION_HINT_AVAILABLE "));
                a.send("REQUEST_HINT " + question[1]);
                if (available) assertTrue(a.until("QUESTION_HINT ").endsWith(solutions.hint(assigned)));
                else assertTrue(a.until("INTERACTION ").contains(" UNAVAILABLE "));
            }
            MapObject clue = maze.object(0, TileType.CLUE, 1);
            player.row = clue.row(); player.col = clue.col();
            a.send("INTERACT"); String[] question = a.until("QUESTION ").split(" ", 4);
            assertEquals("CLUE", question[2]);
            assertEquals("QUESTION_HINT_AVAILABLE " + question[1] + " 1",
                    a.until("QUESTION_HINT_AVAILABLE "));
            a.send("REQUEST_HINT " + question[1]); a.until("QUESTION_HINT ");
            b.expectNone("QUESTION_HINT", 100); observer.expectNone("QUESTION_HINT", 100);
            assertFalse(state.checkpointFor(1).submitted());
            assertTrue(state.hintsForRoute(1).isEmpty());
            assertEquals("QUESTION_HINT_AVAILABLE " + question[1] + " 1",
                    GameLines.hintAvailability(state, 1, question[1]));
        }
    }
}
