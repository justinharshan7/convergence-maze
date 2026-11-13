package com.convergence.net.server.recovery;

import com.convergence.common.Protocol;
import com.convergence.game.FinalPuzzle;
import com.convergence.game.GameState;

/**
 * OWNER: Rathishan M. (networking).
 * Builds the existing game protocol lines (Protocol.java formats) in ONE place, so normal play
 * and recovery send exactly the same text. Only formatting: no gameplay decisions.
 */
public final class GameLines {

    private GameLines() { }

    public static String welcome(int playerId, int team) {
        return Protocol.WELCOME + " " + playerId + " " + team;
    }

    public static String view(int row, int col, String tiles) {
        return Protocol.VIEW + " " + row + " " + col + " " + tiles;
    }

    public static String time(int secondsLeft) {
        return Protocol.TIME + " " + secondsLeft;
    }

    /** MOTION &lt;id&gt; &lt;row&gt; &lt;col&gt; &lt;offsetX&gt; &lt;offsetY&gt; &lt;facing&gt; &lt;version&gt; &lt;cause&gt;. */
    public static String motion(GameState.Motion motion, String cause) {
        return Protocol.MOTION + " " + motion.id() + " " + motion.row() + " " + motion.col() + " "
                + motion.offsetX() + " " + motion.offsetY() + " " + motion.facing()
                + " " + motion.version() + " " + cause;
    }

    public static String hint(GameState.Hint hint) {
        return Protocol.HINT + " At Choice " + hint.choice() + ", go " + hint.direction() + ".";
    }

    // Availability is server-owned; the client never receives the answer to classify it.

    public static String hintAvailability(GameState state, int playerId, String questionId) {
        boolean available = state.questionHint(playerId, questionId).status().equals("QUESTION_HINT");
        return Protocol.QUESTION_HINT_AVAILABLE + " " + questionId + " " + (available ? 1 : 0);
    }

    public static String finalProgress(FinalPuzzle.Snapshot snapshot) {
        return Protocol.FINAL_PROGRESS + " " + snapshot.sessionId() + " "
                + snapshot.completed() + " " + snapshot.total();
    }

    public static String finalPuzzle(FinalPuzzle.Snapshot snapshot) {
        return Protocol.FINAL_PUZZLE + " " + snapshot.sessionId() + " " + snapshot.questionId()
                + " " + snapshot.completed() + " " + snapshot.total() + " " + snapshot.letters()
                + " " + snapshot.prompt();
    }

    public static String finalExit(GameState state) {
        return Protocol.FINAL_EXIT + " " + state.finalSnapshot().sessionId() + " " + state.finalExitCount();
    }

    public static String win(FinalPuzzle.Snapshot snapshot) {
        return Protocol.WIN + " " + snapshot.sessionId() + " " + FinalPuzzle.VICTORY_MESSAGE;
    }
}
