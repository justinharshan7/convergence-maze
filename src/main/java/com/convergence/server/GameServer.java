package com.convergence.server;

import com.convergence.common.Protocol;
import com.convergence.game.GameState;
import com.convergence.game.FinalPuzzle;
import com.convergence.net.common.ConnectionException;
import com.convergence.net.common.NetError;
import com.convergence.net.common.RoundOutcome;
import com.convergence.net.server.GameServerPort;
import com.convergence.net.server.NetworkCoordinator;
import com.convergence.net.server.recovery.GameLines;
import com.convergence.net.server.round.ClockControl;
import com.convergence.net.server.round.FreshRound;

import java.io.IOException;
import java.net.BindException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * OWNER: Server part (Rathishan M.). Accepts clients, one thread per client.
 * Run this first, then run the clients. The lobby, heartbeat, pause/recovery and round
 * lifecycle live in com.convergence.net (NetworkCoordinator); this class is its GameServerPort.
 * GameState (Harshan) still owns every gameplay rule and the route-privacy filters.
 */
public class GameServer implements GameServerPort {
    private final int port;
    private final List<ClientHandler> clients = new CopyOnWriteArrayList<>();
    private volatile GameState state;
    private final boolean devShortcuts;
    private final boolean devFinalePreview;
    private final ClockControl clock = new ClockControl(this::newTimer);
    private final NetworkCoordinator net;
    private final Object finalLock = new Object();
    private int publishedFinalProgress = -1;
    private boolean publishedVictory;
    private int publishedExitCount = -1;
    private volatile ServerSocket serverSocket;
    private volatile com.convergence.net.common.LanDiscovery.Responder discovery;

    public GameServer() { this(Protocol.PORT); }

    /** Port 0 lets integration tests use a fresh OS-assigned port, leaving development servers alone. */
    public GameServer(int port) { this(port, false); }

    public GameServer(int port, boolean devShortcuts) {
        this(port, devShortcuts, NetworkCoordinator.Options.defaults());
    }

    public GameServer(int port, boolean devShortcuts, NetworkCoordinator.Options netOptions) {
        this(port, devShortcuts, netOptions, false);
    }

    public GameServer(int port, boolean devShortcuts, NetworkCoordinator.Options netOptions,
                      boolean devFinalePreview) {
        this.devFinalePreview = devFinalePreview;
        this.port = port;
        this.devShortcuts = devShortcuts;
        this.state = new GameState(loadBank(devShortcuts));
        this.net = NetworkCoordinator.start(this, netOptions);
    }

    private static QuestionBank loadBank(boolean devShortcuts) {
        QuestionBank bank = new QuestionBank(devShortcuts);
        try { bank.load(); }
        catch (IOException e) { throw new IllegalStateException("Cannot load questions", e); }
        return bank;
    }

    // A new timer publishes TIME to everyone and reports a timeout to the round lifecycle.

    private GameTimer newTimer() {
        return new GameTimer(
                seconds -> broadcast(Protocol.TIME + " " + seconds),
                () -> {
                    broadcast(Protocol.LOSE);
                    if (net != null) net.roundEnded(RoundOutcome.LOSE);
                });
    }

    public static void main(String[] args) throws IOException {
        ServerOptions options = ServerOptions.parse(args);
        NetworkCoordinator.Options net = NetworkCoordinator.Options.defaults()
                .withHeartbeatTimeout(options.heartbeatTimeoutSeconds() * 1000L);
        new GameServer(options.port(), options.devShortcuts(), net, options.devFinalePreview()).start();
    }

    /** Binds and then serves on this thread (blocks until stop()). */
    public void start() throws IOException {
        bind();
        serve();
    }

    /**
     * Opens the listening socket. A busy port is reported as ConnectionException(PORT_IN_USE),
     * so a Host button can show a clear message before any thread is started.
     */
    public synchronized int bind() throws IOException {
        if (serverSocket != null) return serverSocket.getLocalPort();
        try {
            serverSocket = new ServerSocket(port);
        } catch (BindException e) {
            throw new ConnectionException(NetError.PORT_IN_USE, "port " + port, e);
        }
        if (devFinalePreview) {
            System.out.println("WARNING: TEST MODE --dev-finale-preview enabled. "
                    + "Both Ready players begin at the centre. Disable for normal play and assessment.");
        }
        if (devShortcuts) {
            System.out.println("WARNING: TEST MODE --dev-shortcuts enabled. "
                    + "qqq accepts valid current answers. Disable for normal play, "
                    + "the assessed demo and submission.");
        }
        if (serverSocket.getLocalPort() == Protocol.PORT)
            discovery = com.convergence.net.common.LanDiscovery.startResponder();
        System.out.println("Server listening on port " + serverSocket.getLocalPort());
        return serverSocket.getLocalPort();
    }

    /** Accept loop: one ClientHandler thread per connection. Returns after stop(). */
    public void serve() throws IOException {
        ServerSocket server = serverSocket;
        if (server == null) throw new IllegalStateException("bind() first");
        net.startHeartbeat();
        try {
            while (!server.isClosed()) {
                Socket socket = server.accept();
                socket.setTcpNoDelay(true);
                ClientHandler handler = new ClientHandler(socket, this);
                clients.add(handler);
                new Thread(handler, "client-handler").start();
            }
        } catch (SocketException closed) {
            if (!server.isClosed()) throw closed;   // stop() closes the socket: a normal end
        } finally {
            shutdownServices();
        }
    }

    /** Stops accepting, closes every connection and stops the network threads. */
    public void stop() {
        ServerSocket server = serverSocket;
        try { if (server != null) server.close(); } catch (IOException ignored) { }
        for (ClientHandler client : clients) client.close();
        shutdownServices();
    }

    private void shutdownServices() {
        var responder = discovery;
        discovery = null;
        if (responder != null) responder.close();
        net.shutdown();
        clock.close();
    }

    /** The bound port (useful with port 0), or -1 before bind(). */
    public int port() {
        ServerSocket server = serverSocket;
        return server == null ? -1 : server.getLocalPort();
    }

    /** To every connection (chat, timer). */
    public void broadcast(String message) {
        for (ClientHandler c : clients) c.send(message);
    }

    // Serialise final frames and discard delayed snapshots that would regress shared progress.

    public void publishFinal(FinalPuzzle.Snapshot snapshot) {
        synchronized (finalLock) {
            FinalPuzzle.Snapshot current=state.finalSnapshot();
            if (current==null || !snapshot.sessionId().equals(current.sessionId())
                    || snapshot.completed()>current.completed() || getTimer().isFinished()) return;
            if (snapshot.completed() < publishedFinalProgress || publishedVictory) return;
            publishedFinalProgress = snapshot.completed();
            sendFinal(GameLines.finalProgress(snapshot));
            if (snapshot.won()) {
                clock.stop();
                sendFinal(GameLines.finalExit(state));
                publishedExitCount = state.finalExitCount();
            } else {
                for (ClientHandler client : clients) {
                    if (!client.isJoined()) continue;
                    client.send(GameLines.finalPuzzle(snapshot));
                    client.send(GameLines.hintAvailability(state, client.getPlayerId(), snapshot.token()));
                }
            }
        }
    }

    /** The completed jar arms the seal; only both server positions open the gate once. */
    public void refreshFinalExit() {
        boolean victory=false;
        synchronized(finalLock) {
            if (!state.elixirComplete() || publishedVictory || !net.gameplayAllowed()) return;
            int count=state.finalExitCount();
            if (count!=publishedExitCount) {
                publishedExitCount=count; sendFinal(GameLines.finalExit(state));
            }
            if (state.activateFinalGate()) {
                publishedVictory=true; victory=true; clock.stop();
                sendFinal(GameLines.win(state.finalSnapshot()));
            }
        }
        if(victory) net.roundEnded(RoundOutcome.WIN);
    }

    // Unjoined sockets must not receive shared-session prompts or outcomes.

    private void sendFinal(String message) {
        for (ClientHandler client : clients) {
            if (client.getTeam() >= 0) client.send(message);
        }
    }

    /** Route-only rewards and trap notifications. Centre positions use per-player filtering. */
    public void sendToTeam(int team, String message) {
        for (ClientHandler c : clients) {
            if (c.getTeam() == team) c.send(message);
        }
    }

    public void refreshVisibility() {
        for (ClientHandler client : clients) client.refreshVisiblePlayers();
    }

    public void refreshMotion() {
        for (ClientHandler client : clients) client.refreshVisibleMotion();
    }

    public void refreshCheckpoints() {
        for (ClientHandler client : clients) client.refreshCheckpoint();
    }

    public void remove(ClientHandler c) {
        clients.remove(c);
    }

    public GameState getState() { return state; }

    public GameTimer getTimer() { return clock.current(); }

    public NetworkCoordinator net() { return net; }

    // ======================= GameServerPort (called by NetworkCoordinator) =======================

    private ClientHandler handlerFor(int playerId) {
        for (ClientHandler client : clients) {
            if (client.isJoined() && client.getPlayerId() == playerId) return client;
        }
        return null;
    }

    @Override public void sendToPlayers(String line) {
        for (ClientHandler client : clients) if (client.isJoined()) client.send(line);
    }

    @Override public void sendTo(int playerId, String line) {
        ClientHandler client = handlerFor(playerId);
        if (client != null) client.send(line);
    }

    @Override public void closeConnection(int playerId) {
        ClientHandler client = handlerFor(playerId);
        if (client != null) client.close();
    }

    @Override public void setPresence(int playerId, boolean connected) {
        state.setConnected(playerId, connected);
    }

    @Override public void beginRound() {
        if (devFinalePreview) {
            state.prepareDevelopmentFinale();
            for (ClientHandler client : clients) client.sendFreshRound();
            sendToPlayers(Protocol.INTERACTION
                    + " - DEV_PREVIEW TEST MODE: routes completed; press E on F for the final trial.");
            refreshVisibility();
        }
        clock.start();
    }

    @Override public void pauseRound() { clock.pause(); }

    @Override public void resumeRound() {
        clock.resume();
        if (state.elixirComplete()) { clock.stop(); refreshFinalExit(); }
    }

    @Override public void resetRound() {
        synchronized (finalLock) {
            state = FreshRound.rebuild(() -> new GameState(loadBank(devShortcuts)), net.sessions());
            publishedFinalProgress = -1;
            publishedVictory = false;
            publishedExitCount = -1;
        }
        clock.reset();
        for (ClientHandler client : clients) client.sendFreshRound();
        refreshVisibility();
    }

    @Override public void restorePlayer(int playerId) {
        ClientHandler client = handlerFor(playerId);
        if (client != null) client.sendRestore(clock.secondsLeft());
        refreshVisibility();
    }
}
