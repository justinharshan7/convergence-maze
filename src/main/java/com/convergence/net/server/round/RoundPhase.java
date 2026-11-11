package com.convergence.net.server.round;

/**
 * OWNER: Rathishan M. (networking).
 * STATE pattern (simple form): the round's phase decides what players may do.
 *
 *   LOBBY --both connected + Ready--> PLAYING
 *   PLAYING --a player drops--> PAUSED --both back + SYNCED--> PLAYING
 *   PLAYING --WIN / LOSE--> ENDED      PAUSED --30 s expired--> ENDED (RECOVERY_FAILED)
 *   ENDED --RETURN_LOBBY--> LOBBY  (fresh round, Ready cleared; never automatic)
 */
public enum RoundPhase {
    LOBBY,     // waiting for two connected, Ready players
    PLAYING,   // round running: movement, interactions, answers
    PAUSED,    // a player dropped: everything waits, timer frozen
    ENDED;     // won, lost or recovery failed: waiting for RETURN_LOBBY

    /** STEP (direction), MOVE, INTERACT, ANSWER and REQUEST_HINT are allowed only while playing. */
    public boolean allowsGameplay() { return this == PLAYING; }

    /** READY counts only in the lobby. */
    public boolean acceptsReady() { return this == LOBBY; }
}
