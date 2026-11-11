package com.convergence.net.server;

/**
 * OWNER: Rathishan M. (networking).
 * ADAPTER / interface: everything the network layer needs from the game server.
 * GameServer implements it. Because NetworkCoordinator depends only on this interface,
 * it is unit-tested with a fake server, and gameplay rules stay in GameState.
 */
public interface GameServerPort {

    /** Sends one line to every JOINED player (never to sockets that have not joined). */
    void sendToPlayers(String line);

    /** Sends one line to this player's current connection, if connected. */
    void sendTo(int playerId, String line);

    /** Closes this player's current connection (heartbeat timeout). */
    void closeConnection(int playerId);

    /** Marks the player present / absent in GameState (GameState.setConnected). */
    void setPresence(int playerId, boolean connected);

    /** Both players Ready: start the shared timer. */
    void beginRound();

    /** A player dropped: freeze the shared timer. */
    void pauseRound();

    /** Both players back and synchronised: continue the shared timer. */
    void resumeRound();

    /** Return to lobby: fresh game state (new questions, same map, same seats) and full time. */
    void resetRound();

    /** Sends the restore batch (RESTORE_BEGIN ... RESTORE_END) to this player's connection. */
    void restorePlayer(int playerId);
}
