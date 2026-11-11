package com.convergence.net.server;

import com.convergence.net.common.RoundOutcome;
import com.convergence.net.server.round.RoundPhase;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** The round state machine, with a fake game server (no sockets). */
public class NetworkCoordinatorTest {

    private FakeServerPort server;
    private NetworkCoordinator net;

    @Before public void setUp() {
        // 2 players, 3-second recovery window with 50 ms ticks, heartbeat not started.
        server = new FakeServerPort();
        net = NetworkCoordinator.start(server, new NetworkCoordinator.Options(2, 3, 50, 1000, 0));
    }

    @After public void tearDown() { net.shutdown(); }

    private void idle() throws InterruptedException { assertTrue(net.awaitIdle(2000)); }

    private NetworkCoordinator.Attachment[] startedRound() throws Exception {
        NetworkCoordinator.Attachment a = net.playerJoined(1, 0, "A");
        NetworkCoordinator.Attachment b = net.playerJoined(2, 1, "B");
        net.onLine(1, "READY");
        net.onLine(2, "READY");
        idle();
        assertEquals(RoundPhase.PLAYING, net.phase());
        return new NetworkCoordinator.Attachment[]{a, b};
    }

    @Test public void startsOnlyWhenBothRoutesAreConnectedAndReady() throws Exception {
        net.playerJoined(1, 0, "Alice");
        idle();
        assertEquals("LOBBY LOBBY CONNECTED EMPTY Alice -", server.last());
        assertTrue(net.onLine(1, "READY"));
        idle();
        assertEquals("LOBBY LOBBY READY EMPTY Alice -", server.last());
        assertFalse(server.calls.contains("begin"));

        net.playerJoined(2, 1, "Bob");
        net.onLine(2, "READY");
        idle();
        assertEquals(List.of("LOBBY LOBBY CONNECTED EMPTY Alice -", "LOBBY LOBBY READY EMPTY Alice -",
                "LOBBY LOBBY READY CONNECTED Alice Bob", "LOBBY LOBBY READY READY Alice Bob",
                "START", "LOBBY PLAYING CONNECTED CONNECTED Alice Bob"), server.toPlayers);
        assertEquals(List.of("begin"), server.calls);
        assertTrue(net.gameplayAllowed());
    }

    @Test public void readyIsIgnoredOutsideTheLobbyAndDuplicatesChangeNothing() throws Exception {
        net.playerJoined(1, 0, "A");
        net.playerJoined(2, 1, "B");
        net.onLine(1, "READY");
        net.onLine(1, "READY");
        idle();
        int lines = server.toPlayers.size();
        net.onLine(1, "READY");
        idle();
        assertEquals(lines, server.toPlayers.size());
        net.onLine(2, "READY");
        idle();
        net.onLine(1, "READY");
        net.onLine(2, "READY");
        idle();
        assertEquals(1, server.count("START"));
    }

    @Test public void dropPausesAndResumeWaitsForReconnectAndSynced() throws Exception {
        NetworkCoordinator.Attachment[] seats = startedRound();
        net.playerDisconnected(1, seats[0].generation());
        idle();
        assertEquals(RoundPhase.PAUSED, net.phase());
        assertFalse(net.gameplayAllowed());
        assertTrue(server.calls.contains("presence 1 false"));
        assertTrue(server.calls.contains("pause"));
        assertTrue(server.toPlayers.contains("PAUSE 3"));
        assertEquals("LOBBY PAUSED AWAY CONNECTED A B", server.last());

        NetworkCoordinator.ReconnectResult back = net.playerReconnecting(seats[0].session().token());
        assertTrue(back.accepted());
        assertTrue(server.calls.contains("presence 1 true"));
        net.playerReconnected(back.session());
        idle();
        assertTrue(server.calls.contains("restore 1"));
        assertEquals("still paused until SYNCED", RoundPhase.PAUSED, net.phase());

        net.onLine(1, "SYNCED");
        idle();
        assertEquals(RoundPhase.PLAYING, net.phase());
        assertTrue(server.calls.contains("resume"));
        assertTrue(server.toPlayers.contains("RESUME"));
        assertFalse("countdown was cancelled", server.toPlayers.contains("ROUND_END RECOVERY_FAILED"));
    }

    @Test public void tokensMustBeKnownAndTheOldConnectionClosed() throws Exception {
        NetworkCoordinator.Attachment[] seats = startedRound();
        assertEquals("UNKNOWN", net.playerReconnecting("not-a-token").failure());
        assertEquals("UNKNOWN", net.playerReconnecting(null).failure());
        assertEquals("BUSY", net.playerReconnecting(seats[1].session().token()).failure());
        // A report from an old connection (wrong generation) is ignored.
        net.playerDisconnected(2, seats[1].generation() + 7);
        idle();
        assertEquals(RoundPhase.PLAYING, net.phase());
    }

    @Test public void expiredRecoveryEndsTheRoundAndNeverRestartsByItself() throws Exception {
        NetworkCoordinator.Attachment[] seats = startedRound();
        net.playerDisconnected(2, seats[1].generation());
        Thread.sleep(400);                                    // 3 ticks of 50 ms
        idle();
        assertEquals(RoundPhase.ENDED, net.phase());
        assertEquals(RoundOutcome.RECOVERY_FAILED, net.lastOutcome());
        assertTrue(server.toPlayers.contains("ROUND_END RECOVERY_FAILED"));
        assertTrue(server.toPlayers.contains("PAUSE 2"));
        assertTrue(server.toPlayers.contains("PAUSE 1"));
        assertFalse(server.calls.contains("reset"));
        net.onLine(1, "READY");                               // Ready does nothing in ENDED
        idle();
        assertEquals(RoundPhase.ENDED, net.phase());
    }

    @Test public void winOrLoseEndTheRoundAndReturnToLobbyResetsAndNeedsNewReady() throws Exception {
        startedRound();
        net.onLine(1, "RETURN_LOBBY");                        // not allowed while playing
        idle();
        assertFalse(server.calls.contains("reset"));

        net.roundEnded(RoundOutcome.LOSE);
        idle();
        assertEquals(RoundPhase.ENDED, net.phase());
        assertTrue(server.toPlayers.contains("ROUND_END LOSE"));
        net.roundEnded(RoundOutcome.WIN);                      // a second ending is ignored
        idle();
        assertEquals(1, server.toPlayers.stream().filter(l -> l.startsWith("ROUND_END")).count());

        net.onLine(2, "RETURN_LOBBY");
        idle();
        assertEquals(RoundPhase.LOBBY, net.phase());
        assertTrue(server.calls.contains("reset"));
        int restart = server.toPlayers.indexOf("RESTART LOBBY");
        assertTrue("RESTART is sent before the fresh state", restart >= 0);
        assertEquals("LOBBY LOBBY CONNECTED CONNECTED A B", server.last());
        assertEquals(1, server.calls.stream().filter("begin"::equals).count());

        net.onLine(1, "READY");
        net.onLine(2, "READY");
        idle();
        assertEquals(2, server.calls.stream().filter("begin"::equals).count());
    }

    @Test public void pongRecordsLatencyAndGameLinesAreLeftToTheNormalHandler() throws Exception {
        net.playerJoined(1, 0, "A");
        assertTrue(net.onLine(1, "PONG " + (System.currentTimeMillis() - 25)));
        assertTrue(net.sessions().get(0).latencyMillis() >= 25);
        assertFalse(net.onLine(1, "STEP DOWN"));
        assertFalse(net.onLine(1, "CHAT hello"));
        assertFalse(net.onLine(-1, "READY"));                 // not joined yet
        assertFalse(net.onLine(-1, "RECONNECT abc"));
    }
}
