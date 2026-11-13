package com.convergence.game;

import com.convergence.server.QuestionBank;
import org.junit.Test;
import java.util.List;
import static org.junit.Assert.*;

public class QuestionHintTest {
    private final Maze maze = Maze.load();

    @Test public void bothRoutesGetStableKeyHintsWithoutCollectingOrUnlocking() throws Exception {
        QuestionBank bank = new QuestionBank(); bank.load();
        GameState state = new GameState(bank);
        Player a = state.addPlayer("A"), b = state.addPlayer("B");
        for (Player me : List.of(a, b)) for (int n = 1; n <= 9; n++) {
            MapObject key = maze.object(me.team, TileType.KEY, n);
            me.row = key.row(); me.col = key.col();
            var question = state.interact(me.id);
            String before = state.viewFor(me.id);
            var expected = bank.questions(QuestionBank.Category.KEY).stream()
                    .filter(q -> q.text.equals(question.text())).findFirst().orElseThrow();
            for (int retry = 0; retry < 3; retry++) {
                var hint = state.questionHint(me.id, question.id());
                assertEquals(bank.hint(expected).isBlank() ? "UNAVAILABLE" : "QUESTION_HINT", hint.status());
                if (!bank.hint(expected).isBlank()) assertEquals(bank.hint(expected), hint.text());
                assertEquals(question, state.interact(me.id));
                assertEquals(before, state.viewFor(me.id));
                assertFalse(state.gateOpen(me.team, (n - 1) / 3 + 1));
            }
            assertEquals("STALE", state.questionHint(me == a ? b.id : a.id, question.id()).status());
            state.cancel(me.id, question.id());
            assertEquals("STALE", state.questionHint(me.id, question.id()).status());
        }
    }

    @Test public void staleOffTileAndDisconnectedRequestsCannotRevealGuidance() throws Exception {
        GameState state = new GameState();
        Player a = state.addPlayer("A"); state.addPlayer("B");
        assertEquals("STALE", state.questionHint(999, "forged").status());
        MapObject key = maze.object(0, TileType.KEY, 1);
        a.row = key.row(); a.col = key.col();
        var question = state.interact(a.id);
        assertEquals("STALE", state.questionHint(a.id, "forged").status());
        state.setConnected(a.id, false);
        assertEquals("UNAVAILABLE", state.questionHint(a.id, question.id()).status());
        state.setConnected(a.id, true);
        a.row--;
        assertEquals("STALE", state.questionHint(a.id, question.id()).status());
        MapObject clue = maze.object(0, TileType.CLUE, 1);
        a.row = clue.row(); a.col = clue.col();
        var clueQuestion = state.interact(a.id);
        assertEquals("QUESTION_HINT", state.questionHint(a.id, clueQuestion.id()).status());
        assertEquals(clueQuestion, state.interact(a.id));
        assertFalse(state.checkpointFor(a.id).submitted());
    }

    @Test public void finalHintsRequireCurrentTokenAndEligibilityAndPreserveProgress() throws Exception {
        GameState state = new GameState();
        Player a = state.addPlayer("A"), b = state.addPlayer("B");
        for (Player player : List.of(a, b)) for (int n = 1; n <= 9; n++) {
            MapObject key = maze.object(player.team, TileType.KEY, n);
            player.row = key.row(); player.col = key.col();
            var q = state.interact(player.id);
            state.answer(player.id, q.id(), KeyProgressTest.solution(q.text()));
        }
        a.row = 6; a.col = 23; b.row = 6; b.col = 24;
        for (Player player : List.of(a, b)) for (int gate = 1; gate <= 3; gate++) {
            KeyProgressTest.openGate(state, maze, player, gate);
        }
        a.row = 6; a.col = 23; b.row = 6; b.col = 24;
        var first = state.interact(a.id).finale();
        for (Player player : List.of(a, b)) {
            var hint = state.questionHint(player.id, first.token());
            assertEquals("QUESTION_HINT", hint.status());
            assertFalse(hint.text().isBlank());
            assertEquals(first, state.finalSnapshot());
        }
        b.row = 9;
        assertEquals("NOT_READY", state.questionHint(a.id, first.token()).status());
        b.row = 6;
        state.answer(a.id, first.token(), FinalPuzzleTest.solution(first.prompt()));
        assertEquals("STALE", state.questionHint(b.id, first.token()).status());
        assertEquals(1, state.finalSnapshot().completed());
        assertEquals("QUESTION_HINT", state.questionHint(b.id, state.finalSnapshot().token()).status());
    }
}
