package com.convergence.game;

import com.convergence.server.QuestionBank;
import java.util.List;
import java.util.UUID;

/**
 * OWNER: Member 1.
 * Three shared questions and jar progress. GameState owns eligibility and serialises mutations.
 * Full round reset and detailed visual animations remain separate milestones.
 */
public class FinalPuzzle {
    public static final int TOTAL = 3;
    public static final String VICTORY_MESSAGE =
            "Congratulations! The gate to a world of wonders is open. Your adventure begins!";
    private final String sessionId = "f-" + UUID.randomUUID();
    private final List<QuestionBank.Question> questions;
    private boolean opened;
    private int completed;

    public record Snapshot(String sessionId, String questionId, int completed,
                           int total, int letters, String prompt) {
        public String token() { return sessionId + ":" + questionId; }
        public boolean won() { return completed == total; }
    }

    public FinalPuzzle(List<QuestionBank.Question> questions) {
        if (questions.size() != TOTAL || questions.stream().map(q -> q.text).distinct().count()
                != TOTAL || questions.stream().anyMatch(q -> !q.answer.matches("[a-zA-Z]+( [a-zA-Z]+)*"))) {
            throw new IllegalArgumentException("Finale needs three distinct alphabetic questions");
        }
        this.questions = List.copyOf(questions);
    }

    // Snapshots disclose only the prompt, letter count and shared progress.

    Snapshot snapshot() {
        if (!opened) return null;
        if (won()) return new Snapshot(sessionId, "-", completed, TOTAL, 0, "");
        QuestionBank.Question question = questions.get(completed);
        return new Snapshot(sessionId, "q" + (completed + 1), completed, TOTAL,
                question.answer.replace(" ", "").length(), question.text);
    }

    String hint(QuestionBank bank) {
        return opened && !won() ? bank.hint(questions.get(completed)) : "";
    }

    Snapshot open() { opened = true; return snapshot(); }
    boolean won() { return completed == TOTAL; }
    boolean matches(String token) {
        return opened && !won() && snapshot().token().equals(token);
    }

    // The caller validates the current token under the game-state lock before advancing.

    boolean submit(QuestionBank bank, String text) {
        if (!bank.check(questions.get(completed), text)) return false;
        completed++;
        return true;
    }
}
