package com.convergence.net.client;

/**
 * OWNER: Rathishan M. (networking).
 * OBSERVER pattern: anything that wants to know about network events (for example
 * NetStatusWindow) implements this and registers with ClientSession.
 * The methods are default no-ops (the ADAPTER idea), so a listener overrides only what it needs.
 * They are called on the network thread: Swing code must use SwingUtilities.invokeLater.
 */
public interface NetEventListener {

    /** Lobby status changed: how many are connected, how many ready, how many needed. */
    default void onLobby(int connected, int ready, int required) { }

    /** Everyone is ready: the round has started. */
    default void onStart() { }
}
