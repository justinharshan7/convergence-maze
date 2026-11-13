package com.convergence.server;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Categorized questions and server-side assignments for one round. */
public class QuestionBank {
    public enum Category { KEY, CLUE, FINAL }

    public static class Question {
        public final Category category;
        public final String text;
        public final String answer;

        public Question(String text, String answer) { this(Category.KEY, text, answer); }
        public Question(Category category, String text, String answer) {
            this.category = Objects.requireNonNull(category);
            this.text = text;
            this.answer = answer;
        }
    }

    private final List<Question> questions = new ArrayList<>();
    private final Map<String, String> hints = new HashMap<>();
    private final Set<String> assigned = new HashSet<>();
    private final Random random = new Random();
    private final boolean devShortcuts;

    public QuestionBank() { this(false); }

    public QuestionBank(boolean devShortcuts) { this.devShortcuts = devShortcuts; }

    public synchronized void load() throws IOException {
        Map<String, String> loadedHints = loadHints();
        InputStream in = QuestionBank.class.getResourceAsStream("/questions.txt");
        if (in == null) throw new IOException("questions.txt not found");
        load(in);
        hints.putAll(loadedHints);
    }

    /** Load UTF-8 data atomically and begin a fresh assignment round. Closes the stream. */
    public synchronized void load(InputStream in) throws IOException {
        List<Question> loaded = new ArrayList<>();
        Set<String> prompts = new HashSet<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            int number = 0;
            while ((line = reader.readLine()) != null) {
                number++;
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] fields = line.split("\\|", -1);
                Category category = Category.KEY;
                if (fields.length == 3) {
                    try { category = Category.valueOf(fields[0].trim()); }
                    catch (IllegalArgumentException e) { throw new IOException("Invalid category at line " + number, e); }
                } else if (fields.length != 2) {
                    throw new IOException("Invalid question at line " + number);
                }
                String text = fields[fields.length - 2].trim();
                String answer = fields[fields.length - 1].trim().toLowerCase(Locale.ROOT);
                if (text.isEmpty() || answer.isEmpty() || !prompts.add(text))
                    throw new IOException("Blank or duplicate question at line " + number);
                loaded.add(new Question(category, text, answer));
            }
        }
        hints.clear();
        questions.clear();
        questions.addAll(loaded);
        resetRound();
    }

    // Optional guidance belongs to this service, separate from the cross-player route hints.

    public synchronized String hint(Question question) {
        if (question == null || question.answer.trim().matches("[+-]?(?:\\d+(?:\\.\\d+)?|\\.\\d+)")) {
            return "";
        }
        return hints.getOrDefault(question.text, "");
    }

    private Map<String, String> loadHints() throws IOException {
        Map<String, String> loaded = new HashMap<>();
        try (InputStream stream = QuestionBank.class.getResourceAsStream("/question-hints.txt")) {
            if (stream == null) throw new IOException("question-hints.txt not found");
            try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.isBlank() || line.startsWith("#")) continue;
                    String[] fields = line.split("\\|", -1);
                    if (fields.length != 2 || fields[0].isBlank() || fields[1].isBlank()
                            || loaded.putIfAbsent(fields[0].trim(), fields[1].trim()) != null) {
                        throw new IOException("Invalid or duplicate question hint");
                    }
                }
            }
        }
        return loaded;
    }

    /** Legacy sampling with replacement; does not reserve a round assignment. KEY only. */
    public synchronized Question random() {
        List<Question> keys = questions(Category.KEY);
        return keys.isEmpty() ? null : keys.get(random.nextInt(keys.size()));
    }

    public boolean check(Question q, String given) {
        return q != null && given != null && ((devShortcuts && given.trim().equals("qqq"))
                || q.answer.trim().equalsIgnoreCase(given.trim()));
    }

    public synchronized List<Question> questions(Category category) {
        Objects.requireNonNull(category);
        return questions.stream().filter(q -> q.category == category).toList();
    }

    /** Legacy entry point reserves KEY questions for the current round. */
    public List<Question> distinct(int count) { return distinct(Category.KEY, count); }

    /** Random assignments without replacement across calls. Failure consumes nothing. */
    public synchronized List<Question> distinct(Category category, int count) {
        if (count < 0) throw new IllegalArgumentException("Negative question count");
        List<Question> available = new ArrayList<>(questions(category).stream()
                .filter(q -> !assigned.contains(q.text)).toList());
        if (available.size() < count) throw new IllegalStateException("Not enough unassigned " + category + " questions");
        Collections.shuffle(available, random);
        List<Question> selection = List.copyOf(available.subList(0, count));
        selection.forEach(q -> assigned.add(q.text));
        return selection;
    }

    public List<Question> selectKeys(int count) { return distinct(Category.KEY, count); }
    public List<Question> selectClues(int count) { return distinct(Category.CLUE, count); }
    public List<Question> distinctFinal(int count) { return selectFinals(count); }

    public List<Question> selectFinals(int count) { return distinct(Category.FINAL, count); }

    /** Call before assigning a new round. Existing assignment lists belong to callers. */
    public synchronized void resetRound() { assigned.clear(); }
}
