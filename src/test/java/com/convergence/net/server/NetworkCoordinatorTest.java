package com.convergence.net.server;

import com.convergence.net.server.round.RoundPhase;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class NetworkCoordinatorTest {

    private FakeServerPort server;
    private NetworkCoordinator net;

    @Before public void setUp() {
        server = new FakeServerPort();
        net = NetworkCoordinator.start(server, 2);
    }

    @After public void tearDown() { net.shutdown(); }

    private void idle() throws InterruptedException { assertTrue(net.awaitIdle(2000)); }

    @Test public void startsOnlyAfterBothPlayersAreReady() throws Exception {
        net.playerJoined(1, 0, "A");
        idle();
        assertEquals("LOBBY 1 0 2", server.lastBroadcast());
        assertFalse(net.gameplayAllowed());

        assertTrue(net.onLine(1, "READY"));
        idle();
        assertEquals("LOBBY 1 1 2", server.lastBroadcast());
        assertEquals(0, server.roundsBegun);       // only one player: no START yet

        net.playerJoined(2, 1, "B");
        assertTrue(net.onLine(2, "READY"));
        idle();
        assertEquals(List.of("LOBBY 1 0 2", "LOBBY 1 1 2", "LOBBY 2 1 2", "LOBBY 2 2 2", "START"),
                server.broadcasts);
        assertEquals(1, server.roundsBegun);
        assertTrue(net.gameplayAllowed());
        assertEquals(RoundPhase.PLAYING, net.phase());
    }

    @Test public void readyBeforeThePartnerJoinsStillCounts() throws Exception {
        net.playerJoined(1, 0, "A");
        net.onLine(1, "READY");
        net.playerJoined(2, 1, "B");
        idle();
        assertEquals(0, server.roundsBegun);
        net.onLine(2, "READY");
        idle();
        assertEquals(1, server.roundsBegun);
    }

    @Test public void repeatedReadyAndReadyDuringTheRoundChangeNothing() throws Exception {
        net.playerJoined(1, 0, "A");
        net.playerJoined(2, 1, "B");
        net.onLine(1, "READY");
        net.onLine(1, "READY");                    // duplicate: no extra START, no extra LOBBY
        idle();
        int linesBefore = server.broadcasts.size();
        net.onLine(1, "READY");
        idle();
        assertEquals(linesBefore, server.broadcasts.size());

        net.onLine(2, "READY");
        idle();
        net.onLine(1, "READY");                    // already playing
        net.onLine(2, "READY");
        idle();
        assertEquals(1, server.roundsBegun);
        assertEquals("START", server.lastBroadcast());
    }

    @Test public void aPlayerWhoLeavesTheLobbyIsNoLongerReady() throws Exception {
        NetworkCoordinator.Attachment a = net.playerJoined(1, 0, "A");
        net.playerJoined(2, 1, "B");
        net.onLine(1, "READY");
        net.playerDisconnected(1, a.generation());
        net.onLine(2, "READY");
        idle();
        assertEquals("LOBBY 1 1 2", server.lastBroadcast());
        assertEquals(0, server.roundsBegun);
        assertFalse(net.gameplayAllowed());
    }

    @Test public void staleOrUnknownDisconnectsAreIgnored() throws Exception {
        NetworkCoordinator.Attachment a = net.playerJoined(1, 0, "A");
        idle();
        int linesBefore = server.broadcasts.size();
        net.playerDisconnected(1, a.generation() + 5);   // not the current connection
        net.playerDisconnected(42, 1);                   // never joined
        net.playerDisconnected(-1, 0);                   // socket that never sent JOIN
        idle();
        assertEquals(linesBefore, server.broadcasts.size());
    }

    @Test public void gameLinesAndUnjoinedClientsAreLeftToTheNormalHandler() {
        net.playerJoined(1, 0, "A");
        assertFalse(net.onLine(1, "MOVE UP"));
        assertFalse(net.onLine(1, "CHAT hello"));
        assertFalse(net.onLine(-1, "READY"));            // not joined yet
        assertFalse(net.onLine(-1, "JOIN Bob"));
    }
}
