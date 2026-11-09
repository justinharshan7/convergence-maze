package com.convergence.net.server;

import com.convergence.net.common.NetConfig;
import com.convergence.net.common.NetMessage;
import com.convergence.net.common.NetProtocol;
import com.convergence.net.common.command.CommandDispatcher;
import com.convergence.net.common.thread.EventLoop;
import com.convergence.net.server.round.LobbyManager;
import com.convergence.net.server.round.RoundPhase;
import com.convergence.net.server.session.PlayerSession;
import com.convergence.net.server.session.SessionRegistry;

/**
 * OWNER: Rathishan M. (networking).
 * FACADE: the ONE class the existing GameServer / ClientHandler talk to, so the hook code
 * there stays a few lines. Behind it are the sessions, the lobby rules and the event thread.
 *
 * Feature 1, Lobby + Ready: players join, press READY, and when everyone is ready the
 * server sends START and starts the timer. Until then gameplay is blocked.
 *
 * Threads: hook methods are called from client threads. Every change of lobby or round
 * state runs on ONE event thread (EventLoop), in the order it arrived.
 */
public final class NetworkCoordinator {

    /** What a newly attached connection gets back: its session and connection generation. */
    public record Attachment(PlayerSession session, int generation) { }

    private final GameServerPort server;
    private final SessionRegistry sessions = new SessionRegistry();
    private final LobbyManager lobby;
    private final EventLoop events = new EventLoop("net-events");
    private final CommandDispatcher<PlayerSession> commands = new CommandDispatcher<>();
    private volatile RoundPhase phase = RoundPhase.LOBBY;   // written only by the event thread

    private NetworkCoordinator(GameServerPort server, int requiredPlayers) {
        if (server == null) throw new IllegalArgumentException("server");
        this.server = server;
        this.lobby = new LobbyManager(sessions, requiredPlayers);
        commands.on(NetProtocol.READY, (session, message) -> events.submit(() -> handleReady(session)));
    }

    /** FACTORY METHOD: builds the coordinator and starts its event thread. */
    public static NetworkCoordinator start(GameServerPort server) {
        return start(server, NetConfig.REQUIRED_PLAYERS);
    }

    public static NetworkCoordinator start(GameServerPort server, int requiredPlayers) {
        NetworkCoordinator coordinator = new NetworkCoordinator(server, requiredPlayers);
        coordinator.events.start();
        return coordinator;
    }

    public void shutdown() { events.shutdown(); }

    // ======================= Hooks for ClientHandler (client threads) =======================

    /** Call after a successful JOIN. Keep the returned generation for playerDisconnected(). */
    public Attachment playerJoined(int playerId, int team, String name) {
        PlayerSession session = sessions.register(playerId, team, name);
        int generation = session.attach(System.currentTimeMillis());
        events.submit(this::broadcastLobby);
        return new Attachment(session, generation);
    }

    /**
     * Call first for EVERY line a client sends. Returns true when the line was a network-layer
     * command (such as READY) and is handled here; false means: continue the normal switch.
     */
    public boolean onLine(int playerId, String line) {
        PlayerSession session = sessions.find(playerId);
        if (session == null) return false;   // not joined yet: JOIN goes to the normal switch
        session.touch(System.currentTimeMillis());
        return commands.dispatch(session, NetMessage.parse(line));
    }

    /** Call when this connection closes (from ClientHandler's finally block). */
    public void playerDisconnected(int playerId, int generation) {
        PlayerSession session = sessions.find(playerId);
        if (session == null || !session.detach(generation)) return;   // unknown or an old connection
        events.submit(() -> {
            if (phase.acceptsReady()) broadcastLobby();
            // While PLAYING: feature 3 (pause + wait for reconnect) is added here.
        });
    }

    /** MOVE, INTERACT and ANSWER are allowed only while this returns true. */
    public boolean gameplayAllowed() { return phase.allowsGameplay(); }

    public RoundPhase phase() { return phase; }

    /** For tests: waits until every event so far has been handled. */
    public boolean awaitIdle(long timeoutMillis) throws InterruptedException {
        return events.awaitIdle(timeoutMillis);
    }

    // ======================= Event thread only =======================

    private void handleReady(PlayerSession session) {
        if (!phase.acceptsReady()) return;                      // READY during a round: ignore
        if (!lobby.markReady(session.playerId())) return;       // duplicate READY: nothing changed
        broadcastLobby();
        if (lobby.everyoneReady()) startRound();
    }

    private void startRound() {
        lobby.resetReadiness();
        phase = RoundPhase.PLAYING;   // before START, so the first MOVE after START is accepted
        server.broadcast(NetProtocol.START);
        server.beginRound();
    }

    private void broadcastLobby() {
        server.broadcast(lobby.statusLine());
    }
}
