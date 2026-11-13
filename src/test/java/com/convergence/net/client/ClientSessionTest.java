package com.convergence.net.client;

import com.convergence.net.client.ui.NetStatusWindow;
import com.convergence.net.common.LobbyState;
import com.convergence.net.common.NetError;
import com.convergence.net.common.RoundOutcome;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ClientSessionTest {

    private static final class Recorder implements NetEventListener {
        final List<String> events = new ArrayList<>();
        @Override public void onConnected(int id, int team) { events.add("connected " + id + " " + team); }
        @Override public void onConnectionError(NetError e) { events.add("error " + e); }
        @Override public void onLobby(LobbyState s) { events.add("lobby " + s.toLine()); }
        @Override public void onRoundStarted() { events.add("started"); }
        @Override public void onPaused(int s) { events.add("paused " + s); }
        @Override public void onRestoreStarted() { events.add("restore-begin"); }
        @Override public void onRestoreFinished() { events.add("restore-end"); }
        @Override public void onResumed() { events.add("resumed"); }
        @Override public void onRoundEnded(RoundOutcome o) { events.add("ended " + o); }
        @Override public void onReturnedToLobby() { events.add("lobby-again"); }
        @Override public void onLatency(long ms) { events.add("ping " + ms); }
    }

    @Test public void turnsServerLinesIntoUiCallbacks() {
        ClientSession session = new ClientSession();
        Recorder r = new Recorder();
        session.addListener(r);
        assertFalse(session.handle("WELCOME 1 0"));
        assertFalse(session.handle("LOBBY LOBBY READY CONNECTED Alice Bob"));
        assertFalse(session.handle("START"));
        assertFalse(session.handle("PAUSE 30"));
        assertFalse(session.handle("RESUME"));
        assertFalse(session.handle("ROUND_END WIN"));
        assertFalse(session.handle("RESTART LOBBY"));
        assertFalse(session.handle("VIEW 1 1 #####"));
        assertEquals(List.of("connected 1 0", "lobby LOBBY LOBBY READY CONNECTED Alice Bob", "started",
                "paused 30", "resumed", "ended WIN", "lobby-again"), r.events);
        assertEquals("Bob", session.lobby().name(1));
    }

    @Test public void networkOnlyLinesAreAnsweredAutomaticallyAndHidden() {
        ClientSession session = new ClientSession();
        Recorder r = new Recorder();
        session.addListener(r);
        List<String> sent = new ArrayList<>();
        session.setSender(sent::add);

        assertNull(session.token());
        assertTrue(session.handle("SESSION abc123"));
        assertEquals("abc123", session.token());
        assertTrue(session.handle("PING 1700000000000 -1"));
        assertTrue(session.handle("PING 1700000003000 18"));
        assertTrue(session.handle("RESTORE_BEGIN"));
        assertTrue(session.handle("RESTORE_END"));
        assertEquals(List.of("PONG 1700000000000", "PONG 1700000003000", "SYNCED"), sent);
        assertEquals(18, session.latencyMillis());
        assertEquals(List.of("ping 18", "restore-begin", "restore-end"), r.events);
    }

    @Test public void fullMarksTheConnectionAsRejected() {
        ClientSession session = new ClientSession();
        Recorder r = new Recorder();
        session.addListener(r);
        assertFalse(session.handle("FULL"));                  // the game window also shows it
        assertTrue(session.rejected());
        assertEquals(List.of("error GAME_FULL"), r.events);
    }

    @Test public void readyAndReturnToLobbyAreSentThroughTheSender() {
        ClientSession session = new ClientSession();
        List<String> sent = new ArrayList<>();
        session.ready();                                      // no sender yet: ignored
        session.setSender(sent::add);
        session.ready();
        session.returnToLobby();
        assertEquals(List.of("READY", "RETURN_LOBBY"), sent);
    }

    @Test public void listenersThatOverrideNothingAreFine() {
        ClientSession session = new ClientSession();
        session.addListener(new NetEventListener() { });
        session.handle("LOBBY LOBBY CONNECTED EMPTY A -");
        session.handle("ROUND_END NOT_AN_OUTCOME");
        session.handle("LOBBY broken");
    }

    @Test public void statusWindowTextAndReadyRule() {
        LobbyState state = LobbyState.parse("LOBBY LOBBY READY CONNECTED Alice_Smith Bob");
        assertEquals("Route A: Alice Smith - READY", NetStatusWindow.describeSeat(state, 0));
        assertEquals("Route B: Bob - CONNECTED", NetStatusWindow.describeSeat(state, 1));
        assertFalse(NetStatusWindow.canPressReady(state, 0));
        assertTrue(NetStatusWindow.canPressReady(state, 1));
        assertFalse(NetStatusWindow.canPressReady(state, -1));
        assertFalse(NetStatusWindow.canPressReady(LobbyState.parse("LOBBY PLAYING CONNECTED CONNECTED A B"), 0));
    }

    @Test public void replayedOutcomeIsDeliveredOnceAndNewRoundsAllowTheSameResult() {
        ClientSession session = new ClientSession();
        Recorder recorder = new Recorder(); session.addListener(recorder);
        session.handle("ROUND_END WIN");
        session.handle("RESTORE_BEGIN"); session.handle("RESTORE_END");
        session.handle("ROUND_END WIN");
        assertEquals(1, recorder.events.stream().filter("ended WIN"::equals).count());
        session.handle("RESTART LOBBY"); session.handle("START");
        session.handle("ROUND_END WIN"); session.handle("ROUND_END WIN");
        assertEquals(2, recorder.events.stream().filter("ended WIN"::equals).count());
    }

    @Test public void missedOutcomeIsDeliveredOnRecoveryBeforeTheEndedLobbyCallback() {
        ClientSession session = new ClientSession();
        Recorder recorder = new Recorder(); session.addListener(recorder);
        session.handle("RESTORE_BEGIN"); session.handle("RESTORE_END");
        session.handle("ROUND_END LOSE");
        session.handle("LOBBY ENDED CONNECTED CONNECTED A B");
        assertEquals(List.of("restore-begin", "restore-end", "ended LOSE",
                "lobby LOBBY ENDED CONNECTED CONNECTED A B"), recorder.events);
    }

}
