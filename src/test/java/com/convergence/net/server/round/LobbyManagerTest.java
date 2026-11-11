package com.convergence.net.server.round;

import com.convergence.net.server.session.PlayerSession;
import com.convergence.net.server.session.SessionRegistry;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LobbyManagerTest {

    @Test public void everyoneReadyNeedsAllRequiredPlayersConnectedAndReady() {
        SessionRegistry sessions = new SessionRegistry();
        LobbyManager lobby = new LobbyManager(sessions, 2);
        PlayerSession a = sessions.register(1, 0, "A");
        a.attach(0);
        assertTrue(lobby.markReady(1));
        assertFalse(lobby.everyoneReady());       // only one player has joined

        PlayerSession b = sessions.register(2, 1, "B");
        int bConnection = b.attach(0);
        assertFalse(lobby.everyoneReady());       // B has not pressed Ready
        assertTrue(lobby.markReady(2));
        assertTrue(lobby.everyoneReady());

        b.detach(bConnection);
        assertFalse(lobby.everyoneReady());       // B left
    }

    @Test public void unknownOrRepeatedReadyChangesNothing() {
        SessionRegistry sessions = new SessionRegistry();
        LobbyManager lobby = new LobbyManager(sessions, 2);
        sessions.register(1, 0, "A").attach(0);
        assertFalse(lobby.markReady(99));
        assertTrue(lobby.markReady(1));
        assertFalse(lobby.markReady(1));
    }

    @Test public void stateShowsEachRoutesSeat() {
        SessionRegistry sessions = new SessionRegistry();
        LobbyManager lobby = new LobbyManager(sessions, 2);
        assertEquals("LOBBY LOBBY EMPTY EMPTY - -", lobby.state(RoundPhase.LOBBY).toLine());
        sessions.register(1, 0, "Alice").attach(0);
        lobby.markReady(1);
        int b = sessions.register(2, 1, "Bob").attach(0);
        assertEquals("LOBBY LOBBY READY CONNECTED Alice Bob", lobby.state(RoundPhase.LOBBY).toLine());
        sessions.find(2).detach(b);
        assertEquals("LOBBY PAUSED READY AWAY Alice Bob", lobby.state(RoundPhase.PAUSED).toLine());
        lobby.resetReadiness();
        assertEquals("LOBBY LOBBY CONNECTED AWAY Alice Bob", lobby.state(RoundPhase.LOBBY).toLine());
    }

    @Test public void syncedCheckNeedsBothConnectedAndConfirmed() {
        SessionRegistry sessions = new SessionRegistry();
        LobbyManager lobby = new LobbyManager(sessions, 2);
        sessions.register(1, 0, "A").attach(0);
        PlayerSession b = sessions.register(2, 1, "B");
        int g = b.attach(0);
        assertTrue(lobby.everyoneConnectedAndSynced());
        b.detach(g);
        assertFalse(lobby.everyoneConnectedAndSynced());
        b.reattach(0, null);
        b.awaitSync();
        assertFalse(lobby.everyoneConnectedAndSynced());
        b.markSynced();
        assertTrue(lobby.everyoneConnectedAndSynced());
    }

    @Test public void phasesAllowTheRightActions() {
        assertFalse(RoundPhase.LOBBY.allowsGameplay());
        assertTrue(RoundPhase.PLAYING.allowsGameplay());
        assertFalse(RoundPhase.PAUSED.allowsGameplay());
        assertFalse(RoundPhase.ENDED.allowsGameplay());
        assertTrue(RoundPhase.LOBBY.acceptsReady());
        assertFalse(RoundPhase.ENDED.acceptsReady());
        assertFalse(RoundPhase.PAUSED.acceptsReady());
    }

    @Test(expected = IllegalArgumentException.class)
    public void needsAtLeastOnePlayer() {
        new LobbyManager(new SessionRegistry(), 0);
    }
}
