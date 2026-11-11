package com.convergence.server;

import com.convergence.common.Protocol;
import com.convergence.game.GameState;
import com.convergence.game.FinalPuzzle;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * OWNER: Server part (Member 2 or 3). Accepts clients, one thread per client.
 * Run this first, then run ClientMain twice.
 * TODO (Server part): lobby (wait for 2 ready players, then START), disconnect handling,
 *   and full round restart. GameState and ClientHandler already filter views/positions.
 */
public class GameServer {
    private final int port;
    private final List<ClientHandler> clients = new CopyOnWriteArrayList<>();
    private final GameState state;
    private final boolean devShortcuts;
    private final GameTimer timer = new GameTimer(
            seconds -> broadcast(Protocol.TIME + " " + seconds),
            () -> broadcast(Protocol.LOSE));
    private int publishedFinalProgress = -1;
    private boolean publishedVictory;

    /** Start once both connections have completed JOIN. */
    public void playerJoined() {
        if (clients.stream().filter(ClientHandler::isJoined).count() == 2) timer.start();
    }

    public GameServer() { this(Protocol.PORT); }

    /** Port 0 lets integration tests use a fresh OS-assigned port, leaving development servers alone. */
    public GameServer(int port) { this(port, false); }

    public GameServer(int port, boolean devShortcuts) {
        this.port = port;
        this.devShortcuts = devShortcuts;
        QuestionBank bank = new QuestionBank(devShortcuts);
        try { bank.load(); }
        catch (IOException e) { throw new IllegalStateException("Cannot load questions", e); }
        state = new GameState(bank);
    }

    public static void main(String[] args) throws IOException {
        ServerOptions options = ServerOptions.parse(args);
        new GameServer(options.port(), options.devShortcuts()).start();
    }

    public void start() throws IOException {
        try (ServerSocket server = new ServerSocket(port)) {
            if (devShortcuts) {
                System.out.println("WARNING: TEST MODE --dev-shortcuts enabled. "
                        + "qqq accepts valid current answers. Disable for normal play, "
                        + "the assessed demo and submission.");
            }
            System.out.println("Server listening on port " + server.getLocalPort());
            while (true) {
                Socket socket = server.accept();
                socket.setTcpNoDelay(true);
                ClientHandler handler = new ClientHandler(socket, this);
                clients.add(handler);
                new Thread(handler).start();
            }
        } finally {
            timer.close();
        }
    }

    /** To every player (chat, timer). */
    public void broadcast(String message) {
        for (ClientHandler c : clients) c.send(message);
    }

    // Serialise final frames and discard delayed snapshots that would regress shared progress.

    public void publishFinal(FinalPuzzle.Snapshot snapshot) {
        synchronized (timer) {
            if (timer.isFinished()) return;
            if (snapshot.completed() < publishedFinalProgress || publishedVictory) return;
            publishedFinalProgress = snapshot.completed();
            sendFinal(Protocol.FINAL_PROGRESS + " " + snapshot.sessionId() + " "
                    + snapshot.completed() + " " + snapshot.total());
            if (snapshot.won()) {
                timer.stop();
                publishedVictory = true;
                sendFinal(Protocol.WIN + " " + snapshot.sessionId() + " " + FinalPuzzle.VICTORY_MESSAGE);
            } else {
                sendFinal(Protocol.FINAL_PUZZLE + " " + snapshot.sessionId() + " "
                        + snapshot.questionId() + " " + snapshot.completed() + " " + snapshot.total()
                        + " " + snapshot.letters() + " " + snapshot.prompt());
            }
        }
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

    public GameTimer getTimer() { return timer; }
}
