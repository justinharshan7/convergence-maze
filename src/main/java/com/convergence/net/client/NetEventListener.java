package com.convergence.net.client;

import com.convergence.net.common.LobbyState;
import com.convergence.net.common.NetError;
import com.convergence.net.common.RoundOutcome;

/**
 * OWNER: Rathishan M. (networking).
 * OBSERVER pattern: the UI callbacks of the network layer. A screen implements this and registers
 * with ClientSession.addListener(). Every method has an empty default (the ADAPTER idea), so a
 * screen overrides only what it needs.
 *
 * THREADING: called on the network thread. Swing code must use SwingUtilities.invokeLater.
 * Heartbeat replies, SYNCED and reconnection happen automatically; no callback has to do them.
 */
public interface NetEventListener {

    /** WELCOME received: this connection is player {@code playerId} on route {@code team} (0 = A, 1 = B). */
    default void onConnected(int playerId, int team) { }

    /** A connection problem that needs the player's attention (GAME_FULL, CONNECTION_LOST, ...). */
    default void onConnectionError(NetError error) { }

    /** Both routes' lobby seats and the round phase changed. */
    default void onLobby(LobbyState state) { }

    /** Both players were Ready: the round and the shared timer started. */
    default void onRoundStarted() { }

    /** A player dropped: gameplay and the timer are frozen; {@code secondsLeft} to reconnect. */
    default void onPaused(int secondsLeft) { }

    /** This client lost its connection and is retrying (attempt 1, 2, ...). */
    default void onRecovering(int attempt, int secondsLeft) { }

    /** This client's connection was re-established (state restore follows). */
    default void onReconnected() { }

    /** RESTORE_BEGIN: the following game messages re-send saved state (e.g. hints). */
    default void onRestoreStarted() { }

    /** RESTORE_END: restore applied; SYNCED has been sent automatically. */
    default void onRestoreFinished() { }

    /** Both players are connected and synchronised again: gameplay continues. */
    default void onResumed() { }

    /** The round ended (WIN, LOSE or RECOVERY_FAILED). It will not restart by itself. */
    default void onRoundEnded(RoundOutcome outcome) { }

    /** RESTART LOBBY: back in the lobby with a fresh round; both must press Ready again. */
    default void onReturnedToLobby() { }

    /** New round-trip time to the server in milliseconds. */
    default void onLatency(long millis) { }
}
