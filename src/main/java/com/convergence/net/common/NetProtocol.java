package com.convergence.net.common;

import com.convergence.common.Protocol;

/**
 * OWNER: Rathishan M. (networking).
 * Extra messages for the network layer. Same rule as Protocol.java:
 * one line of text per message, COMMAND arg1 arg2 ...
 * The game messages (JOIN, MOVE, VIEW ...) stay in Protocol.java, which is not changed.
 */
public final class NetProtocol {

    private NetProtocol() { }

    // ---- Client -> Server ----
    public static final String READY = "READY";          // READY   (lobby: this player is ready)

    // ---- Server -> Client ----
    public static final String LOBBY = Protocol.LOBBY;   // LOBBY <connected> <ready> <required>
    public static final String START = Protocol.START;   // START   (everyone ready: the shared timer runs)

    // Later features add PING/PONG, SESSION/RECONNECT, PAUSE/RESUME and RESTART here.
}
