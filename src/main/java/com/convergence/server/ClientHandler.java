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
 * Routes key interactions and answers through GameState.
 * TODO (Server part): disconnect recovery and round-lifecycle integration.
 */
public class ClientHandler implements Runnable {
    private final Socket socket;
    private final GameServer server;
    private final ChatRelay chatRelay;
    private volatile PrintWriter out;
    private volatile int playerId = -1;
    private volatile int team = -1;
    private volatile boolean joined;
    private String lastBlockedNotice;
    private GameState.Checkpoint lastCheckpoint = new GameState.Checkpoint(0, false, false, true);

    public ClientHandler(Socket socket, GameServer server) {
        this.socket = socket;
        this.server = server;
        this.chatRelay = new ChatRelay(server);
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
            server.getState().setConnected(playerId, false);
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
                refreshCheckpoint();
                server.playerJoined();
                break;
            }
            case Protocol.STEP:
                handleStep(rest);
                break;
            case Protocol.MOVE: {
                if (state.usesFreeMovement(playerId)) return;
                boolean moved = !server.getTimer().isFinished() && playerId > 0
                        && state.move(playerId, rest);
                if (moved) {
                    lastBlockedNotice = null;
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
                if (!moved) notifyBlockedCheckpoint(rest);
                refreshCheckpoint();
                break;
            }
            case Protocol.CHAT: {
                chatRelay.forward(playerId, rest);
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
            case Protocol.REQUEST_HINT:
                if (server.getTimer().isFinished()) return;
                interaction(state.questionHint(playerId, rest));
                break;
            case Protocol.CANCEL:
                interaction(state.cancel(playerId, rest));
                break;
            default:
                System.out.println("Unknown message: " + line);
        }
    }

    private void handleStep(String direction) {
        if (server.getTimer().isFinished()) return;
        GameState state = server.getState();
        GameState.Step step = state.step(playerId, direction, System.nanoTime());
        if (step == null) return;
        if (!step.moved()) {
            if (!direction.equals("STOP")) notifyBlockedCheckpoint(direction);
            sendMotion(playerId, step.snapped() ? "SNAP" : "HOLD");
            return;
        }
        lastBlockedNotice = null;
        if (step.tileChanged()) {
            send(Protocol.INTERACTION + " - CANCELLED Movement cancelled any pending question.");
            sendView();
        }
        if (step.trap()) {
            state.sendPlayerBackToChoice(playerId);
            server.getTimer().subtract(GameConfig.TRAP_TIME_PENALTY_SECONDS);
            server.sendToTeam(team, Protocol.TRAP + " " + playerId);
            sendView();
        }
        sendMotion(playerId, step.trap() || step.snapped() ? "SNAP" : "STEP");
        if (step.tileChanged()) server.refreshVisibility();
        else server.refreshMotion();
        refreshCheckpoint();
    }

    private void sendView() {
        GameState.Motion motion = server.getState().motionFor(playerId);
        send(Protocol.VIEW + " " + motion.row() + " " + motion.col() + " "
                + server.getState().viewFor(playerId));
    }

    private void sendMotion(int id, String cause) {
        GameState.Motion motion = server.getState().motionFor(id);
        sendMotion(motion, cause);
    }

    private void sendMotion(GameState.Motion motion, String cause) {
        if (motion == null || !server.getState().usesFreeMovement(motion.id())) return;
        send(Protocol.MOTION + " " + motion.id() + " " + motion.row() + " " + motion.col() + " "
                + motion.offsetX() + " " + motion.offsetY() + " " + motion.facing()
                + " " + motion.version() + " " + cause);
    }

    // Fractional partner positions obey the same centre-only filter as POS.

    public void refreshVisibleMotion() {
        if (!joined) return;
        for (var motion : server.getState().visibleMotionsFor(playerId)) sendMotion(motion, "STEP");
    }

    // Remind once per unmet checkpoint state, rather than flooding held movement keys.

    private void notifyBlockedCheckpoint(String direction) {
        GameState state = server.getState();
        if (!java.util.Set.of("UP", "DOWN", "LEFT", "RIGHT").contains(direction)
                || server.getTimer().isFinished() || state.isWon()) return;
        GameState.Checkpoint checkpoint = state.checkpointFor(playerId);
        if (checkpoint.number() == 0 || checkpoint.released()) return;
        String action;
        if (!checkpoint.submitted() && !checkpoint.hintReady()) {
            action = "Press E to answer your clue, and wait for your partner to send your direction.";
        } else if (!checkpoint.submitted()) {
            action = "Your direction is ready. Press E to answer your clue for your partner.";
        } else {
            action = "Your clue is submitted. Wait for your partner to answer and send your direction.";
        }
        String message = "Checkpoint " + checkpoint.number() + ": " + action;
        if (message.equals(lastBlockedNotice)) return;
        lastBlockedNotice = message;
        send(Protocol.INTERACTION + " - CHECKPOINT_WAIT " + message);
    }

    private void interaction(GameState.Interaction result) {
        if (result.status().equals("QUESTION_HINT")) {
            send(Protocol.QUESTION_HINT + " " + result.id() + " " + result.text());
            return;
        }
        if (result.status().equals("QUESTION")) {
            send(Protocol.QUESTION + " " + result.id() + " " + result.kind() + " " + result.text());
            return;
        }
        send(Protocol.INTERACTION + " " + result.id() + " " + result.status() + " " + result.text());
        if (result.finale() != null) server.publishFinal(result.finale());
        if (result.hint() != null) {
            GameState.Hint hint = result.hint();
            server.sendToTeam(hint.recipientRoute(), Protocol.HINT
                    + " At Choice " + hint.choice() + ", go " + hint.direction() + ".");
        }
        if (result.status().equals("COLLECTED")) {
            server.sendToTeam(result.team(), Protocol.KEY_FOUND + " " + result.team() + " " + result.key());
            if (result.gateOpened()) {
                server.sendToTeam(result.team(),
                        Protocol.GATE_OPEN + " " + result.team() + " " + result.openedGate());
            }
        }
        if (result.status().equals("COLLECTED") || result.hint() != null) {
            Player p = server.getState().getPlayer(playerId);
            send(Protocol.VIEW + " " + p.row + " " + p.col + " "
                    + server.getState().viewFor(playerId));
        }
        if (result.hint() != null) server.refreshCheckpoints();
    }

    // Compare authoritative snapshots after releasing the game lock; send only changed status.

    public synchronized void refreshCheckpoint() {
        if (!joined) return;
        GameState.Checkpoint checkpoint = server.getState().checkpointFor(playerId);
        if (checkpoint.equals(lastCheckpoint)) return;
        lastCheckpoint = checkpoint;
        send(Protocol.CHECKPOINT + " " + checkpoint.number() + " "
                + (checkpoint.submitted() ? 1 : 0) + " " + (checkpoint.hintReady() ? 1 : 0)
                + " " + (checkpoint.released() ? 1 : 0));
    }

    /** Called after movement to both add visible partners and clear stale centre positions. */
    public synchronized void refreshVisiblePlayers() {
        if (!joined) return;
        java.util.List<GameState.Motion> visible = server.getState().visibleMotionsFor(playerId);
        send(Protocol.HIDE_PLAYERS);
        for (GameState.Motion other : visible) {
            send(Protocol.POS + " " + other.id() + " " + other.row() + " " + other.col());
            sendMotion(other, "STEP");
        }
    }

    public synchronized void send(String msg) {
        if (out != null) out.println(msg);
    }
}
