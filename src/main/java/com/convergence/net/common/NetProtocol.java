package com.convergence.net.common;

import com.convergence.common.Protocol;

/**
 * OWNER: Rathishan M. (networking).
 * Network-layer messages. Same rule as Protocol.java: one text line, COMMAND arg1 arg2 ...
 * Game messages (JOIN, STEP, VIEW ...) stay in Protocol.java, which this layer does not change.
 * The exact meaning of every message is documented in docs/networking/CONTRACT.md.
 */
public final class NetProtocol {

    private NetProtocol() { }

    // ---- Client -> Server ----
    public static final String READY = "READY";                 // READY
    public static final String PONG = "PONG";                   // PONG <millis copied from PING>
    public static final String RECONNECT = "RECONNECT";         // RECONNECT <token>   (instead of JOIN)
    public static final String SYNCED = "SYNCED";               // SYNCED              (restore applied)
    public static final String RETURN_LOBBY = "RETURN_LOBBY";   // RETURN_LOBBY        (after ROUND_END)

    // ---- Server -> Client ----
    public static final String SESSION = "SESSION";             // SESSION <token>     (after WELCOME / RECONNECT)
    public static final String LOBBY = Protocol.LOBBY;          // LOBBY <phase> <A-state> <B-state> <A-name> <B-name>
    public static final String START = Protocol.START;          // START
    public static final String PAUSE = "PAUSE";                 // PAUSE <secondsLeftToReconnect>
    public static final String RESTORE_BEGIN = "RESTORE_BEGIN"; // RESTORE_BEGIN
    public static final String RESTORE_END = "RESTORE_END";     // RESTORE_END
    public static final String RESUME = "RESUME";               // RESUME
    public static final String ROUND_END = "ROUND_END";         // ROUND_END <WIN|LOSE|RECOVERY_FAILED>
    public static final String RESTART = Protocol.RESTART;      // RESTART LOBBY      (back in the lobby, fresh round)
    public static final String PING = "PING";                   // PING <millis> <yourLatencyMs or -1>
    public static final String RECONNECT_FAILED = "RECONNECT_FAILED"; // RECONNECT_FAILED <UNKNOWN|BUSY>

    // RECONNECT_FAILED reasons
    public static final String REASON_UNKNOWN = "UNKNOWN";      // token not issued by this server: give up
    public static final String REASON_BUSY = "BUSY";            // old connection still open: try again soon
}
