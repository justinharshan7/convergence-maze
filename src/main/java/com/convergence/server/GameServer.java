package com.convergence.server;

import com.convergence.common.Protocol;
import com.convergence.game.GameState;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * OWNER: Server part (Member 2 or 3). Accepts clients, one thread per client.
 * Run this first, then run ClientMain twice.
 * TODO (Server part): lobby (wait for 2 ready players, then START), disconnect handling,
 *   restart, send only what each team may see (fog of war).
 */
public class GameServer {
    private final int port;
    private final List<ClientHandler> clients = new CopyOnWriteArrayList<>();
    private final GameState state = new GameState();
    private final GameTimer timer = new GameTimer(
            seconds -> broadcast(Protocol.TIME + " " + seconds),
            () -> broadcast(Protocol.LOSE));

    /** Start only after both handlers have completed their JOIN responses. */
    public void playerJoined() {
        if (clients.stream().filter(ClientHandler::isJoined).count() == 2) timer.start();
    }

    public GameServer() { this(Protocol.PORT); }

    /** Port 0 lets integration tests use a fresh OS-assigned port, leaving development servers alone. */
    public GameServer(int port) { this.port = port; }

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : Protocol.PORT;
        new GameServer(port).start();
    }

    public void start() throws IOException {
        try (ServerSocket server = new ServerSocket(port)) {
            System.out.println("Server listening on port " + server.getLocalPort());
            while (true) {
                Socket socket = server.accept();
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

    /** Only to the players of one team (positions, traps, hints: the other team must not see them). */
    public void sendToTeam(int team, String message) {
        for (ClientHandler c : clients) {
            if (c.getTeam() == team) c.send(message);
        }
    }

    public void refreshVisibility() {
        for (ClientHandler client : clients) client.refreshVisiblePlayers();
    }

    public void remove(ClientHandler c) {
        clients.remove(c);
    }

    public GameState getState() { return state; }

    public GameTimer getTimer() { return timer; }
}
