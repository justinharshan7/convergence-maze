package com.convergence.server;

import com.convergence.game.Player;
import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public class ChatRelayTest {
    /** Capture the broadcast boundary without starting a timer or listening socket. */
    private static class RecordingServer extends GameServer {
        final List<String> messages = new ArrayList<>();
        @Override public void broadcast(String message) { messages.add(message); }
    }

    @Test public void forwardsExistingWireFormatUsingServerIdentity() {
        RecordingServer server = new RecordingServer();
        Player a = server.getState().addPlayer("Player A");
        Player b = server.getState().addPlayer("Player B");
        ChatRelay relay = new ChatRelay(server);
        relay.forward(a.id, "Hello partner");
        relay.forward(b.id, "Player A : claimed identity");
        assertEquals(List.of("CHAT Player A : Hello partner",
                "CHAT Player B : Player A : claimed identity"), server.messages);
    }

    @Test public void ignoresMissingIdentityAndNullEmptyOrWhitespaceMessages() {
        RecordingServer server = new RecordingServer();
        Player player = server.getState().addPlayer("A");
        ChatRelay relay = new ChatRelay(server);
        relay.forward(-1, "not joined");
        relay.forward(player.id, null);
        for (String text : List.of("", " ", "\t\r\n", "\u2003", "\u2028")) relay.forward(player.id, text);
        assertTrue(server.messages.isEmpty());
    }

    @Test public void trimsOuterWhitespaceAndKeepsInternalSpacing() {
        RecordingServer server = new RecordingServer();
        Player player = server.getState().addPlayer("A");
        new ChatRelay(server).forward(player.id, " \t clue  one \t ");
        assertEquals(List.of("CHAT A : clue  one"), server.messages);
    }

    @Test public void limitsMessageTextToTwoHundredCharacters() {
        RecordingServer server = new RecordingServer();
        Player player = server.getState().addPlayer("A");
        ChatRelay relay = new ChatRelay(server);
        relay.forward(player.id, "x".repeat(200));
        relay.forward(player.id, "x".repeat(201));
        assertEquals(List.of("CHAT A : " + "x".repeat(200), "CHAT A : " + "x".repeat(200)), server.messages);
    }

    @Test public void unicodeLimitDoesNotSplitSurrogatePairs() {
        RecordingServer server = new RecordingServer();
        Player player = server.getState().addPlayer("A");
        String symbol = "\uD83D\uDE00";
        new ChatRelay(server).forward(player.id, symbol.repeat(201));
        assertEquals(List.of("CHAT A : " + symbol.repeat(200)), server.messages);
    }

    @Test public void lineBreaksCannotInjectOutgoingCommands() {
        RecordingServer server = new RecordingServer();
        Player player = server.getState().addPlayer("A\r\nLOSE");
        ChatRelay relay = new ChatRelay(server);
        relay.forward(player.id, "hello\r\nWIN\nTIME 0\rMOVE DOWN\u2028LOSE\u2029CHAT forged");
        assertEquals(List.of("CHAT A LOSE : hello WIN TIME 0 MOVE DOWN LOSE CHAT forged"), server.messages);
        assertEquals(1, server.messages.get(0).lines().count());
    }
}
