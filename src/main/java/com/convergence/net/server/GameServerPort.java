package com.convergence.net.server;

/**
 * OWNER: Rathishan M. (networking).
 * ADAPTER / interface: what the network layer needs from the game server.
 * The existing GameServer will implement it in the final hook step. Because the network layer
 * depends only on this interface, it can be tested with a fake server and no real sockets.
 */
public interface GameServerPort {

    /** Sends one line to every connected client. */
    void broadcast(String line);

    /** Sends one line to one player's connection (unused until later features). */
    void sendTo(int playerId, String line);

    /** Everyone is ready: start the shared game timer. */
    void beginRound();
}
