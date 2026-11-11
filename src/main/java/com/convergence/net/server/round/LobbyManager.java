package com.convergence.net.server.round;

import com.convergence.net.common.LobbyState;
import com.convergence.net.server.session.PlayerSession;
import com.convergence.net.server.session.SessionRegistry;

import java.util.List;

/**
 * OWNER: Rathishan M. (networking).
 * Lobby rules: who is ready, is everyone ready to START, and what each route's seat shows.
 * It only decides; sending messages and starting the timer belong to NetworkCoordinator.
 */
public final class LobbyManager {

    private final SessionRegistry sessions;
    private final int requiredPlayers;

    public LobbyManager(SessionRegistry sessions, int requiredPlayers) {
        if (sessions == null) throw new IllegalArgumentException("sessions");
        if (requiredPlayers < 1) throw new IllegalArgumentException("requiredPlayers must be at least 1");
        this.sessions = sessions;
        this.requiredPlayers = requiredPlayers;
    }

    /** Marks this player ready. False if unknown, disconnected or already ready. */
    public boolean markReady(int playerId) {
        PlayerSession session = sessions.find(playerId);
        return session != null && session.markReady();
    }

    /** True when every required player has joined, is connected, and is ready. */
    public boolean everyoneReady() {
        List<PlayerSession> all = sessions.all();
        return all.size() == requiredPlayers
                && all.stream().allMatch(s -> s.isConnected() && s.isReady());
    }

    /** True when every joined player is connected and has confirmed the restore (SYNCED). */
    public boolean everyoneConnectedAndSynced() {
        List<PlayerSession> all = sessions.all();
        return all.size() == requiredPlayers
                && all.stream().allMatch(s -> s.isConnected() && s.isSynced());
    }

    /** Clears Ready for everyone (a fresh round needs a new Ready from both). */
    public void resetReadiness() { sessions.clearReady(); }

    /** Both routes' seats for the LOBBY message. */
    public LobbyState state(RoundPhase phase) {
        PlayerSession a = sessions.onRoute(0);
        PlayerSession b = sessions.onRoute(1);
        return new LobbyState(phase.name(), seatOf(a), seatOf(b),
                a == null ? null : a.name(), b == null ? null : b.name());
    }

    public int requiredPlayers() { return requiredPlayers; }

    private static LobbyState.Seat seatOf(PlayerSession session) {
        if (session == null) return LobbyState.Seat.EMPTY;
        if (!session.isConnected()) return LobbyState.Seat.AWAY;
        return session.isReady() ? LobbyState.Seat.READY : LobbyState.Seat.CONNECTED;
    }
}
