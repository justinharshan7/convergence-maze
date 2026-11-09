package com.convergence.net.client;

import com.convergence.net.common.NetConfig;
import com.convergence.net.common.NetMessage;
import com.convergence.net.common.NetProtocol;
import com.convergence.net.common.command.CommandDispatcher;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * OWNER: Rathishan M. (networking).
 * FACADE for the client side of the network layer, and the SUBJECT of the observer pattern.
 * NetworkClient passes every received line to handle(); the matching listeners are told.
 * Sending READY goes through the sender that NetworkClient provides (its send method).
 */
public final class ClientSession {

    // Commands only for the network layer, hidden from the game window.
    // Empty for feature 1: LOBBY and START are passed on too (GameWindow ignores them).
    // Later: PING and SESSION.
    private static final Set<String> NETWORK_ONLY = Set.of();

    private final List<NetEventListener> listeners = new CopyOnWriteArrayList<>();
    private final CommandDispatcher<Void> dispatcher = new CommandDispatcher<>();
    private volatile Consumer<String> sender = line -> { };

    public ClientSession() {
        dispatcher
                .on(NetProtocol.LOBBY, (none, m) -> {
                    int connected = m.argInt(0, 0);
                    int ready = m.argInt(1, 0);
                    int required = m.argInt(2, NetConfig.REQUIRED_PLAYERS);
                    for (NetEventListener l : listeners) l.onLobby(connected, ready, required);
                })
                .on(NetProtocol.START, (none, m) -> {
                    for (NetEventListener l : listeners) l.onStart();
                });
    }

    /** How lines are sent to the server, e.g. networkClient::send. */
    public void setSender(Consumer<String> sender) {
        this.sender = sender == null ? line -> { } : sender;
    }

    public void addListener(NetEventListener listener) {
        if (listener != null) listeners.add(listener);
    }

    public void removeListener(NetEventListener listener) { listeners.remove(listener); }

    /** The player pressed Ready. */
    public void sendReady() { sender.accept(NetProtocol.READY); }

    /**
     * Call for every line received from the server.
     * Returns true if the line was only for the network layer (do NOT pass it to the game UI).
     */
    public boolean handle(String line) {
        NetMessage message = NetMessage.parse(line);
        dispatcher.dispatch(null, message);
        return NETWORK_ONLY.contains(message.command());
    }
}
