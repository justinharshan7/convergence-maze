package com.convergence.game;

import com.convergence.common.GameConfig;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * OWNER: Member 1. The server-side truth of the game (rules live here).
 * Already working: players, movement, 9 x 9 view for each player, trap = that player goes back.
 *
 * RULES (decided):
 *  - Players move independently. Keys count for the TEAM (either player can collect them).
 *  - Gates open for the whole team after 3 keys (keys 1-3, 4-6, 7-9).
 *  - Keys: solve a question from the question bank. Wrong answer = try again.
 *  - Clue box: ONE question, asked once. Clue n helps choice n of the OTHER team.
 *    Correct answer = right path hint, wrong answer = wrong path hint (to both players of that team).
 *  - Choice block: a plain junction. No question, no pop-up. The server only remembers it as the place
 *    a trapped player returns to.
 *  - Trap (the wrong way): ONLY the player who stepped on it goes back to the choice block and the
 *    shared timer loses 1 minute. Then they walk the right path freely.
 *  - No lives system.
 *  - Timer up = restart (same map, new random questions).
 *
 * TODO (Member 1): keys, gates, clue boxes, final puzzle, win, restart.
 */
public class GameState {
    private final Maze maze = Maze.sample();
    private final Map<Integer, Player> players = new HashMap<>();
    private final Map<Integer, int[]> lastChoice = new HashMap<>();   // playerId -> {row, col}
    private int nextId = 1;

    public synchronized boolean isFull() {
        return players.size() >= GameConfig.MAX_PLAYERS;
    }

    public synchronized Player addPlayer(String name) {
        int id = nextId++;
        int team = players.size() < 2 ? 0 : 1;   // first 2 players = Team A, next 2 = Team B
        int[] start = maze.find(team == 0 ? TileType.START_A : TileType.START_B);
        Player p = new Player(id, name, team, start[0], start[1]);
        players.put(id, p);
        lastChoice.put(id, new int[]{start[0], start[1]});
        return p;
    }

    /** Returns true if the move was valid. */
    public synchronized boolean move(int playerId, String dir) {
        Player p = players.get(playerId);
        if (p == null) return false;
        int r = p.row, c = p.col;
        switch (dir) {
            case "UP": r--; break;
            case "DOWN": r++; break;
            case "LEFT": c--; break;
            case "RIGHT": c++; break;
            default: return false;
        }
        if (maze.isWall(r, c)) return false;
        // TODO (Member 1): closed gates must block the way
        p.row = r;
        p.col = c;
        if (maze.tile(r, c) == TileType.CHOICE) {
            lastChoice.put(playerId, new int[]{r, c});   // remember the last choice block of this player
        }
        return true;
    }

    public synchronized boolean isOnTrap(int playerId) {
        Player p = players.get(playerId);
        return p != null && maze.tile(p.row, p.col) == TileType.TRAP;
    }

    /** Trap: ONLY this player goes back to the last choice block. The teammate is not moved. */
    public synchronized Player sendPlayerBackToChoice(int playerId) {
        Player p = players.get(playerId);
        int[] spot = lastChoice.get(playerId);
        if (p == null || spot == null) return p;
        p.row = spot[0];
        p.col = spot[1];
        return p;
    }

    /** The 9 x 9 tiles this player is allowed to see (fog of war). */
    public synchronized String viewFor(int playerId) {
        Player p = players.get(playerId);
        if (p == null) return "";
        return maze.viewAround(p.row, p.col, GameConfig.VIEW_RADIUS);
    }

    /** The other player of the same team (the only other player this player may see). */
    public synchronized List<Player> teammates(int playerId) {
        List<Player> result = new ArrayList<>();
        Player me = players.get(playerId);
        if (me == null) return result;
        for (Player p : players.values()) {
            if (p.team == me.team && p.id != playerId) result.add(p);
        }
        return result;
    }

    /** TODO (Member 1): full restart (keys, gates, new random questions). Positions are reset here. */
    public synchronized void restart() {
        for (Player p : players.values()) {
            int[] start = maze.find(p.team == 0 ? TileType.START_A : TileType.START_B);
            p.row = start[0];
            p.col = start[1];
            lastChoice.put(p.id, new int[]{start[0], start[1]});
        }
    }

    public synchronized Player getPlayer(int id) { return players.get(id); }
}
