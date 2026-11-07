package com.convergence.server;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Locale;

/**
 * OWNER: Features part (Member 2 or 3).
 * Loads questions.txt (one per line: question|answer) and gives random ones.
 * Supplies distinct key/clue questions and checks answers on the server. GameState keeps
 * assignments stable; the resource has 24 route prompts and three separate final prompts.
 * FINAL-prefixed entries form a separate alphabetic finale category.
 * TODO: new assignments when a full round reset is implemented.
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
    private final List<Question> finalQuestions = new ArrayList<>();
    private final Random random = new Random();
    private final boolean devShortcuts;

    public QuestionBank() { this(false); }

    public QuestionBank(boolean devShortcuts) { this.devShortcuts = devShortcuts; }

    public void load() throws IOException {
        questions.clear();
        finalQuestions.clear();
        InputStream in = QuestionBank.class.getResourceAsStream("/questions.txt");
        if (in == null) throw new IOException("questions.txt not found");
        try (BufferedReader br = new BufferedReader(new InputStreamReader(in))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                int bar = line.lastIndexOf('|');
                if (bar <= 0) continue;
                boolean finale = line.startsWith("FINAL|");
                String prompt = line.substring(finale ? 6 : 0, bar).trim();
                String answer = line.substring(bar + 1).trim().toLowerCase(Locale.ROOT);
                if (finale && (prompt.isBlank() || !answer.matches("[a-z]+"))) {
                    throw new IOException("Final questions require a prompt and alphabetic answer");
                }
                (finale ? finalQuestions : questions).add(new Question(prompt, answer));
            }
        }
    }

    public Question random() {
        if (questions.isEmpty()) return null;
        return questions.get(random.nextInt(questions.size()));
    }

    public boolean check(Question q, String given) {
        if (devShortcuts && given.trim().equals("qqq")) return true;
        return q.answer.equals(given.trim().toLowerCase(Locale.ROOT));
    }

    /** Sample through the existing service, without replacement; fail instead of reusing prompts. */
    public List<Question> distinct(int count) {
        return distinctFrom(questions, count);
    }

    // Finale content never enters the key/clue assignment pool.

    public List<Question> distinctFinal(int count) {
        return distinctFrom(finalQuestions, count);
    }

    private List<Question> distinctFrom(List<Question> source, int count) {
        List<Question> pool = source.stream().filter(q -> !q.text.isBlank() && !q.answer.isBlank())
                .collect(java.util.stream.Collectors.toMap(q -> q.text, q -> q, (a, b) -> a))
                .values().stream().toList();
        if (pool.size() < count) throw new IllegalStateException("Not enough distinct validated questions");
        if (count == 0) return List.of();
        List<Question> candidates = new ArrayList<>(pool);
        java.util.Collections.shuffle(candidates, random);
        Question first = source == questions ? random() : source.get(random.nextInt(source.size()));
        if (candidates.remove(first)) candidates.add(0, first);
        return List.copyOf(candidates.subList(0, count));
    }
}
