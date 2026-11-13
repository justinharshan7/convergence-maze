package com.convergence.net.server;

import com.convergence.net.common.LobbyState;
import com.convergence.net.common.NetConfig;
import com.convergence.net.common.NetMessage;
import com.convergence.net.common.NetProtocol;
import com.convergence.net.common.RoundOutcome;
import com.convergence.net.common.command.CommandDispatcher;
import com.convergence.net.common.thread.EventLoop;
import com.convergence.net.server.monitor.HeartbeatMonitor;
import com.convergence.net.server.round.LobbyManager;
import com.convergence.net.server.round.PauseController;
import com.convergence.net.server.round.ReconnectCountdown;
import com.convergence.net.server.round.RoundPhase;
import com.convergence.net.server.session.PlayerSession;
import com.convergence.net.server.session.SessionRegistry;

import java.util.List;

/**
 * OWNER: Rathishan M. (networking).
 * FACADE: the ONE class GameServer and ClientHandler call for lobby, heartbeat, pause,
 * recovery and round lifecycle. Behind it: sessions, lobby rules, the recovery countdown,
 * the heartbeat thread and the event thread.
 *
 * Threads: hook methods are called from client threads (and the timer thread for roundEnded).
 * Every phase change runs on ONE event thread (EventLoop) in arrival order, and that thread holds
 * no lock while it calls GameServerPort, so it cannot deadlock with the timer or GameState.
 */
public final class NetworkCoordinator {

    /** Tunable numbers; tests use short values. */
    public record Options(int requiredPlayers, int reconnectWindowSeconds, long countdownTickMillis,
                          long heartbeatIntervalMillis, long heartbeatTimeoutMillis) {
        public static Options defaults() {
            return new Options(NetConfig.REQUIRED_PLAYERS, NetConfig.RECONNECT_WINDOW_SECONDS, 1000,
                    NetConfig.HEARTBEAT_INTERVAL_MS, NetConfig.HEARTBEAT_TIMEOUT_MS);
        }

        /** Same as these options with another heartbeat timeout (0 = never close connections). */
        public Options withHeartbeatTimeout(long millis) {
            return new Options(requiredPlayers, reconnectWindowSeconds, countdownTickMillis,
                    heartbeatIntervalMillis, millis);
        }
    }

    /** A newly attached connection: its session and connection generation. */
    public record Attachment(PlayerSession session, int generation) { }

    /** Result of RECONNECT &lt;token&gt;: either an attachment or a failure reason. */
    public record ReconnectResult(PlayerSession session, int generation, String failure) {
        public boolean accepted() { return failure == null; }
    }

    private final GameServerPort server;
    private final Options options;
    private final SessionRegistry sessions = new SessionRegistry();
    private final LobbyManager lobby;
    private final PauseController pause;
    private final EventLoop events = new EventLoop("net-events");
    private final CommandDispatcher<PlayerSession> commands = new CommandDispatcher<>();
    private HeartbeatMonitor heartbeat;
    private volatile RoundPhase phase = RoundPhase.LOBBY;   // written only on the event thread
    private volatile RoundOutcome lastOutcome;

    private NetworkCoordinator(GameServerPort server, Options options) {
        if (server == null || options == null) throw new IllegalArgumentException("server and options");
        this.server = server;
        this.options = options;
        this.lobby = new LobbyManager(sessions, options.requiredPlayers());
        this.pause = new PauseController(options.reconnectWindowSeconds(), options.countdownTickMillis());
        commands.on(com.convergence.common.Protocol.SELECT_AVATAR,
                (s, m) -> events.submit(() -> handleAvatar(s, m.arg(0))))
                .on(NetProtocol.READY, (s, m) -> events.submit(() -> handleReady(s)))
                .on(NetProtocol.SYNCED, (s, m) -> events.submit(() -> handleSynced(s)))
                .on(NetProtocol.RETURN_LOBBY, (s, m) -> events.submit(this::handleReturnToLobby))
                .on(NetProtocol.PONG, (s, m) -> {
                    long sent = parseLong(m.arg(0));
                    if (sent > 0) s.recordLatency(System.currentTimeMillis() - sent);
                });
    }

    /** FACTORY METHOD: builds the coordinator and starts its event thread. */
    public static NetworkCoordinator start(GameServerPort server) {
        return start(server, Options.defaults());
    }

    public static NetworkCoordinator start(GameServerPort server, Options options) {
        NetworkCoordinator coordinator = new NetworkCoordinator(server, options);
        coordinator.events.start();
        return coordinator;
    }

    /** Starts the heartbeat thread (GameServer calls this once it accepts connections). */
    public synchronized void startHeartbeat() {
        if (heartbeat != null) return;
        heartbeat = new HeartbeatMonitor(sessions, server,
                options.heartbeatIntervalMillis(), options.heartbeatTimeoutMillis());
        heartbeat.start();
    }

    public synchronized void shutdown() {
        if (heartbeat != null) heartbeat.shutdown();
        pause.cancel();
        events.shutdown();
    }

    // ======================= Hooks for ClientHandler (client threads) =======================

    /** After a successful JOIN. Send SESSION &lt;token&gt; to this player only. */
    public Attachment playerJoined(int playerId, int team, String name) {
        PlayerSession session = sessions.register(playerId, team, name);
        int generation = session.attach(System.currentTimeMillis());
        events.submit(() -> { reserveDistinctAvatars(); broadcastLobby(); publishAvatars(); });
        return new Attachment(session, generation);
    }

    /**
     * RECONNECT &lt;token&gt; on a new socket. Accepted only for a token this server issued whose
     * old connection is already closed; the player is marked present in GameState atomically.
     * After binding the connection, the caller must call playerReconnected().
     */
    public ReconnectResult playerReconnecting(String token) {
        PlayerSession session = sessions.findByToken(token == null ? null : token.strip());
        if (session == null) return new ReconnectResult(null, 0, NetProtocol.REASON_UNKNOWN);
        int generation = session.reattach(System.currentTimeMillis(),
                () -> server.setPresence(session.playerId(), true));
        if (generation < 0) return new ReconnectResult(session, 0, NetProtocol.REASON_BUSY);
        return new ReconnectResult(session, generation, null);
    }

    /** The reconnected connection is bound to its player: send the restore batch. */
    public void playerReconnected(PlayerSession session) {
        events.submit(() -> handleReconnected(session));
    }

    /**
     * Call first for EVERY line a client sends. Returns true when the line was a network-layer
     * command (READY, PONG, SYNCED, RETURN_LOBBY) and is handled here.
     */
    public boolean onLine(int playerId, String line) {
        PlayerSession session = sessions.find(playerId);
        if (session == null) return false;   // not joined: JOIN/RECONNECT go to the normal switch
        session.touch(System.currentTimeMillis());
        return commands.dispatch(session, NetMessage.parse(line));
    }

    /** Call when a connection closes (ClientHandler's finally block), with its generation. */
    public void playerDisconnected(int playerId, int generation) {
        PlayerSession session = sessions.find(playerId);
        if (session == null) return;
        boolean current = session.detach(generation, () -> server.setPresence(playerId, false));
        if (current) events.submit(this::handleDisconnected);
    }

    /** GameServer reports WIN (finale solved) or LOSE (timer at zero). Safe from any thread. */
    public void roundEnded(RoundOutcome outcome) {
        events.submit(() -> {
            if (phase == RoundPhase.PLAYING || phase == RoundPhase.PAUSED) endRound(outcome);
        });
    }

    /** STEP (direction), MOVE, INTERACT, ANSWER and REQUEST_HINT are allowed only when true. */
    public boolean gameplayAllowed() { return phase.allowsGameplay(); }

    public RoundPhase phase() { return phase; }

    public RoundOutcome lastOutcome() { return lastOutcome; }

    public LobbyState lobbyState() { return lobby.state(phase); }

    public List<PlayerSession> sessions() { return sessions.all(); }

    public Options options() { return options; }

    /** For tests: waits until every event submitted so far has been handled. */
    public boolean awaitIdle(long timeoutMillis) throws InterruptedException {
        return events.awaitIdle(timeoutMillis);
    }

    // ======================= Event thread only =======================

    private void handleReady(PlayerSession session) {
        if (!phase.acceptsReady()) return;
        if (!lobby.markReady(session.playerId())) return;      // duplicate or not connected
        broadcastLobby();
        if (!lobby.everyoneReady()) return;
        lobby.resetReadiness();                               // seats show CONNECTED during play
        phase = RoundPhase.PLAYING;                           // before START: first STEP after START is accepted
        server.sendToPlayers(NetProtocol.START);
        server.beginRound();
        broadcastLobby();
    }

    private void handleDisconnected() {
        if (phase == RoundPhase.PLAYING) {
            phase = RoundPhase.PAUSED;
            server.pauseRound();
            server.sendToPlayers(NetMessage.format(NetProtocol.PAUSE, pause.windowSeconds()));
            pause.begin(new ReconnectCountdown.Listener() {
                @Override public void onTick(int secondsLeft) {
                    events.submit(() -> {
                        if (phase == RoundPhase.PAUSED) {
                            server.sendToPlayers(NetMessage.format(NetProtocol.PAUSE, secondsLeft));
                        }
                    });
                }
                @Override public void onExpired() { events.submit(NetworkCoordinator.this::handleExpired); }
            });
        }
        broadcastLobby();
    }

    // Use the same event queue as Ready, avoiding selection/start races.

    private void handleAvatar(PlayerSession session, String value) {
        if (phase != RoundPhase.LOBBY || !session.isConnected() || session.isReady()) {
            server.sendTo(session.playerId(),
                    "INTERACTION - UNAVAILABLE Choose your avatar before pressing Ready.");
            return;
        }
        try {
            int requested = Integer.parseInt(value);
            if (requested < 0 || requested >= com.convergence.common.AvatarChoice.COUNT) {
                throw new IllegalArgumentException("Unknown avatar");
            }
            boolean taken = sessions.all().stream().anyMatch(other ->
                    other.playerId() != session.playerId() && other.avatar() == requested);
            if (taken) {
                // Opt in and send the retained reservation so the lobby can show alternatives.

                session.selectAvatar(session.avatar());
                server.sendTo(session.playerId(), "INTERACTION - AVATAR_TAKEN "
                        + "That avatar is reserved by your partner. Choose another in the lobby.");
                publishAvatars();
                return;
            }
            session.selectAvatar(requested);
        } catch (IllegalArgumentException invalid) {
            server.sendTo(session.playerId(), "INTERACTION - INVALID Choose one of the three avatars.");
            return;
        }
        publishAvatars();
    }

    private void reserveDistinctAvatars() {
        java.util.Set<Integer> used = new java.util.HashSet<>();
        for (PlayerSession player : sessions.all()) {
            if (!used.add(player.avatar())) {
                for (int avatar = 0; avatar < com.convergence.common.AvatarChoice.COUNT; avatar++) {
                    if (used.add(avatar)) { player.reserveAvatar(avatar); break; }
                }
            }
        }
    }

    private void publishAvatars() {
        for (PlayerSession recipient : sessions.all()) sendAvatarSnapshot(recipient);
    }

    private void sendAvatarSnapshot(PlayerSession recipient) {
        if (!recipient.avatarsEnabled() || !recipient.isConnected()) return;
        for (PlayerSession player : sessions.all()) {
            server.sendTo(recipient.playerId(), new com.convergence.common.AvatarChoice(
                    player.playerId(), player.team(), player.avatar()).line());
        }
    }

    private void handleReconnected(PlayerSession session) {
        if (phase == RoundPhase.PAUSED) session.awaitSync();

        // A lobby has no round progress. Replay a reset missed while this player was away.
        // Playing cannot begin again until this connected player presses Ready.

        if (phase == RoundPhase.LOBBY) {
            server.sendTo(session.playerId(), NetMessage.format(NetProtocol.RESTART, RoundPhase.LOBBY));
        }
        sendAvatarSnapshot(session);
        server.restorePlayer(session.playerId());

        // Restore the authoritative result before the menu receives LOBBY ENDED.

        if (phase == RoundPhase.ENDED && lastOutcome != null) {
            server.sendTo(session.playerId(), NetMessage.format(NetProtocol.ROUND_END, lastOutcome));
        }
        broadcastLobby();
    }

    private void handleSynced(PlayerSession session) {
        session.markSynced();
        if (phase != RoundPhase.PAUSED || !lobby.everyoneConnectedAndSynced()) return;
        pause.cancel();
        phase = RoundPhase.PLAYING;
        server.resumeRound();
        server.sendToPlayers(NetProtocol.RESUME);
        broadcastLobby();
    }

    private void handleExpired() {
        if (phase == RoundPhase.PAUSED && !lobby.everyoneConnectedAndSynced()) {
            endRound(RoundOutcome.RECOVERY_FAILED);
        }
    }

    private void endRound(RoundOutcome outcome) {
        pause.cancel();
        lastOutcome = outcome;
        phase = RoundPhase.ENDED;
        server.sendToPlayers(NetMessage.format(NetProtocol.ROUND_END, outcome));
        broadcastLobby();
    }

    private void handleReturnToLobby() {
        if (phase != RoundPhase.ENDED) return;                // only after a round has ended
        server.sendToPlayers(NetMessage.format(NetProtocol.RESTART, RoundPhase.LOBBY));
        server.resetRound();
        lobby.resetReadiness();
        for (PlayerSession session : sessions.all()) session.markSynced();
        phase = RoundPhase.LOBBY;
        lastOutcome = null;
        broadcastLobby();
    }

    private void broadcastLobby() {
        server.sendToPlayers(lobby.state(phase).toLine());
    }

    private static long parseLong(String text) {
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
