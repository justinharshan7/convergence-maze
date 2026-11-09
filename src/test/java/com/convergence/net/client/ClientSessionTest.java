package com.convergence.net.client;

import com.convergence.net.client.ui.NetStatusWindow;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class ClientSessionTest {

    @Test public void tellsListenersAboutLobbyAndStart() {
        ClientSession session = new ClientSession();
        List<String> events = new ArrayList<>();
        session.addListener(new NetEventListener() {
            @Override public void onLobby(int connected, int ready, int required) {
                events.add("lobby " + connected + "/" + ready + "/" + required);
            }
            @Override public void onStart() { events.add("start"); }
        });

        assertFalse(session.handle("LOBBY 2 1 2"));   // still passed on to the game window
        assertFalse(session.handle("START"));
        assertFalse(session.handle("VIEW 1 1 #####"));
        assertEquals(List.of("lobby 2/1/2", "start"), events);
    }

    @Test public void readyIsSentThroughTheSender() {
        ClientSession session = new ClientSession();
        List<String> sent = new ArrayList<>();
        session.sendReady();                          // no sender yet: silently ignored
        session.setSender(sent::add);
        session.sendReady();
        assertEquals(List.of("READY"), sent);
    }

    @Test public void listenersThatOverrideNothingAreFine() {
        ClientSession session = new ClientSession();
        session.addListener(new NetEventListener() { });
        session.handle("LOBBY 1 0 2");
        session.handle("START");
    }

    @Test public void statusTextIsReadable() {
        assertEquals("Lobby: 1/2 connected, 0/2 ready.", NetStatusWindow.describeLobby(1, 0, 2));
    }
}
