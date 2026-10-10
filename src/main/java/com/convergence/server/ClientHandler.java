package com.convergence.server;

import com.convergence.common.GameConfig;
import com.convergence.common.Protocol;
import com.convergence.game.GameState;
import com.convergence.game.Player;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

/**
 * OWNER: Server part (Member 2 or 3). Reads messages from ONE client (one thread each).
 * TODO (Server part): INTERACT and ANSWER (call into Member 1's GameState), disconnect cleanup.
 */
public class ClientHandler implements Runnable {
    private final Socket socket;
    private final GameServer server;
    private PrintWriter out;
    private int playerId = -1;
    private volatile int team = -1;

    public ClientHandler(Socket socket, GameServer server) {
        this.socket = socket;
        this.server = server;
    }

    public int getTeam() { return team; }

    @Override
    public void run() {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()))) {
            out = new PrintWriter(socket.getOutputStream(), true);
            String line;
            while ((line = in.readLine()) != null) {
                handle(line.trim());
            }
        } catch (IOException e) {
            System.out.println("Client disconnected");
        } finally {
            server.remove(this);
        }
    }

    private void handle(String line) {
        if (line.isEmpty()) return;
        String[] parts = line.split(" ", 2);
        String command = parts[0];
        String rest = parts.length > 1 ? parts[1] : "";
        GameState state = server.getState();

        switch (command) {
            case Protocol.JOIN: {
                if (state.isFull()) {
                    send(Protocol.FULL);
                    return;
                }
                Player me = state.addPlayer(rest.isEmpty() ? "player" : rest);
                playerId = me.id;
                team = me.team;
                send(Protocol.WELCOME + " " + me.id + " " + me.team);
                send(Protocol.VIEW + " " + me.row + " " + me.col + " " + state.viewFor(me.id));
                send(Protocol.TIME + " " + server.getTimer().getSecondsLeft());
                for (Player mate : state.teammates(me.id)) {
                    send(Protocol.POS + " " + mate.id + " " + mate.row + " " + mate.col);
                }
                server.sendToTeam(team, Protocol.POS + " " + me.id + " " + me.row + " " + me.col);
                break;
            }
            case Protocol.MOVE: {
                if (playerId > 0 && state.move(playerId, rest)) {
                    Player p = state.getPlayer(playerId);
                    send(Protocol.VIEW + " " + p.row + " " + p.col + " " + state.viewFor(playerId));
                    server.sendToTeam(team, Protocol.POS + " " + p.id + " " + p.row + " " + p.col);
                    if (state.isOnTrap(playerId)) {
                        // Trap: ONLY this player goes back to the choice block, the shared timer loses 1 minute
                        state.sendPlayerBackToChoice(playerId);
                        server.getTimer().subtract(GameConfig.TRAP_TIME_PENALTY_SECONDS);
                        server.broadcast(Protocol.TIME + " " + server.getTimer().getSecondsLeft());
                        server.sendToTeam(team, Protocol.TRAP + " " + p.id);
                        send(Protocol.VIEW + " " + p.row + " " + p.col + " " + state.viewFor(playerId));
                        server.sendToTeam(team, Protocol.POS + " " + p.id + " " + p.row + " " + p.col);
                    }
                }
                break;
            }
            case Protocol.CHAT: {
                Player p = state.getPlayer(playerId);
                if (p != null && !rest.isEmpty()) {
                    server.broadcast(Protocol.CHAT + " " + p.name + " : " + rest);
                    // TODO (Features part): ChatRelay
                }
                break;
            }
            case Protocol.INTERACT:
                // TODO: key interaction (Member 1 logic, Server part wiring)
                break;
            case Protocol.ANSWER:
                // TODO: check the answer (key or clue). Key: wrong = try again, correct = KEY_FOUND.
                //   Clue (ONE answer, asked once): correct = right path HINT, wrong = wrong path HINT
                //   (to both players of the other team).
                break;
            default:
                System.out.println("Unknown message: " + line);
        }
    }

    public void send(String msg) {
        if (out != null) out.println(msg);
    }
}
