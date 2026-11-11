package com.convergence.net.server.session;

import java.security.SecureRandom;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * OWNER: Rathishan M. (networking).
 * Every PlayerSession on this server, found by player id, route or secret token.
 * synchronized: many client threads register and look up players at the same time.
 * Lists are returned as copies, so nobody can change the registry from outside.
 */
public final class SessionRegistry {

    private static final int TOKEN_BYTES = 16;   // 128 random bits, shown as 32 hex characters

    private final SecureRandom random = new SecureRandom();
    private final Map<Integer, PlayerSession> byId = new LinkedHashMap<>();
    private final Map<String, PlayerSession> byToken = new HashMap<>();

    /** Creates the session for a newly joined player. Registering the same id again returns the first session. */
    public synchronized PlayerSession register(int playerId, int team, String name) {
        PlayerSession existing = byId.get(playerId);
        if (existing != null) return existing;
        String token;
        do {
            token = newToken();
        } while (byToken.containsKey(token));
        PlayerSession session = new PlayerSession(playerId, team, name == null ? "player" : name, token);
        byId.put(playerId, session);
        byToken.put(token, session);
        return session;
    }

    /** The session for this player id, or null. */
    public synchronized PlayerSession find(int playerId) { return byId.get(playerId); }

    /** The session on this route (0 = A, 1 = B), or null. */
    public synchronized PlayerSession onRoute(int team) {
        for (PlayerSession session : byId.values()) if (session.team() == team) return session;
        return null;
    }

    /** The session for this token, or null. */
    public synchronized PlayerSession findByToken(String token) {
        return token == null ? null : byToken.get(token);
    }

    /** All sessions in join order (a copy). */
    public synchronized List<PlayerSession> all() { return List.copyOf(byId.values()); }

    public synchronized int size() { return byId.size(); }

    // The counts work on a copy, so the registry lock and a session lock are never held together.

    public int connectedCount() {
        return (int) all().stream().filter(PlayerSession::isConnected).count();
    }

    public int readyCount() {
        return (int) all().stream().filter(PlayerSession::isReady).count();
    }

    public void clearReady() {
        for (PlayerSession session : all()) session.clearReady();
    }

    private String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}
