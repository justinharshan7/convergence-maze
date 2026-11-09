package com.convergence.net.server.round;

import com.convergence.net.common.NetMessage;
import com.convergence.net.common.NetProtocol;
import com.convergence.net.server.session.PlayerSession;
import com.convergence.net.server.session.SessionRegistry;

import java.util.List;

/**
 * OWNER: Rathishan M. (networking).
 * Lobby rules: who is ready, and is everyone ready to START?
 * It only decides. Sending messages and starting the timer belong to NetworkCoordinator.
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

    /** Clears Ready for everyone (after START, so "play again" needs a new Ready). */
    public void resetReadiness() { sessions.clearReady(); }

    /** The LOBBY line every client receives: LOBBY <connected> <ready> <required>. */
    public String statusLine() {
        return NetMessage.format(NetProtocol.LOBBY,
                sessions.connectedCount(), sessions.readyCount(), requiredPlayers);
    }

    public int requiredPlayers() { return requiredPlayers; }
}
