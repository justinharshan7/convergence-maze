package com.convergence.game;

import com.convergence.server.QuestionBank;
import com.convergence.net.server.recovery.RecoveryBatch;
import org.junit.Test;
import static org.junit.Assert.*;

public class GateOfferingTest {
    private GameState state() throws Exception {
        QuestionBank bank = new QuestionBank(true); bank.load(); return new GameState(bank);
    }
    private void keys(GameState state, Player p, int gate) {
        Maze maze = Maze.load();
        for (int n = gate * 3 - 2; n <= gate * 3; n++) {
            var key = maze.object(p.team, TileType.KEY, n);
            p.row = key.row(); p.col = key.col();
            var q = state.interact(p.id);
            assertEquals("COLLECTED", state.answer(p.id, q.id(), "qqq").status());
        }
    }
    @Test public void allSixGatesRequireExplicitOfferingAndSurviveRecovery() throws Exception {
        GameState state = state(); Player a = state.addPlayer("A"), b = state.addPlayer("B");
        java.util.Set<String> dialogue = new java.util.HashSet<>();
        for (Player p : new Player[]{a, b}) for (int gate = 1; gate <= 3; gate++) {
            keys(state, p, gate);
            assertTrue(state.gateReady(p.team, gate));
            assertFalse(state.gateOpen(p.team, gate));
            var result = KeyProgressTest.openGate(state, Maze.load(), p, gate);
            dialogue.add(result.text());
            assertEquals("STALE", state.answer(p.id, result.id(), "PLACE_KEYS").status());
            state.setConnected(p.id, false); state.setConnected(p.id, true);
            assertTrue(state.gateOpen(p.team, gate));
            String view = RecoveryBatch.linesFor(state, p.id, 1100).stream()
                    .filter(line -> line.startsWith("VIEW ")).findFirst().orElseThrow();
            assertTrue(view.contains(String.valueOf((char) ('j' + gate - 1))));
        }
        assertEquals(3, dialogue.size());
        assertFalse(state().gateOpen(0, 1));
    }
    @Test public void freshRoundBackendClearsOfferedGateAndItsKeys() throws Exception {
        GameState old = state(); Player p = old.addPlayer("A"); old.addPlayer("B");
        keys(old, p, 1); KeyProgressTest.openGate(old, Maze.load(), p, 1);
        var sessions = new com.convergence.net.server.session.SessionRegistry();
        sessions.register(1, 0, "A").attach(0);
        sessions.register(2, 1, "B").attach(0);
        GameState fresh = com.convergence.net.server.round.FreshRound.rebuild(GameState::new, sessions.all());
        assertFalse(fresh.gateOpen(0, 1)); assertFalse(fresh.gateReady(0, 1));
        assertTrue(old.gateOpen(0, 1));
    }

    @Test public void insufficientKeysDistanceCancellationAndDisconnectCannotOpenGate() throws Exception {
        GameState state = state(); Player p = state.addPlayer("A");
        var gate = Maze.load().object(0, TileType.GATE, 1);
        p.row = gate.row(); p.col = gate.col() - 1;
        var q = state.interact(p.id);
        assertEquals("GATE", q.kind());
        assertEquals("NOT_READY", state.answer(p.id, q.id(), "PLACE_KEYS").status());
        assertEquals("INVALID", state.answer(p.id, q.id(), "qqq").status());
        state.setConnected(p.id, false);
        assertEquals("UNAVAILABLE", state.answer(p.id, q.id(), "PLACE_KEYS").status());
        state.setConnected(p.id, true);
        assertEquals("CANCELLED", state.cancel(p.id, q.id()).status());
        assertEquals("STALE", state.answer(p.id, q.id(), "PLACE_KEYS").status());
        q = state.interact(p.id); p.col -= 1;
        assertEquals("STALE", state.answer(p.id, q.id(), "PLACE_KEYS").status());
        assertFalse(state.gateOpen(0, 1));
    }
}
