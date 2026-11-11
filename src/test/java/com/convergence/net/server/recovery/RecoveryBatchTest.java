package com.convergence.net.server.recovery;

import com.convergence.game.GameState;
import com.convergence.game.MapObject;
import com.convergence.game.Maze;
import com.convergence.game.Player;
import com.convergence.game.TileType;
import com.convergence.net.server.round.FreshRound;
import com.convergence.net.server.session.PlayerSession;
import com.convergence.net.server.session.SessionRegistry;
import com.convergence.server.QuestionBank;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Recovery reads Harshan's real GameState; nothing is copied or reset by the network layer. */
public class RecoveryBatchTest {

    private static GameState newState() {
        QuestionBank bank = new QuestionBank(true);            // dev bank: "qqq" answers a current question
        try {
            bank.load();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return new GameState(bank);
    }

    /** Route A answers its clue 1, so route B receives a retained hint. */
    private static void submitClueOne(GameState state, Player a) {
        MapObject clue = Maze.load().object(a.team, TileType.CLUE, 1);
        a.row = clue.row();
        a.col = clue.col();
        GameState.Interaction question = state.interact(a.id);
        assertEquals("CLUE", question.kind());
        assertEquals("CLUE_SUBMITTED", state.answer(a.id, question.id(), "qqq").status());
    }

    @Test public void restoreContainsOwnStateAndOnlyHintsForThisRoute() {
        GameState state = newState();
        Player a = state.addPlayer("A");
        Player b = state.addPlayer("B");
        submitClueOne(state, a);
        state.step(b.id, "STOP", System.nanoTime());          // B uses free movement

        List<String> forB = RecoveryBatch.linesFor(state, b.id, 1111);
        assertEquals("WELCOME 2 1", forB.get(0));
        assertTrue(forB.get(1).startsWith("VIEW " + b.row + " " + b.col + " "));
        assertTrue(forB.get(2).startsWith("MOTION 2 ") && forB.get(2).endsWith(" SNAP"));
        assertEquals("TIME 1111", forB.get(3));
        assertTrue(forB.get(4).matches("HINT At Choice 1, go [A-Z]+\\."));
        assertFalse("nothing about route A", forB.stream().anyMatch(l -> l.startsWith("MOTION 1 ")
                || l.startsWith("POS ") || l.startsWith("FINAL")));

        List<String> forA = RecoveryBatch.linesFor(state, a.id, 1111);
        assertEquals("WELCOME 1 0", forA.get(0));
        assertFalse("A uses legacy movement: no MOTION", forA.stream().anyMatch(l -> l.startsWith("MOTION")));
        assertFalse("hints for B never go to A", forA.stream().anyMatch(l -> l.startsWith("HINT")));
        assertTrue(RecoveryBatch.linesFor(state, 99, 10).isEmpty());
    }

    @Test public void freshRoundKeepsSeatsButClearsProgress() {
        GameState old = newState();
        Player a = old.addPlayer("A");
        old.addPlayer("B");
        submitClueOne(old, a);
        assertEquals(1, old.hintsForRoute(1).size());

        SessionRegistry sessions = new SessionRegistry();
        sessions.register(1, 0, "A").attach(0);
        PlayerSession b = sessions.register(2, 1, "B");
        b.detach(b.attach(0));                                // B is away

        GameState fresh = FreshRound.rebuild(RecoveryBatchTest::newState, sessions.all());
        assertEquals(0, fresh.getPlayer(1).team);
        assertEquals(1, fresh.getPlayer(2).team);
        assertTrue("progress cleared", fresh.hintsForRoute(1).isEmpty());
        assertNull("finale not open", fresh.finalSnapshot());
        assertNotNull("A present", fresh.step(1, "STOP", System.nanoTime()));
        assertNull("B absent until it reconnects", fresh.step(2, "STOP", System.nanoTime()));
    }

    @Test(expected = IllegalStateException.class)
    public void freshRoundRefusesToChangeSeats() {
        SessionRegistry sessions = new SessionRegistry();
        sessions.register(2, 1, "B").attach(0);               // only player 2: GameState would make it id 1
        FreshRound.rebuild(RecoveryBatchTest::newState, sessions.all());
    }
}
