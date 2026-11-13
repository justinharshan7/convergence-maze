package com.convergence.server;

import com.convergence.game.*;
import com.convergence.net.NetTestClient;
import com.convergence.net.server.NetworkCoordinator;
import org.junit.Test;
import static org.junit.Assert.*;

public class FinalePreviewTest {
    @Test public void freshStateNeedsBothPlayersAndPreparationKeepsFinaleUnanswered() {
        GameState state = new GameState();
        state.addPlayer("A");
        try { state.prepareDevelopmentFinale(); fail("Prepared without partner"); }
        catch (IllegalStateException expected) { }
        state.addPlayer("B");
        assertFalse(state.finalEligible());
        state.prepareDevelopmentFinale();
        assertTrue(state.finalEligible()); assertNull(state.finalSnapshot()); assertFalse(state.isWon());
        for (int route = 0; route < 2; route++) {
            for (int gate = 1; gate <= 3; gate++) {
                assertTrue(state.gateReady(route, gate)); assertTrue(state.gateOpen(route, gate));
                assertTrue(state.checkpointReleased(route, gate));
            }
            assertEquals(3, state.hintsForRoute(route).size());
        }
        var question = state.interact(1);
        assertEquals(0, question.finale().completed());
        state.setConnected(2, false);
        assertEquals("NOT_READY", state.answer(1, question.id(), "anything").status());
        assertEquals(0, state.finalSnapshot().completed());
    }

    @Test public void productionSocketsPreviewOnlyAfterReadyAndFreshRoundRepeatsAtZero() throws Exception {
        GameServer server = new GameServer(0, true,
                new NetworkCoordinator.Options(2, 30, 1000, 100, 0), true);
        server.bind();
        Thread serving = new Thread(() -> {
            try { server.serve(); } catch (java.io.IOException e) { throw new RuntimeException(e); }
        });
        serving.start();
        try (NetTestClient a = new NetTestClient(server.port());
             NetTestClient b = new NetTestClient(server.port())) {
            a.send("JOIN A"); a.until("SESSION "); b.send("JOIN B"); b.until("SESSION ");
            assertFalse(server.getState().finalEligible());
            a.send("READY"); a.expectNone("START", 80);
            b.send("READY"); a.until("START"); b.until("START");
            a.until("VIEW 6 23 "); b.until("VIEW 6 23 ");
            assertTrue(server.getState().finalEligible());
            a.send("INTERACT"); String frame = a.until("FINAL_PUZZLE ");
            assertEquals("0", frame.split(" ")[3]);
            String oldSession = frame.split(" ")[1];
            for (int i = 0; i < 3; i++) {
                String[] fields = frame.split(" ");
                a.send("ANSWER " + fields[1] + ":" + fields[2] + " qqq");
                if (i < 2) {
                    frame = a.until("FINAL_PUZZLE ");
                    assertEquals(Integer.toString(i + 1), frame.split(" ")[3]);
                }
            }
            a.until("FINAL_EXIT "); b.until("FINAL_EXIT ");
            assertTrue(server.getState().elixirComplete()); assertFalse(server.getState().isWon());
            reachExit(a); assertEquals(1,server.getState().finalExitCount());
            reachExit(b);
            a.until("ROUND_END WIN"); b.until("ROUND_END WIN");
            a.send("RETURN_LOBBY"); a.until("LOBBY LOBBY"); b.until("LOBBY LOBBY");
            assertFalse(server.getState().finalEligible()); assertNull(server.getState().finalSnapshot());
            a.send("READY"); b.send("READY"); a.until("START"); b.until("START");
            a.until("VIEW 6 23 "); b.until("VIEW 6 23 ");
            b.send("INTERACT"); frame = b.until("FINAL_PUZZLE ");
            assertEquals("0", frame.split(" ")[3]); assertNotEquals(oldSession, frame.split(" ")[1]);
        } finally { server.stop(); serving.join(2000); }
    }
    private static void reachExit(NetTestClient player) throws Exception {
        for(String direction:new String[]{"LEFT","LEFT","UP","RIGHT","RIGHT"}) {
            player.send("MOVE "+direction); player.until("VIEW ");
        }
    }
}
