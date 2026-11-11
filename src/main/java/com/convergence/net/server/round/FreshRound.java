package com.convergence.net.server.round;

import com.convergence.game.GameState;
import com.convergence.game.Player;
import com.convergence.net.server.session.PlayerSession;

import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

/**
 * OWNER: Rathishan M. (networking).
 * Builds the game state for a fresh round on the same map. It does NOT reset or copy any
 * gameplay rule itself: it asks Harshan's GameState constructor for a new state (new random
 * questions from a newly loaded QuestionBank) and re-adds the same players with
 * GameState.addPlayer, in join order, so every player keeps the same id, route and token.
 *
 * If GameState later offers its own reset method, only this class changes.
 */
public final class FreshRound {

    private FreshRound() { }

    public static GameState rebuild(Supplier<GameState> newState, List<PlayerSession> players) {
        GameState state = newState.get();
        List<PlayerSession> inJoinOrder = players.stream()
                .sorted(Comparator.comparingInt(PlayerSession::playerId)).toList();
        for (PlayerSession session : inJoinOrder) {
            Player player = state.addPlayer(session.name());
            if (player == null || player.id != session.playerId() || player.team != session.team()) {
                throw new IllegalStateException("Fresh round changed the seat of " + session);
            }
            if (!session.isConnected()) state.setConnected(player.id, false);
        }
        return state;
    }
}
