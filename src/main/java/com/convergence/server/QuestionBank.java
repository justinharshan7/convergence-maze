package com.convergence.server;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * OWNER: Features part (Member 2 or 3).
 * Loads questions.txt (one per line: question|answer) and gives random ones.
 * Need about 30-40 questions: 18 for keys (9 per team), 6 for clues (1 per choice block), some for the final puzzle.
 * TODO: do not give the same question twice in one game, new set after restart,
 *   check an answer, separate lists for keys / clues / final puzzle.
 */
public class QuestionBank {
    public static class Question {
        public final String text;
        public final String answer;

        public Question(String text, String answer) {
            this.text = text;
            this.answer = answer;
        }
    }

    private final List<Question> questions = new ArrayList<>();
    private final Random random = new Random();

    public void load() throws IOException {
        InputStream in = QuestionBank.class.getResourceAsStream("/questions.txt");
        if (in == null) throw new IOException("questions.txt not found");
        try (BufferedReader br = new BufferedReader(new InputStreamReader(in))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                int bar = line.lastIndexOf('|');
                if (bar <= 0) continue;
                questions.add(new Question(line.substring(0, bar), line.substring(bar + 1).trim().toLowerCase()));
            }
        }
    }

    public Question random() {
        if (questions.isEmpty()) return null;
        return questions.get(random.nextInt(questions.size()));
    }

    public boolean check(Question q, String given) {
        return q.answer.equals(given.trim().toLowerCase());
    }
}
