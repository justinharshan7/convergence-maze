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
 * Run this first, then run ClientMain 4 times.
 * TODO (Server part): lobby (wait for 4 players, then START), disconnect handling,
 *   restart, send only what each team may see (fog of war).
 */
public class GameServer {
    private final List<ClientHandler> clients = new CopyOnWriteArrayList<>();
    private final GameState state = new GameState();
    private final GameTimer timer = new GameTimer();

    public static void main(String[] args) throws IOException {
        new GameServer().start();
    }

    public void start() throws IOException {
        try (ServerSocket server = new ServerSocket(Protocol.PORT)) {
            System.out.println("Server listening on port " + Protocol.PORT);
            while (true) {
                Socket socket = server.accept();
                ClientHandler handler = new ClientHandler(socket, this);
                clients.add(handler);
                new Thread(handler).start();
            }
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

    public void remove(ClientHandler c) {
        clients.remove(c);
    }

    public GameState getState() { return state; }

    public GameTimer getTimer() { return timer; }
}
