package com.convergence.game;

import com.convergence.common.GameConfig;
import com.convergence.server.QuestionBank;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * OWNER: Harshan. Authoritative two-player map exploration foundation.
 * TODO: round phases, coordinated disconnect pause/recovery and complete reset.
 * Each group of three keys unlocks only its own route's corresponding gate.
 */
public class GameState {
    private final Maze maze = Maze.load();
    private final Map<Integer, Player> players = new HashMap<>();
    private int nextId = 1;
    private final QuestionBank bank;
    private final Map<String, QuestionBank.Question> assignments = new HashMap<>();
    private final java.util.Set<String> collected = new java.util.HashSet<>();
    private final java.util.Set<String> consumedClues = new java.util.HashSet<>();
    private final java.util.Set<Integer> connectedPlayers = new java.util.HashSet<>();
    private final Map<String, Hint> acceptedHints = new HashMap<>();
    private final Map<Integer, Pending> pending = new HashMap<>();
    private long nextQuestion = 1;
    private record Pending(String id, MapObject object) {}
    public record Hint(String clueId, int recipientRoute, int choice, String direction) {}
    public record Interaction(String id, String status, String text, int team, int key,
                              boolean gateOpened, String kind, Hint hint) {

        // Identify the gate unlocked by this reward; zero means no gate opened.

        public int openedGate() {
            return gateOpened ? gateForKey(key) : 0;
        }
    }

    public GameState() { this(loadBank()); }
    public GameState(QuestionBank bank) {
        this.bank = bank;
        assignQuestions();
    }

    // Draw keys and clues together so all 24 assignments are distinct and stable.

    private void assignQuestions() {
        int keysPerRoute = GameConfig.KEYS_PER_TEAM;
        List<QuestionBank.Question> questions = bank.distinct(24);
        int index = 0;
        for (int team = 0; team < GameConfig.MAX_PLAYERS; team++) {
            for (int number = 1; number <= keysPerRoute; number++) {
                String keyId = maze.object(team, TileType.KEY, number).id();
                assignments.put(keyId, questions.get(index++));
            }
            for (int number = 1; number <= 3; number++) {
                String clueId = maze.object(team, TileType.CLUE, number).id();
                assignments.put(clueId, questions.get(index++));
            }
        }
    }
    private static QuestionBank loadBank() {
        QuestionBank bank = new QuestionBank();
        try { bank.load(); } catch (java.io.IOException e) { throw new IllegalStateException(e); }
        return bank;
    }
    private Interaction feedback(String id, String status, String text) {
        return new Interaction(id, status, text, -1, 0, false, "", null);
    }
    private static int gateForKey(int keyNumber) {
        return (keyNumber - 1) / GameConfig.KEYS_PER_GATE + 1;
    }

    // Check the keys required by this gate on this route only.

    public synchronized boolean gateOpen(int team, int number) {
        if (team < 0 || team >= GameConfig.MAX_PLAYERS
                || number < 1 || number > GameConfig.GATES_PER_TEAM) return false;
        int firstKey = (number - 1) * GameConfig.KEYS_PER_GATE + 1;
        for (int key = firstKey; key < firstKey + GameConfig.KEYS_PER_GATE; key++) {
            if (!collected.contains(maze.object(team, TileType.KEY, key).id())) return false;
        }
        return true;
    }

    // Offer a question only for an available key or clue under the requesting player.

    public synchronized Interaction interact(int playerId) {
        Player p = players.get(playerId);
        if (p == null) return feedback("-", "STALE", "Join before interacting.");
        MapObject key = maze.objectAt(p.row, p.col);
        if (key == null) return feedback("-", "EMPTY", "Stand on a key or clue and press E.");
        if (key.team() != p.team) return feedback("-", "STALE", "This object belongs to the other route.");
        if (consumedClues.contains(key.id()))
            return feedback("-", "CONSUMED", "This clue has already been submitted.");
        if ((key.type() != TileType.KEY && key.type() != TileType.CLUE)
                || collected.contains(key.id()))
            return feedback("-", "EMPTY", "No available key or clue here.");
        Pending active = pending.get(playerId);
        if (active == null || !active.object.equals(key)) {
            active = new Pending("q" + nextQuestion++, key);
            pending.put(playerId, active);
        }
        return new Interaction(active.id, "QUESTION", assignments.get(key.id()).text,
                -1, 0, false, key.type() == TileType.CLUE ? "CLUE" : "KEY", null);
    }
    public synchronized Interaction cancel(int playerId, String id) {
        Pending active = pending.get(playerId);
        if (active == null || !active.id.equals(id)) return feedback(id, "STALE", "Question is no longer active.");
        pending.remove(playerId);
        return feedback(id, "CANCELLED", "Question cancelled. Press E to try again.");
    }

    // Recheck ownership and position before checking the answer or granting a reward.

    public synchronized Interaction answer(int playerId, String id, String text) {
        Player p = players.get(playerId);
        Pending active = pending.get(playerId);
        if (p == null || active == null || !active.id.equals(id))
            return feedback(id, "STALE", "Question is no longer active.");
        if (!connectedPlayers.contains(playerId)) {
            return feedback(id, "UNAVAILABLE", "Your connection is unavailable; try again later.");
        }
        MapObject key = active.object;
        if (key.team() != p.team || p.row != key.row() || p.col != key.col()
                || collected.contains(key.id()) || consumedClues.contains(key.id())) {
            pending.remove(playerId);
            return feedback(id, "STALE", "Stand on the object and press E again.");
        }
        if (key.type() == TileType.CLUE) return answerClue(p, active, text);
        if (!bank.check(assignments.get(key.id()), text)) {
            return feedback(id, "RETRY", "Incorrect. Try again; no penalty.");
        }
        int gate = gateForKey(key.number());
        boolean wasOpen = gateOpen(p.team, gate);
        collected.add(key.id());
        pending.remove(playerId);
        return new Interaction(id, "COLLECTED", "Key collected.", p.team, key.number(),
                !wasOpen && gateOpen(p.team, gate), "KEY", null);
    }

    // Consume either clue outcome once, retaining the hint before any transport attempt.

    private Interaction answerClue(Player player, Pending active, String text) {
        if (text.isBlank()) {
            return feedback(active.id, "INVALID", "Enter an answer before submitting this clue.");
        }
        int recipient = 1 - player.team;
        boolean available = players.values().stream().anyMatch(
                other -> other.team == recipient && connectedPlayers.contains(other.id));
        if (!available) {
            return feedback(active.id, "UNAVAILABLE",
                    "The other player is unavailable. This clue has not been consumed.");
        }
        MapObject clue = active.object;
        boolean correct = bank.check(assignments.get(clue.id()), text);
        Hint hint = new Hint(clue.id(), recipient, clue.number(),
                Clue.directionFor(recipient, clue.number(), correct));
        consumedClues.add(clue.id());
        acceptedHints.put(clue.id(), hint);
        pending.remove(player.id);
        return new Interaction(active.id, correct ? "CLUE_CORRECT" : "CLUE_WRONG",
                correct ? "Clue submitted. Your answer was correct."
                        : "Clue submitted. Your answer was incorrect.",
                player.team, 0, false, "CLUE", hint);
    }

    // Presence only: future networking recovery must coordinate pause and synchronisation.

    public synchronized void setConnected(int playerId, boolean connected) {
        if (!players.containsKey(playerId)) return;
        if (connected) connectedPlayers.add(playerId);
        else connectedPlayers.remove(playerId);
    }

    // Retained server-side state is available for future recovery, without delivery guarantees.

    public synchronized List<Hint> hintsForRoute(int route) {
        return acceptedHints.values().stream()
                .filter(hint -> hint.recipientRoute() == route).toList();
    }

    public synchronized boolean isFull() { return players.size() >= GameConfig.MAX_PLAYERS; }

    /** Capacity check and allocation are ONE operation, including simultaneous JOIN requests. */
    public synchronized Player addPlayer(String name) {
        if (isFull()) return null;
        int team = players.values().stream().anyMatch(p -> p.team == 0) ? 1 : 0;
        int[] start = maze.spawn(team);
        Player player = new Player(nextId++, name, team, start[0], start[1]);
        players.put(player.id, player);
        connectedPlayers.add(player.id);
        return player;
    }

    public synchronized boolean move(int playerId, String direction) {
        Player player = players.get(playerId);
        if (player == null) return false;
        int row = player.row, col = player.col;
        switch (direction) {
            case "UP": row--; break;
            case "DOWN": row++; break;
            case "LEFT": col--; break;
            case "RIGHT": col++; break;
            default: return false;
        }
        MapObject destination = maze.objectAt(row, col);
        if (!maze.permits(player.team, row, col) || maze.tile(row, col) == TileType.GATE
                && !gateOpen(player.team, destination.number())) return false;
        pending.remove(playerId);
        player.row = row;
        player.col = col;
        return true;
    }

    public synchronized boolean isOnTrap(int playerId) {
        Player player = players.get(playerId);
        return player != null && maze.tile(player.row, player.col) == TileType.TRAP;
    }

    /** Use the trap's numbered choice, even if a malformed path skipped a previous checkpoint. */
    public synchronized Player sendPlayerBackToChoice(int playerId) {
        Player player = players.get(playerId);
        if (player == null) return null;
        MapObject trap = maze.objectAt(player.row, player.col);
        if (trap == null || trap.type() != TileType.TRAP) return player;
        MapObject choice = maze.object(player.team, TileType.CHOICE, trap.number());
        player.row = choice.row();
        player.col = choice.col();
        return player;
    }

    public synchronized String viewFor(int playerId) {
        Player player = players.get(playerId);
        if (player == null) return "";
        int radius = GameConfig.VIEW_RADIUS;
        int size = 2 * radius + 1;
        StringBuilder view = new StringBuilder(
                maze.viewAround(player.team, player.row, player.col, radius));

        // Overlay progress only on this route, preserving the maze's visibility mask.

        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            MapObject object = maze.objectAt(player.row + y - radius, player.col + x - radius);
            if (object != null && object.team() == player.team
                    && (collected.contains(object.id()) || consumedClues.contains(object.id())
                    || object.type() == TileType.GATE
                    && gateOpen(player.team, object.number()))) {
                view.setCharAt(y * (size + 1) + x, TileType.PATH);
            }
        }
        return view.toString();
    }

    /** Neither positions nor route tiles from the other route are sent during private exploration. */
    public record VisiblePlayer(int id, int row, int col) {}

    public synchronized List<VisiblePlayer> visiblePlayersFor(int playerId) {
        List<VisiblePlayer> visible = new ArrayList<>();
        Player me = players.get(playerId);
        if (me == null || !maze.isShared(me.row, me.col)) return visible;
        for (Player other : players.values()) {
            if (other.id != me.id && maze.isShared(other.row, other.col)
                    && Math.abs(other.row - me.row) <= GameConfig.VIEW_RADIUS
                    && Math.abs(other.col - me.col) <= GameConfig.VIEW_RADIUS) visible.add(new VisiblePlayer(other.id, other.row, other.col));
        }
        return visible;
    }

    /** Position reset only. Full question/progression reset belongs to the round-lifecycle milestone. */
    public synchronized void restart() {
        pending.clear();
        for (Player player : players.values()) {
            int[] start = maze.spawn(player.team);
            player.row = start[0];
            player.col = start[1];
        }
    }

    public synchronized Player getPlayer(int id) { return players.get(id); }
}
