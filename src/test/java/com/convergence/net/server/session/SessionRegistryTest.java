package com.convergence.net.server.session;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class SessionRegistryTest {

    @Test public void registersPlayersWithUniqueSecretTokens() {
        SessionRegistry registry = new SessionRegistry();
        PlayerSession a = registry.register(1, 0, "A");
        PlayerSession b = registry.register(2, 1, "B");

        assertTrue(a.token().matches("[0-9a-f]{32}"));
        assertNotEquals(a.token(), b.token());
        assertSame(a, registry.find(1));
        assertSame(b, registry.findByToken(b.token()));
        assertNull(registry.find(3));
        assertNull(registry.findByToken(null));
        assertEquals(2, registry.size());
    }

    @Test public void registeringTheSameIdAgainKeepsTheFirstSession() {
        SessionRegistry registry = new SessionRegistry();
        PlayerSession first = registry.register(1, 0, "A");
        assertSame(first, registry.register(1, 0, "Again"));
        assertEquals(1, registry.size());
    }

    @Test public void countsConnectedAndReadyPlayers() {
        SessionRegistry registry = new SessionRegistry();
        PlayerSession a = registry.register(1, 0, "A");
        PlayerSession b = registry.register(2, 1, "B");
        a.attach(0);
        b.attach(0);
        assertTrue(a.markReady());
        assertEquals(2, registry.connectedCount());
        assertEquals(1, registry.readyCount());
        registry.clearReady();
        assertEquals(0, registry.readyCount());
    }

    @Test public void onlyTheCurrentConnectionCanDetach() {
        PlayerSession s = new SessionRegistry().register(1, 0, "A");
        int first = s.attach(0);
        int second = s.attach(0);                 // a newer connection took over
        assertFalse(s.detach(first));             // the old one closing changes nothing
        assertTrue(s.isConnected());
        assertTrue(s.detach(second));
        assertFalse(s.isConnected());
        assertFalse(s.detach(second));            // a second report is ignored
    }

    @Test public void reattachOnlyWorksWhileDisconnectedAndRunsTheLockedAction() {
        SessionRegistry registry = new SessionRegistry();
        PlayerSession s = registry.register(1, 0, "A");
        assertSame(s, registry.onRoute(0));
        assertNull(registry.onRoute(1));
        int first = s.attach(0);
        int[] ran = {0};
        assertEquals(-1, s.reattach(0, () -> ran[0]++));     // still connected: BUSY
        assertEquals(0, ran[0]);
        assertTrue(s.detach(first, () -> ran[0]++));
        int second = s.reattach(0, () -> ran[0]++);
        assertTrue(second > first);
        assertEquals(2, ran[0]);
        assertTrue(s.isCurrent(second));
        assertFalse(s.isCurrent(first));
        s.recordLatency(42);
        assertEquals(42, s.latencyMillis());
    }

    @Test public void readyNeedsAConnectionAndIsClearedOnDisconnect() {
        PlayerSession s = new SessionRegistry().register(1, 0, "A");
        assertFalse(s.markReady());               // not connected yet
        int generation = s.attach(0);
        assertTrue(s.markReady());
        assertFalse(s.markReady());               // already ready: no change
        s.detach(generation);
        assertFalse(s.isReady());
    }
}
