package com.convergence.net.common;

import com.convergence.common.GameConfig;

/**
 * OWNER: Rathishan M. (networking).
 * All network numbers in ONE place (ports, timeouts). Game numbers stay in GameConfig.
 */
public final class NetConfig {

    private NetConfig() { }   // constants only, no objects

    // ---- Ports ----
    public static final int GAME_PORT = GameConfig.PORT;          // TCP 5000: the game connection

    // ---- Lobby ----
    public static final int REQUIRED_PLAYERS = GameConfig.MAX_PLAYERS;   // two players, one per route

    // ---- Connecting ----
    public static final int CONNECT_TIMEOUT_MS = 5000;            // give up connecting after 5 s

    // ---- Heartbeat ----
    public static final int HEARTBEAT_INTERVAL_MS = 3000;         // server sends PING every 3 s
    public static final int HEARTBEAT_TIMEOUT_MS = 10000;         // silent for 10 s = connection is dead

    // ---- Recovery ----
    public static final int RECONNECT_WINDOW_SECONDS = 60;        // a dropped player has 1 minute to return
    public static final int RECONNECT_RETRY_MS = 2000;            // the client retries every 2 s
}
