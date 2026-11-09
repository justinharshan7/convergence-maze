package com.convergence.net.server.round;

/**
 * OWNER: Rathishan M. (networking).
 * STATE pattern (simple form): what the round is doing now decides what players may do.
 *
 *   LOBBY --everyone Ready--> PLAYING
 *
 * Later features add: PLAYING <-> PAUSED (disconnect / reconnect) and
 * PLAYING -> FINISHED -> PLAYING (win or time up, then Ready again for a new round).
 */
public enum RoundPhase {
    LOBBY,      // waiting for players to connect and press Ready
    PLAYING,    // the round is running: move, answer, interact
    PAUSED,     // feature 3: a player dropped, waiting for them
    FINISHED;   // feature 4: won or lost, Ready starts a new round

    /** MOVE, INTERACT and ANSWER are only allowed while playing. Chat is always allowed. */
    public boolean allowsGameplay() { return this == PLAYING; }

    /** READY counts only before a round, or after one has finished. */
    public boolean acceptsReady() { return this == LOBBY || this == FINISHED; }
}
