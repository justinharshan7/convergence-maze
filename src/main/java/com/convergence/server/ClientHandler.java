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
    private volatile PrintWriter out;
    private volatile int playerId = -1;
    private volatile int team = -1;
    private volatile boolean joined;

    public ClientHandler(Socket socket, GameServer server) {
        this.socket = socket;
        this.server = server;
    }

    public int getTeam() { return team; }
    public boolean isJoined() { return joined; }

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

    private void handle(String line) throws IOException {
        if (line.isEmpty()) return;
        String[] parts = line.split(" ", 2);
        String command = parts[0];
        String rest = parts.length > 1 ? parts[1] : "";
        GameState state = server.getState();

        switch (command) {
            case Protocol.JOIN: {
                // A socket may join only once; do not consume another route on repeated JOIN.
                if (playerId > 0) return;
                Player me = state.addPlayer(rest.isEmpty() ? "player" : rest);
                if (me == null) {
                    send(Protocol.FULL);
                    socket.close();
                    return;
                }
                playerId = me.id;
                team = me.team;
                send(Protocol.WELCOME + " " + me.id + " " + me.team);
                send(Protocol.VIEW + " " + me.row + " " + me.col + " " + state.viewFor(me.id));
                send(Protocol.TIME + " " + server.getTimer().getSecondsLeft());
                joined = true;
                server.refreshVisibility();
                server.playerJoined();
                break;
            }
            case Protocol.MOVE: {
                if (!server.getTimer().isFinished() && playerId > 0 && state.move(playerId, rest)) {
                    send(Protocol.INTERACTION + " - CANCELLED Movement cancelled any pending question.");
                    Player p = state.getPlayer(playerId);
                    send(Protocol.VIEW + " " + p.row + " " + p.col + " " + state.viewFor(playerId));
                    if (state.isOnTrap(playerId)) {
                        // Trap: ONLY this player goes back to the choice block, the shared timer loses 1 minute
                        state.sendPlayerBackToChoice(playerId);
                        server.getTimer().subtract(GameConfig.TRAP_TIME_PENALTY_SECONDS);
                        server.sendToTeam(team, Protocol.TRAP + " " + p.id);
                        send(Protocol.VIEW + " " + p.row + " " + p.col + " " + state.viewFor(playerId));
                    }
                    server.refreshVisibility();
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
                if (server.getTimer().isFinished()) return;
                interaction(state.interact(playerId));
                break;
            case Protocol.ANSWER: {
                if (server.getTimer().isFinished()) return;
                String[] answer = rest.split(" ", 2);
                interaction(state.answer(playerId, answer[0], answer.length > 1 ? answer[1] : ""));
                break;
            }
            case Protocol.CANCEL:
                interaction(state.cancel(playerId, rest));
                break;
            default:
                System.out.println("Unknown message: " + line);
        }
    }

    private void interaction(GameState.Interaction result) {
        if (result.status().equals("QUESTION")) {
            send(Protocol.QUESTION + " " + result.id() + " KEY " + result.text());
            return;
        }
        send(Protocol.INTERACTION + " " + result.id() + " " + result.status() + " " + result.text());
        if (result.status().equals("COLLECTED")) {
            server.sendToTeam(result.team(), Protocol.KEY_FOUND + " " + result.team() + " " + result.key());
            if (result.gateOpened()) server.sendToTeam(result.team(), Protocol.GATE_OPEN + " " + result.team() + " 1");
            Player p = server.getState().getPlayer(playerId);
            send(Protocol.VIEW + " " + p.row + " " + p.col + " " + server.getState().viewFor(playerId));
        }
    }

    /** Called after movement to both add visible partners and clear stale centre positions. */
    public synchronized void refreshVisiblePlayers() {
        if (!joined) return;
        java.util.List<GameState.VisiblePlayer> visible = server.getState().visiblePlayersFor(playerId);
        send(Protocol.HIDE_PLAYERS);
        for (GameState.VisiblePlayer other : visible) {
            send(Protocol.POS + " " + other.id() + " " + other.row() + " " + other.col());
        }
    }

    public synchronized void send(String msg) {
        if (out != null) out.println(msg);
    }
}
