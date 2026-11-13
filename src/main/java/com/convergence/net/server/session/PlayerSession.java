package com.convergence.net.server.session;

/**
 * OWNER: Rathishan M. (networking).
 * What the network layer knows about ONE player: identity, secret token, whether the connection
 * is up, Ready, restore synchronisation and heartbeat data. Fields are private and every change
 * goes through a synchronized method (client threads, the heartbeat and the event thread share it).
 *
 * The generation number counts connections. A report from an OLD connection (smaller generation)
 * is ignored, so a stale socket can never disconnect or speak for a newer one.
 */
public final class PlayerSession {

    private final int playerId;
    private final int team;
    private final String name;
    private final String token;

    private int avatar;
    private boolean avatarsEnabled;
    private boolean connected;
    private boolean ready;
    private boolean synced = true;   // false while a restored client has not confirmed SYNCED
    private int generation;
    private long lastSeenMillis;
    private long latencyMillis = -1;

    PlayerSession(int playerId, int team, String name, String token) {
        this.playerId = playerId;
        this.team = team;
        this.avatar = team;
        this.name = name;
        this.token = token;
    }

    // Selection belongs to the session, so reconnect and Play Again retain it.

    public synchronized void reserveAvatar(int value) {
        if (value < 0 || value >= com.convergence.common.AvatarChoice.COUNT) {
            throw new IllegalArgumentException("Unknown avatar");
        }
        avatar = value;
    }

    public synchronized void selectAvatar(int value) {
        if (value < 0 || value >= com.convergence.common.AvatarChoice.COUNT) {
            throw new IllegalArgumentException("Unknown avatar");
        }
        avatar = value;
        avatarsEnabled = true;
    }
    public synchronized int avatar() { return avatar; }
    public synchronized boolean avatarsEnabled() { return avatarsEnabled; }

    public int playerId() { return playerId; }
    public int team() { return team; }
    public String name() { return name; }

    /** Secret per-player value for reconnection. Only ever sent to this player. */
    public String token() { return token; }

    /** First connection (JOIN). Returns this connection's generation number. */
    public synchronized int attach(long nowMillis) {
        connected = true;
        synced = true;
        lastSeenMillis = nowMillis;
        return ++generation;
    }

    /**
     * Reconnection: succeeds only while the old connection is down. {@code whileLocked} runs inside
     * this session's lock (used to mark the player present in GameState atomically).
     * Returns the new generation, or -1 if the player is still connected (BUSY).
     */
    public synchronized int reattach(long nowMillis, Runnable whileLocked) {
        if (connected) return -1;
        connected = true;
        lastSeenMillis = nowMillis;
        latencyMillis = -1;
        if (whileLocked != null) whileLocked.run();
        return ++generation;
    }

    /**
     * The connection with this generation closed. False if it was already replaced or closed.
     * {@code whileLocked} runs inside the lock, so a reconnection cannot slip in between.
     */
    public synchronized boolean detach(int connectionGeneration, Runnable whileLocked) {
        if (!connected || connectionGeneration != generation) return false;
        connected = false;
        ready = false;   // a player who left must press Ready again
        if (whileLocked != null) whileLocked.run();
        return true;
    }

    public boolean detach(int connectionGeneration) { return detach(connectionGeneration, null); }

    /** Marks Ready. False if not connected or already ready (nothing changed). */
    public synchronized boolean markReady() {
        if (!connected || ready) return false;
        ready = true;
        return true;
    }

    public synchronized void clearReady() { ready = false; }

    /** A restore batch was sent; wait for this client's SYNCED before resuming. */
    public synchronized void awaitSync() { synced = false; }

    /** The client confirmed SYNCED. */
    public synchronized void markSynced() { synced = true; }

    public synchronized void touch(long nowMillis) { lastSeenMillis = nowMillis; }

    public synchronized void recordLatency(long millis) { latencyMillis = Math.max(0, millis); }

    public synchronized boolean isConnected() { return connected; }
    public synchronized boolean isReady() { return ready; }
    public synchronized boolean isSynced() { return synced; }
    public synchronized int generation() { return generation; }
    public synchronized long lastSeenMillis() { return lastSeenMillis; }
    public synchronized long latencyMillis() { return latencyMillis; }

    /** True if this generation is the connection currently attached. */
    public synchronized boolean isCurrent(int connectionGeneration) {
        return connected && connectionGeneration == generation;
    }

    @Override
    public synchronized String toString() {
        return "Player " + playerId + " (" + name + ", route " + (team == 0 ? "A" : "B") + ")"
                + (connected ? " connected" : " away") + (ready ? ", ready" : "")
                + (latencyMillis >= 0 ? ", ping " + latencyMillis + " ms" : "");
    }
}
