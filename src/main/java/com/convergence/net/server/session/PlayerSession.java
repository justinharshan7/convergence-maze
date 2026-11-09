package com.convergence.net.server.session;

/**
 * OWNER: Rathishan M. (networking).
 * What the network layer knows about ONE player: who they are, whether their connection is
 * up, and whether they pressed Ready. Fields are private; changes go through synchronized
 * methods because client threads and the event thread both use a session.
 *
 * The generation number counts connections. A disconnect report from an OLD connection
 * (a smaller generation) is ignored, so it can never mark a newer connection as gone.
 */
public final class PlayerSession {

    private final int playerId;
    private final int team;
    private final String name;
    private final String token;

    private boolean connected;
    private boolean ready;
    private int generation;
    private long lastSeenMillis;

    PlayerSession(int playerId, int team, String name, String token) {
        this.playerId = playerId;
        this.team = team;
        this.name = name;
        this.token = token;
    }

    public int playerId() { return playerId; }
    public int team() { return team; }
    public String name() { return name; }

    /** Secret per-player value, used later by the reconnect feature. Never broadcast it. */
    public String token() { return token; }

    /** A connection now belongs to this player. Returns that connection's generation number. */
    public synchronized int attach(long nowMillis) {
        connected = true;
        lastSeenMillis = nowMillis;
        return ++generation;
    }

    /** The connection with this generation closed. False if it was already replaced or closed. */
    public synchronized boolean detach(int connectionGeneration) {
        if (!connected || connectionGeneration != generation) return false;
        connected = false;
        ready = false;   // a player who left must press Ready again
        return true;
    }

    /** Marks Ready. False if not connected or already ready (nothing changed). */
    public synchronized boolean markReady() {
        if (!connected || ready) return false;
        ready = true;
        return true;
    }

    public synchronized void clearReady() { ready = false; }

    public synchronized void touch(long nowMillis) { lastSeenMillis = nowMillis; }

    public synchronized boolean isConnected() { return connected; }
    public synchronized boolean isReady() { return ready; }
    public synchronized int generation() { return generation; }
    public synchronized long lastSeenMillis() { return lastSeenMillis; }

    @Override
    public synchronized String toString() {
        return "Player " + playerId + " (" + name + ", team " + team + ")"
                + (connected ? " connected" : " disconnected") + (ready ? ", ready" : "");
    }
}
