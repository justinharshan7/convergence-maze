package com.convergence.common;

/** SHARED. Game numbers in ONE place. Tell the team before changing. */
public class GameConfig {
    public static final int PORT = 5000;
    public static final int MAX_PLAYERS = 2;                 // one player per route
    public static final int GAME_SECONDS = 20 * 60;          // shared timer (20 minutes, tune after testing)
    public static final int TRAP_TIME_PENALTY_SECONDS = 60;  // a trap takes 1 minute off the shared timer
    public static final int VIEW_RADIUS = 2;                 // each player sees 5 x 5 tiles around them
    // Fixed-point free movement: no floating-point positions are trusted from clients.

    public static final int POSITION_UNITS = 1000;
    public static final int WALK_STEP_UNITS = 120;
    public static final int PLAYER_RADIUS_UNITS = 160;
    public static final int WALK_INTERVAL_MS = 50;
    public static final int WALK_MIN_INTERVAL_MS = 45;
    public static final int KEYS_PER_TEAM = 9;
    public static final int KEYS_PER_GATE = 3;
    public static final int GATES_PER_TEAM = 3;
}
