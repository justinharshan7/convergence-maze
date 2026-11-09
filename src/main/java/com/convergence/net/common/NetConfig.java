package com.convergence.net.common;

import com.convergence.common.GameConfig;

/**
 * OWNER: Rathishan M. (networking).
 * All network numbers in ONE place (ports, timeouts). Game numbers stay in GameConfig.
 */
public final class NetConfig {

    private NetConfig() { }   // constants only, no objects

    // ---- Ports ----
    public static final int GAME_PORT = GameConfig.PORT;      // TCP 5000: the existing game connection

    // ---- Lobby ----
    public static final int REQUIRED_PLAYERS = GameConfig.MAX_PLAYERS;   // START needs this many Ready players

    // Later features add their numbers here (discovery port, heartbeat and reconnect timeouts).
}
