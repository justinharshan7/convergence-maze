package com.convergence.server;

import com.convergence.common.GameConfig;
import com.convergence.common.Protocol;
import com.convergence.game.GameState;
import com.convergence.game.Player;
import com.convergence.net.common.NetProtocol;
import com.convergence.net.server.NetworkCoordinator;
import com.convergence.net.server.recovery.GameLines;
import com.convergence.net.server.recovery.RecoveryBatch;
import com.convergence.net.server.round.RoundPhase;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

/**
 * OWNER: Server part (Rathishan M.). Reads messages from ONE client (one thread each).
 * Routes key interactions and answers through GameState. Network-layer commands (READY, PONG,
 * SYNCED, RETURN_LOBBY), gameplay permissions, RECONNECT and restore go through NetworkCoordinator.
 */
public class ClientHandler implements Runnable {
    private static final GameState.Checkpoint NO_CHECKPOINT_SENT =
            new GameState.Checkpoint(-1, false, false, false);

    private final Socket socket;
    private final GameServer server;
    private final ChatRelay chatRelay;
    private volatile PrintWriter out;
    private volatile int playerId = -1;
    private volatile int team = -1;
    private volatile int generation;
    private volatile boolean joined;
    private String lastBlockedNotice;
    private String lastCentre;
    private GameState.Checkpoint lastCheckpoint = new GameState.Checkpoint(0, false, false, true);

    public ClientHandler(Socket socket, GameServer server) {
        this.socket = socket;
        this.server = server;
        this.chatRelay = new ChatRelay(server);
    }

    public int getTeam() { return team; }
    public int getPlayerId() { return playerId; }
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
            // Leave the client list first, so messages for this player go to a newer connection.
            server.remove(this);
            close();
            server.net().playerDisconnected(playerId, generation);
        }
    }

    /** Closes this connection (heartbeat timeout or server stop); run() then cleans up. */
    public void close() {
        try { socket.close(); } catch (IOException ignored) { }
    }

    private void handle(String line) throws IOException {
        if (line.isEmpty()) return;
        if (server.net().onLine(playerId, line)) return;   // READY, PONG, SYNCED, RETURN_LOBBY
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
                NetworkCoordinator.Attachment attachment =
                        server.net().playerJoined(me.id, me.team, me.name);
                generation = attachment.generation();
                send(NetProtocol.SESSION + " " + attachment.session().token());
                break;
            }
            case NetProtocol.RECONNECT: {
                if (playerId > 0) return;
                NetworkCoordinator.ReconnectResult result = server.net().playerReconnecting(rest);
                if (!result.accepted()) {
                    send(NetProtocol.RECONNECT_FAILED + " " + result.failure());
                    socket.close();
                    return;
                }
                playerId = result.session().playerId();
                team = result.session().team();
                generation = result.generation();
                lastCheckpoint = NO_CHECKPOINT_SENT;
                send(NetProtocol.SESSION + " " + result.session().token());
                joined = true;
                server.net().playerReconnected(result.session());   // restore batch follows
                break;
            }
            case Protocol.STEP:
                if (!rest.equals("STOP") && !roundRunning(command, rest)) return;   // STOP only selects free mode
                handleStep(rest);
                break;
            case Protocol.MOVE: {
                if (state.usesFreeMovement(playerId) || !roundRunning(command, rest)) return;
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
                server.refreshFinalExit();
                break;
            }
            case Protocol.CHAT: {
                chatRelay.forward(playerId, rest);
                break;
            }
            case Protocol.INTERACT:
                if (server.getTimer().isFinished() || !roundRunning(command, rest)) return;
                interaction(state.interact(playerId));
                break;
            case Protocol.ANSWER: {
                if (server.getTimer().isFinished() || !roundRunning(command, rest)) return;
                String[] answer = rest.split(" ", 2);
                interaction(state.answer(playerId, answer[0], answer.length > 1 ? answer[1] : ""));
                break;
            }
            case Protocol.REQUEST_HINT:
                if (server.getTimer().isFinished() || !roundRunning(command, rest)) return;
                interaction(state.questionHint(playerId, rest));
                break;
            case Protocol.CANCEL:
                interaction(state.cancel(playerId, rest));
                break;
            default:
                System.out.println("Unknown message: " + line);
        }
    }

    // Gameplay permission. In the lobby or while paused the player is told why (questions stay
    // open, refused steps get HOLD). After WIN or LOSE the existing rules answer exactly as before
    // (timer finished: silent; finale won: FINISHED). After a failed recovery: silently blocked.

    private boolean roundRunning(String command, String rest) {
        if (server.net().gameplayAllowed()) return true;
        RoundPhase phase = server.net().phase();
        if (phase == RoundPhase.ENDED) {
            return server.net().lastOutcome() != com.convergence.net.common.RoundOutcome.RECOVERY_FAILED;
        }
        if (playerId < 0) return false;
        String reason = phase == RoundPhase.PAUSED
                ? "The game is paused while your partner reconnects."
                : "The round has not started. Both players must press Ready.";
        switch (command) {
            case Protocol.STEP:
                sendMotion(playerId, "HOLD");
                break;
            case Protocol.INTERACT:
                send(Protocol.INTERACTION + " - UNAVAILABLE " + reason);
                break;
            case Protocol.ANSWER:
            case Protocol.REQUEST_HINT: {
                String id = rest.split(" ", 2)[0];
                send(Protocol.INTERACTION + " " + (id.isEmpty() ? "-" : id) + " UNAVAILABLE " + reason);
                break;
            }
            default:
                break;   // legacy MOVE: silently ignored, as before
        }
        return false;
    }

    private void handleStep(String direction) {
        if (server.getTimer().isFinished()) return;
        GameState state = server.getState();
        GameState.Step step = state.step(playerId, direction, System.nanoTime());
        if (step == null) return;
        if (!step.moved()) {
            if (!direction.equals("STOP")) notifyBlockedCheckpoint(direction);
            sendMotion(playerId, step.snapped() ? "SNAP" : "HOLD");
            server.refreshFinalExit();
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
        server.refreshFinalExit();
    }

    private void sendView() {
        GameState.Motion motion = server.getState().motionFor(playerId);
        send(GameLines.view(motion.row(), motion.col(), server.getState().viewFor(playerId)));
    }

    private void sendMotion(int id, String cause) {
        GameState.Motion motion = server.getState().motionFor(id);
        sendMotion(motion, cause);
    }

    private void sendMotion(GameState.Motion motion, String cause) {
        if (motion == null || !server.getState().usesFreeMovement(motion.id())) return;
        send(GameLines.motion(motion, cause));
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
            send(GameLines.hintAvailability(server.getState(), playerId, result.id()));
            return;
        }
        send(Protocol.INTERACTION + " " + result.id() + " " + result.status() + " " + result.text());
        if (result.finale() != null) server.publishFinal(result.finale());
        if (result.status().equals("EXIT_READY")) {
            send(GameLines.finalExit(server.getState()));
            server.refreshFinalExit();
        }
        if (result.hint() != null) {
            server.sendToTeam(result.hint().recipientRoute(), GameLines.hint(result.hint()));
        }
        if (result.status().equals("COLLECTED")) {
            server.sendToTeam(result.team(), Protocol.KEY_FOUND + " " + result.team() + " " + result.key());
        }
        if (result.gateOpened()) {
            server.sendToTeam(result.team(),
                    Protocol.GATE_OPEN + " " + result.team() + " " + result.openedGate());
        }
        if (result.status().equals("COLLECTED") || result.gateOpened() || result.hint() != null) {
            Player p = server.getState().getPlayer(playerId);
            send(Protocol.VIEW + " " + p.row + " " + p.col + " "
                    + server.getState().viewFor(playerId));
        }
        if (result.hint() != null) server.refreshCheckpoints();
    }

    // ======================= Recovery and fresh round (called on the event thread) =======================

    /** RESTORE_BEGIN, this player's authoritative state, own CHECKPOINT, visible partners, RESTORE_END. */
    public synchronized void sendRestore(int secondsLeft) {
        if (!joined) return;
        send(NetProtocol.RESTORE_BEGIN);
        for (String line : RecoveryBatch.linesFor(server.getState(), playerId, secondsLeft)) send(line);
        lastCheckpoint = NO_CHECKPOINT_SENT;
        refreshCheckpoint();
        refreshVisiblePlayers();
        send(NetProtocol.RESTORE_END);
    }

    /** After a fresh round: new identity view, full time, cleared checkpoint for this player. */
    public synchronized void sendFreshRound() {
        if (!joined) return;
        lastCentre = null;
        lastBlockedNotice = null;
        GameState state = server.getState();
        Player me = state.getPlayer(playerId);
        if (me == null) return;
        send(GameLines.welcome(me.id, me.team));
        send(GameLines.view(me.row, me.col, state.viewFor(me.id)));
        send(GameLines.time(server.getTimer().getSecondsLeft()));
        lastCheckpoint = NO_CHECKPOINT_SENT;
        refreshCheckpoint();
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
        var centre = server.getState().centreForPlayer(playerId);
        String scene = centre == null ? Protocol.CENTRE + " -"
                : Protocol.CENTRE + " " + centre.row() + " " + centre.col();
        if (!scene.equals(lastCentre)) { send(scene); lastCentre = scene; }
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
