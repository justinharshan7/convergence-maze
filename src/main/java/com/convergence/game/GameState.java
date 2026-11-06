package com.convergence.game;

import com.convergence.common.GameConfig;
import com.convergence.server.QuestionBank;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * OWNER: Harshan. Authoritative two-player map exploration foundation.
 * TODO: question rewards, gate unlocking, clue consumption, round phases and complete reset.
 * Keys 1-3 unlock only their own route's first gate.
 */
public class GameState {
    private final Maze maze = Maze.load();
    private final Map<Integer, Player> players = new HashMap<>();
    private int nextId = 1;
    private final QuestionBank bank;
    private final Map<String, QuestionBank.Question> assignments = new HashMap<>();
    private final java.util.Set<String> collected = new java.util.HashSet<>();
    private final Map<Integer, Pending> pending = new HashMap<>();
    private long nextQuestion = 1;
    private record Pending(String id, MapObject key) {}
    public record Interaction(String id, String status, String text, int team, int key, boolean gateOpened) {}

    public GameState() { this(loadBank()); }
    public GameState(QuestionBank bank) {
        this.bank = bank;
        List<QuestionBank.Question> questions = bank.distinct(6);
        for (int team = 0; team < 2; team++) for (int n = 1; n <= 3; n++)
            assignments.put(maze.object(team, TileType.KEY, n).id(), questions.get(team * 3 + n - 1));
    }
    private static QuestionBank loadBank() {
        QuestionBank bank = new QuestionBank();
        try { bank.load(); } catch (java.io.IOException e) { throw new IllegalStateException(e); }
        return bank;
    }
    private Interaction feedback(String id, String status, String text) {
        return new Interaction(id, status, text, -1, 0, false);
    }
    public synchronized boolean gateOpen(int team, int number) {
        if (number != 1) return false;
        for (int n = 1; n <= 3; n++) if (!collected.contains(maze.object(team, TileType.KEY, n).id())) return false;
        return true;
    }
    public synchronized Interaction interact(int playerId) {
        Player p = players.get(playerId);
        if (p == null) return feedback("-", "STALE", "Join before interacting.");
        MapObject key = maze.objectAt(p.row, p.col);
        if (key == null) return feedback("-", "EMPTY", "Stand on a key tile and press E.");
        if (key.team() != p.team) return feedback("-", "STALE", "This object belongs to the other route.");
        if (key.type() == TileType.CLUE || key.type() == TileType.KEY && key.number() > 3)
            return feedback("-", "UNSUPPORTED", "This key or clue is not implemented yet.");
        if (key.type() != TileType.KEY || collected.contains(key.id()))
            return feedback("-", "EMPTY", "No uncollected supported key here.");
        Pending active = pending.get(playerId);
        if (active == null || !active.key.equals(key)) {
            active = new Pending("q" + nextQuestion++, key);
            pending.put(playerId, active);
        }
        return feedback(active.id, "QUESTION", assignments.get(key.id()).text);
    }
    public synchronized Interaction cancel(int playerId, String id) {
        Pending active = pending.get(playerId);
        if (active == null || !active.id.equals(id)) return feedback(id, "STALE", "Question is no longer active.");
        pending.remove(playerId);
        return feedback(id, "CANCELLED", "Question cancelled. Press E to try again.");
    }
    public synchronized Interaction answer(int playerId, String id, String text) {
        Player p = players.get(playerId);
        Pending active = pending.get(playerId);
        if (p == null || active == null || !active.id.equals(id))
            return feedback(id, "STALE", "Question is no longer active.");
        MapObject key = active.key;
        if (key.team() != p.team || p.row != key.row() || p.col != key.col() || collected.contains(key.id())) {
            pending.remove(playerId);
            return feedback(id, "STALE", "Stand on the key and press E again.");
        }
        if (!bank.check(assignments.get(key.id()), text)) return feedback(id, "RETRY", "Incorrect. Try again; no penalty.");
        boolean wasOpen = gateOpen(p.team, 1);
        collected.add(key.id());
        pending.remove(playerId);
        return new Interaction(id, "COLLECTED", "Key collected.", p.team, key.number(), !wasOpen && gateOpen(p.team, 1));
    }

    public synchronized boolean isFull() { return players.size() >= GameConfig.MAX_PLAYERS; }

    /** Capacity check and allocation are ONE operation, including simultaneous JOIN requests. */
    public synchronized Player addPlayer(String name) {
        if (isFull()) return null;
        int team = players.values().stream().anyMatch(p -> p.team == 0) ? 1 : 0;
        int[] start = maze.spawn(team);
        Player player = new Player(nextId++, name, team, start[0], start[1]);
        players.put(player.id, player);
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
        StringBuilder view = new StringBuilder(maze.viewAround(player.team, player.row, player.col, GameConfig.VIEW_RADIUS));
        for (int y = 0; y < 5; y++) for (int x = 0; x < 5; x++) {
            MapObject object = maze.objectAt(player.row + y - 2, player.col + x - 2);
            if (object != null && object.team() == player.team &&
                    (collected.contains(object.id()) || object.type() == TileType.GATE && gateOpen(player.team, object.number())))
                view.setCharAt(y * 6 + x, TileType.PATH);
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
