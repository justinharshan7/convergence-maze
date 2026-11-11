package com.convergence.net.common;

/**
 * OWNER: Rathishan M. (networking).
 * Why a round ended (sent as ROUND_END &lt;outcome&gt;). After any of these, the round waits
 * for RETURN_LOBBY; it never restarts on its own.
 */
public enum RoundOutcome {
    WIN,               // the shared finale was solved
    LOSE,              // the shared timer reached zero
    RECOVERY_FAILED;   // a dropped player did not return within the recovery window

    /** Reads an outcome name, or null if it is not one. */
    public static RoundOutcome parse(String text) {
        for (RoundOutcome outcome : values()) if (outcome.name().equals(text)) return outcome;
        return null;
    }
}
