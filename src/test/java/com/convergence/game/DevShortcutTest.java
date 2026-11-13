package com.convergence.game;

import com.convergence.server.QuestionBank;
import org.junit.Test;
import java.util.List;
import java.util.concurrent.*;
import static org.junit.Assert.*;

public class DevShortcutTest {
    private final Maze maze = Maze.load();

    private QuestionBank bank(boolean enabled) throws Exception {
        QuestionBank bank = new QuestionBank(enabled);
        bank.load();
        return bank;
    }

    private GameState.Interaction open(GameState state, Player player, char type, int number) {
        MapObject object = maze.object(player.team, type, number);
        player.row = object.row(); player.col = object.col();
        return state.interact(player.id);
    }

    @Test public void explicitModeAcceptsOnlyExactTrimmedLowercaseShortcut() throws Exception {
        QuestionBank normal = new QuestionBank(), dev = bank(true);
        var question = new QuestionBank.Question("Example", "answer");
        assertFalse(normal.check(question, "qqq"));
        assertTrue(dev.check(question, " qqq "));
        for (String text : List.of("QQQ", "qqqq", "qqq answer", "")) {
            assertFalse(dev.check(question, text));
        }
        assertTrue(normal.check(question, " ANSWER "));
        assertTrue(dev.check(question, " ANSWER "));
    }

    @Test public void normalStateKeepsKeyRetryAndWrongClueDirection() throws Exception {
        GameState state = new GameState(bank(false));
        Player a = state.addPlayer("A"); state.addPlayer("B");
        var key = open(state, a, TileType.KEY, 1);
        assertEquals("RETRY", state.answer(a.id, key.id(), "qqq").status());
        var clue = open(state, a, TileType.CLUE, 1);
        var answer = state.answer(a.id, clue.id(), "qqq");
        assertEquals("CLUE_SUBMITTED", answer.status());
        assertEquals(Clue.directionFor(1, 1, false), answer.hint().direction());
    }

    @Test public void shortcutPreservesOwnershipPositionPresenceAndExactlyOnceRewards()
            throws Exception {
        GameState state = new GameState(bank(true));
        Player a = state.addPlayer("A"), b = state.addPlayer("B");
        for (Player me : List.of(a, b)) {
            Player other = me == a ? b : a;
            var key = open(state, me, TileType.KEY, 1);
            assertEquals("STALE", state.answer(other.id, key.id(), "qqq").status());
            assertEquals("STALE", state.answer(me.id, "forged", "qqq").status());
            me.col++;
            assertEquals("STALE", state.answer(me.id, key.id(), "qqq").status());
            key = open(state, me, TileType.KEY, 1);
            state.cancel(me.id, key.id());
            assertEquals("STALE", state.answer(me.id, key.id(), "qqq").status());
            key = state.interact(me.id);
            state.setConnected(me.id, false);
            assertEquals("UNAVAILABLE", state.answer(me.id, key.id(), "qqq").status());
            state.setConnected(me.id, true);
            assertEquals("COLLECTED", state.answer(me.id, key.id(), " qqq ").status());
            assertEquals("STALE", state.answer(me.id, key.id(), "qqq").status());
            var clue = open(state, me, TileType.CLUE, 1);
            assertEquals("STALE", state.answer(other.id, clue.id(), "qqq").status());
            assertEquals("STALE", state.answer(me.id, "forged", "qqq").status());
            me.col++;
            assertEquals("STALE", state.answer(me.id, clue.id(), "qqq").status());
            clue = open(state, me, TileType.CLUE, 1);
            state.cancel(me.id, clue.id());
            assertEquals("STALE", state.answer(me.id, clue.id(), "qqq").status());
            assertFalse(state.checkpointFor(me.id).submitted());
            clue = state.interact(me.id);
            state.setConnected(other.id, false);
            assertEquals("UNAVAILABLE", state.answer(me.id, clue.id(), "qqq").status());
            state.setConnected(other.id, true);
            var accepted = state.answer(me.id, clue.id(), "qqq");
            assertEquals("CLUE_SUBMITTED", accepted.status());
            assertEquals(Clue.directionFor(other.team, 1, true), accepted.hint().direction());
            assertEquals("STALE", state.answer(me.id, clue.id(), "qqq").status());
            assertFalse(state.checkpointReleased(me.team, 2));
        }
        assertTrue(state.checkpointReleased(0, 1));
        assertTrue(state.checkpointReleased(1, 1));
    }

    @Test public void shortcutCannotBypassFinalEligibilityOrRacePastCurrentQuestion()
            throws Exception {
        GameState state = new GameState(bank(true));
        Player a = state.addPlayer("A"), b = state.addPlayer("B");
        a.row = 6; a.col = 23; b.row = 6; b.col = 24;
        assertEquals("NOT_READY", state.interact(a.id).status());
        assertEquals("STALE", state.answer(a.id, "fake:q1", "qqq").status());
        for (Player player : List.of(a, b)) for (int key = 1; key <= 9; key++) {
            var q = open(state, player, TileType.KEY, key);
            assertEquals("COLLECTED", state.answer(player.id, q.id(), "qqq").status());
        }
        a.row = 6; a.col = 23; b.row = 6; b.col = 24;
        for (Player player : List.of(a, b)) for (int gate = 1; gate <= 3; gate++) {
            KeyProgressTest.openGate(state, Maze.load(), player, gate);
        }
        a.row = 6; a.col = 23; b.row = 6; b.col = 24;
        var first = state.interact(a.id).finale();
        state.setConnected(b.id, false);
        assertEquals("NOT_READY", state.answer(a.id, first.token(), "qqq").status());
        state.setConnected(b.id, true);
        b.row = 9;
        assertEquals("NOT_READY", state.answer(a.id, first.token(), "qqq").status());
        b.row = 6;
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            for (int progress = 0; progress < 3; progress++) {
                var q = state.finalSnapshot();
                assertEquals(progress, q.completed());
                assertEquals("STALE", state.answer(a.id, q.sessionId() + ":q999", "qqq").status());
                CountDownLatch start = new CountDownLatch(1);
                Future<GameState.Interaction> one = pool.submit(() -> {
                    start.await(); return state.answer(a.id, q.token(), "qqq");
                });
                Future<GameState.Interaction> two = pool.submit(() -> {
                    start.await(); return state.answer(b.id, q.token(), "qqq");
                });
                start.countDown();
                int advanced = (one.get(5, TimeUnit.SECONDS).finale() != null ? 1 : 0)
                        + (two.get(5, TimeUnit.SECONDS).finale() != null ? 1 : 0);
                assertEquals(1, advanced);
                assertEquals(progress + 1, state.finalSnapshot().completed());
            }
        } finally { pool.shutdownNow(); }
        assertTrue(state.elixirComplete()); assertFalse(state.isWon());
        a.row=5; a.col=23; b.row=5; b.col=23;
        assertTrue(state.activateFinalGate()); assertTrue(state.isWon());
        assertEquals("FINISHED", state.answer(a.id, first.token(), "qqq").status());
    }
}
