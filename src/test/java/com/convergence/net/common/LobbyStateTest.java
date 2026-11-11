package com.convergence.net.common;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class LobbyStateTest {

    @Test public void formatsAndParsesTheSameLine() {
        LobbyState state = new LobbyState("LOBBY", LobbyState.Seat.READY, LobbyState.Seat.CONNECTED,
                "Alice Smith", "Bob");
        assertEquals("LOBBY LOBBY READY CONNECTED Alice_Smith Bob", state.toLine());
        LobbyState read = LobbyState.parse(state.toLine());
        assertEquals(state, read);
        assertEquals(LobbyState.Seat.READY, read.seat(0));
        assertEquals("Bob", read.name(1));
        assertFalse(read.bothReady());
    }

    @Test public void emptySeatsAndMissingNamesUseDash() {
        LobbyState state = new LobbyState("LOBBY", null, null, null, "  ");
        assertEquals("LOBBY LOBBY EMPTY EMPTY - -", state.toLine());
        assertTrue(LobbyState.parse("LOBBY LOBBY READY READY a b").bothReady());
    }

    @Test public void invalidLinesAreRejected() {
        assertNull(LobbyState.parse("START"));
        assertNull(LobbyState.parse("LOBBY 1 0 2"));
        assertNull(LobbyState.parse("LOBBY LOBBY HAPPY EMPTY"));
        assertNull(LobbyState.parse(null));
    }

    @Test public void outcomesParse() {
        assertEquals(RoundOutcome.RECOVERY_FAILED, RoundOutcome.parse("RECOVERY_FAILED"));
        assertNull(RoundOutcome.parse("DRAW"));
    }
}
