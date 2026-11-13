package com.convergence.net.client;

import com.convergence.common.Protocol;
import com.convergence.net.common.LobbyState;
import com.convergence.net.common.NetError;
import com.convergence.net.common.NetMessage;
import com.convergence.net.common.NetProtocol;
import com.convergence.net.common.RoundOutcome;
import com.convergence.net.common.command.CommandDispatcher;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * OWNER: Rathishan M. (networking).
 * Client side of the network layer: FACADE for the UI (ready(), returnToLobby(), listeners)
 * and SUBJECT of the observer pattern. NetworkClient passes every received line to handle().
 *
 * Handled automatically, without any UI: PING -> PONG, SESSION token, RESTORE_END -> SYNCED.
 */
public final class ClientSession {

    // Lines only for the network layer: never passed to the game window.
    private static final Set<String> NETWORK_ONLY = Set.of(
            NetProtocol.PING, NetProtocol.SESSION, NetProtocol.RESTORE_BEGIN,
            NetProtocol.RESTORE_END, NetProtocol.RECONNECT_FAILED);

    private final List<NetEventListener> listeners = new CopyOnWriteArrayList<>();
    private final CommandDispatcher<Void> dispatcher = new CommandDispatcher<>();
    private volatile Consumer<String> sender = line -> { };
    private volatile String token;
    private volatile LobbyState lobby;
    private volatile long latencyMillis = -1;
    private volatile boolean rejected;   // FULL: never try to reconnect
    private RoundOutcome deliveredOutcome;   // listener thread: replay must not restart victory UI

    public ClientSession() {
        dispatcher
                .on(NetProtocol.PING, (none, m) -> {
                    sender.accept(NetMessage.format(NetProtocol.PONG, m.arg(0)));
                    long latency = parseLong(m.arg(1));
                    if (latency >= 0 && latency != latencyMillis) {
                        latencyMillis = latency;
                        listeners.forEach(l -> l.onLatency(latency));
                    }
                })
                .on(NetProtocol.SESSION, (none, m) -> token = m.arg(0))
                .on(Protocol.WELCOME, (none, m) -> {
                    int id = m.argInt(0, -1), team = m.argInt(1, -1);
                    listeners.forEach(l -> l.onConnected(id, team));
                })
                .on(Protocol.FULL, (none, m) -> {
                    rejected = true;
                    listeners.forEach(l -> l.onConnectionError(NetError.GAME_FULL));
                })
                .on(NetProtocol.LOBBY, (none, m) -> {
                    LobbyState state = LobbyState.parse(m.toString());
                    if (state == null) return;
                    lobby = state;
                    listeners.forEach(l -> l.onLobby(state));
                })
                .on(NetProtocol.START, (none, m) -> {
                    deliveredOutcome = null;
                    listeners.forEach(NetEventListener::onRoundStarted);
                })
                .on(NetProtocol.PAUSE, (none, m) -> {
                    int seconds = m.argInt(0, 0);
                    listeners.forEach(l -> l.onPaused(seconds));
                })
                .on(NetProtocol.RESTORE_BEGIN, (none, m) -> listeners.forEach(NetEventListener::onRestoreStarted))
                .on(NetProtocol.RESTORE_END, (none, m) -> {
                    sender.accept(NetProtocol.SYNCED);
                    listeners.forEach(NetEventListener::onRestoreFinished);
                })
                .on(NetProtocol.RESUME, (none, m) -> listeners.forEach(NetEventListener::onResumed))
                .on(NetProtocol.ROUND_END, (none, m) -> {
                    RoundOutcome outcome = RoundOutcome.parse(m.arg(0));
                    if (outcome != null && outcome != deliveredOutcome) {
                        deliveredOutcome = outcome;
                        listeners.forEach(l -> l.onRoundEnded(outcome));
                    }
                })
                .on(NetProtocol.RESTART, (none, m) -> {
                    deliveredOutcome = null;
                    listeners.forEach(NetEventListener::onReturnedToLobby);
                });
    }

    // ======================= For the UI =======================

    public void addListener(NetEventListener listener) {
        if (listener != null) listeners.add(listener);
    }

    public void removeListener(NetEventListener listener) { listeners.remove(listener); }

    /** The player pressed Ready in the lobby. */
    public void ready() { sender.accept(NetProtocol.READY); }

    /** After ROUND_END: go back to the lobby for a fresh round (does not start it). */
    public void returnToLobby() { sender.accept(NetProtocol.RETURN_LOBBY); }

    /** Last lobby status received, or null. */
    public LobbyState lobby() { return lobby; }

    /** Last measured round-trip time in ms, or -1. */
    public long latencyMillis() { return latencyMillis; }

    // ======================= For NetworkClient =======================

    /** How lines are sent to the server (NetworkClient.send). */
    public void setSender(Consumer<String> sender) {
        this.sender = sender == null ? line -> { } : sender;
    }

    /** The reconnection token from SESSION, or null before JOIN succeeded. */
    public String token() { return token; }

    /** True after FULL: this connection must not try to reconnect. */
    public boolean rejected() { return rejected; }

    /**
     * Call for every line received from the server. Returns true if the line was only for the
     * network layer (do NOT pass it to the game window).
     */
    public boolean handle(String line) {
        NetMessage message = NetMessage.parse(line);
        dispatcher.dispatch(null, message);
        return NETWORK_ONLY.contains(message.command());
    }

    /** NetworkClient: a reconnection attempt is starting. */
    public void recovering(int attempt, int secondsLeft) {
        listeners.forEach(l -> l.onRecovering(attempt, secondsLeft));
    }

    /** NetworkClient: the connection was re-established. */
    public void reconnected() { listeners.forEach(NetEventListener::onReconnected); }

    /** NetworkClient: a connection problem for the UI. */
    public void failed(NetError error) { listeners.forEach(l -> l.onConnectionError(error)); }

    private static long parseLong(String text) {
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
