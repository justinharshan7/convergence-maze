package com.convergence.game;

import com.convergence.common.GameConfig;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * OWNER: Harshan. Authoritative two-player map exploration foundation.
 * TODO: question rewards, gate unlocking, clue consumption, round phases and complete reset.
 * Until question rewards are integrated, all gates remain closed.
 */
public class GameState {
    private final Maze maze = Maze.load();
    private final Map<Integer, Player> players = new HashMap<>();
    private int nextId = 1;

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
        if (!maze.permits(player.team, row, col) || maze.tile(row, col) == TileType.GATE) return false;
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
        return player == null ? "" : maze.viewAround(player.team, player.row, player.col, GameConfig.VIEW_RADIUS);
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
        for (Player player : players.values()) {
            int[] start = maze.spawn(player.team);
            player.row = start[0];
            player.col = start[1];
        }
    }

    public synchronized Player getPlayer(int id) { return players.get(id); }
}
