package com.convergence.net.server.recovery;

import com.convergence.game.FinalPuzzle;
import com.convergence.game.GameState;
import com.convergence.game.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * OWNER: Rathishan M. (networking).
 * The authoritative state a reconnecting player needs, read from Harshan's GameState through
 * its public methods (no rule is copied). Nothing is lost while a player is away, because
 * GameState keeps keys, gates, clues, hints, checkpoints, questions, motion and finale progress
 * on the server; recovery only re-sends it.
 *
 * Route privacy: only this player's own VIEW (already filtered by GameState.viewFor), own
 * motion and the hints addressed to this route. Partner positions are added separately by
 * ClientHandler.refreshVisiblePlayers(), which applies the shared-centre filter.
 * CHECKPOINT is added by ClientHandler.refreshCheckpoint() (same rule as normal play).
 */
public final class RecoveryBatch {

    private RecoveryBatch() { }

    /** Lines between RESTORE_BEGIN and RESTORE_END, in the order the client applies them. */
    public static List<String> linesFor(GameState state, int playerId, int secondsLeft) {
        List<String> lines = new ArrayList<>();
        Player player = state.getPlayer(playerId);
        if (player == null) return lines;

        lines.add(GameLines.welcome(player.id, player.team));
        GameState.Motion motion = state.motionFor(playerId);
        lines.add(GameLines.view(motion.row(), motion.col(), state.viewFor(playerId)));
        if (state.usesFreeMovement(playerId)) lines.add(GameLines.motion(motion, "SNAP"));
        lines.add(GameLines.time(secondsLeft));

        state.hintsForRoute(player.team).stream()
                .sorted(Comparator.comparingInt(GameState.Hint::choice))
                .map(GameLines::hint)
                .forEach(lines::add);

        FinalPuzzle.Snapshot finale = state.finalSnapshot();   // null until the finale was opened
        if (finale != null) {
            lines.add(GameLines.finalProgress(finale));
            lines.add(state.isWon() ? GameLines.win(finale)
                    : finale.won() ? GameLines.finalExit(state) : GameLines.finalPuzzle(finale));
            if (!finale.won()) lines.add(GameLines.hintAvailability(state, playerId, finale.token()));
        }
        return lines;
    }
}
