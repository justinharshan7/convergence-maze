package com.convergence.server;

import org.junit.Test;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.Assert.*;
import static com.convergence.server.QuestionBank.Category.*;

public class QuestionBankTest {
    private QuestionBank loaded() throws IOException {
        QuestionBank bank = new QuestionBank();
        bank.load();
        return bank;
    }

    private ByteArrayInputStream input(String data) {
        return new ByteArrayInputStream(data.getBytes(StandardCharsets.UTF_8));
    }

    @Test public void approvedResourceContainsExactlyEightyCategorizedQuestions() throws Exception {
        QuestionBank bank = loaded();
        assertEquals(50, bank.questions(KEY).size());
        assertEquals(20, bank.questions(CLUE).size());
        assertEquals(10, bank.questions(FINAL).size());
        assertTrue(bank.questions(KEY).stream().anyMatch(q -> q.text.equals("What is 9 × 7?") && q.answer.equals("63")));
        assertTrue(bank.questions(FINAL).stream().anyMatch(q -> q.text.equals("What has a spine but no bones and contains pages?") && q.answer.equals("book")));
        Set<String> prompts = new HashSet<>();
        for (var category : QuestionBank.Category.values()) for (var q : bank.questions(category)) {
            assertEquals(category, q.category);
            assertFalse(q.text.isBlank());
            assertFalse(q.answer.isBlank());
            assertTrue(prompts.add(q.text));
        }
        assertEquals(80, prompts.size());
    }

    @Test public void loadsLegacyAndCategorizedFormatsAsUtf8() throws Exception {
        QuestionBank bank = new QuestionBank();
        bank.load(input("# comment\n\n Legacy? | YES \nKEY|9 × 7?|63\nCLUE|Riddle?|Answer\nFINAL|Final?|END\n"));
        assertEquals(2, bank.questions(KEY).size());
        assertEquals("Legacy?", bank.questions(KEY).get(0).text);
        assertEquals("yes", bank.questions(KEY).get(0).answer);
        assertEquals("9 × 7?", bank.questions(KEY).get(1).text);
        assertEquals(1, bank.questions(CLUE).size());
        assertEquals(1, bank.questions(FINAL).size());
        assertEquals(KEY, new QuestionBank.Question("Old constructor", "yes").category);
    }

    @Test public void answerCheckingIgnoresCaseAndOuterSpacesInEveryCategory() throws Exception {
        QuestionBank bank = loaded();
        for (var category : QuestionBank.Category.values()) for (var q : bank.questions(category)) {
            assertTrue(bank.check(q, " \t" + q.answer.toUpperCase(Locale.ROOT) + " \t"));
            assertFalse(bank.check(q, "definitely incorrect"));
            assertFalse(bank.check(q, null));
        }
        assertTrue(bank.check(new QuestionBank.Question("Prompt", " MiXeD "), " mixed "));
    }

    @Test public void selectionsReserveQuestionsAcrossCallsAndCategories() throws Exception {
        QuestionBank bank = loaded();
        List<QuestionBank.Question> selections = new ArrayList<>(bank.distinct(6));
        selections.addAll(bank.selectKeys(44));
        selections.addAll(bank.selectClues(7));
        selections.addAll(bank.distinct(CLUE, 13));
        selections.addAll(bank.selectFinals(10));
        assertEquals(80, selections.stream().map(q -> q.text).distinct().count());
        assertEquals(50, selections.stream().filter(q -> q.category == KEY).count());
        for (var category : QuestionBank.Category.values()) {
            assertThrows(IllegalStateException.class, () -> bank.distinct(category, 1));
            assertTrue(bank.distinct(category, 0).isEmpty());
        }
    }

    @Test public void resetMakesEntirePoolAvailableAgainWithoutChangingPriorAssignments() throws Exception {
        QuestionBank bank = loaded();
        List<QuestionBank.Question> old = bank.selectKeys(50);
        bank.selectClues(20);
        bank.selectFinals(10);
        bank.resetRound();
        assertEquals(new HashSet<>(old), new HashSet<>(bank.selectKeys(50)));
        assertEquals(20, bank.selectClues(20).size());
        assertEquals(10, bank.selectFinals(10).size());
        assertEquals(50, old.size());
        bank.load();
        assertEquals(50, bank.selectKeys(50).size());
        assertEquals(50, bank.questions(KEY).size());
    }

    @Test public void failedSelectionsConsumeNothingAndSnapshotsAreImmutable() throws Exception {
        QuestionBank bank = loaded();
        assertThrows(IllegalArgumentException.class, () -> bank.distinct(-1));
        assertThrows(IllegalStateException.class, () -> bank.selectKeys(51));
        assertThrows(IllegalStateException.class, () -> bank.selectFinals(11));
        assertThrows(UnsupportedOperationException.class, () -> bank.questions(KEY).clear());
        assertThrows(UnsupportedOperationException.class, () -> bank.distinct(0).clear());
        assertEquals(50, bank.selectKeys(50).size());
        assertEquals(10, bank.selectFinals(10).size());
    }

    @Test public void invalidLoadsLeaveExistingDataAndAssignmentsIntact() throws Exception {
        QuestionBank bank = loaded();
        bank.selectKeys(1);
        for (String invalid : List.of("UNKNOWN|Prompt|answer", "KEY||answer", "Prompt|", "bad", "KEY|P|a\nCLUE|P|b")) {
            assertThrows(IOException.class, () -> bank.load(input(invalid)));
        }
        assertEquals(49, bank.selectKeys(49).size());
        assertThrows(IllegalStateException.class, () -> bank.selectKeys(1));
    }

    @Test public void legacyRandomSamplesKeysWithoutReservingAssignments() throws Exception {
        QuestionBank bank = new QuestionBank();
        assertNull(bank.random());
        bank.load(input("KEY|Only key?|yes\nCLUE|Only clue?|no"));
        for (int i = 0; i < 5; i++) assertEquals(KEY, bank.random().category);
        assertEquals(1, bank.distinct(1).size());
    }

    @Test public void concurrentAssignmentsCannotReuseQuestions() throws Exception {
        QuestionBank bank = loaded();
        ExecutorService pool = Executors.newFixedThreadPool(5);
        try {
            List<Future<List<QuestionBank.Question>>> results = new ArrayList<>();
            for (int i = 0; i < 5; i++) results.add(pool.submit(() -> bank.selectKeys(10)));
            Set<String> prompts = new HashSet<>();
            for (var result : results) for (var q : result.get(5, TimeUnit.SECONDS)) assertTrue(prompts.add(q.text));
            assertEquals(50, prompts.size());
        } finally { pool.shutdownNow(); }
    }

    @Test public void hintContentCoversAllWordAnswersAndPreservesLegacyLoads() throws Exception {
        QuestionBank bank = loaded();
        int words = 0, numbers = 0;
        for (var category : List.of(KEY, CLUE, FINAL)) for (var question : bank.questions(category)) {
            String hint = bank.hint(question);
            if (question.answer.matches("[0-9]+")) {
                assertEquals(question.text, "", hint);
                numbers++;
                continue;
            }
            words++;
            assertFalse(question.text, hint.isBlank());
            assertFalse(hint.contains("\n"));
            assertFalse(hint.equalsIgnoreCase(question.answer));
            assertSame(question, bank.questions(category).stream()
                    .filter(q -> q.text.equals(question.text)).findFirst().orElseThrow());
        }
        assertEquals(53, words);
        assertEquals(27, numbers);
        var word = bank.questions(KEY).stream().filter(q -> !bank.hint(q).isBlank()).findFirst().orElseThrow();
        for (String numeric : List.of("0", "-12", "+15", "3.14", ".5")) {
            assertEquals("", bank.hint(new QuestionBank.Question(word.text, numeric)));
        }
        bank.load(input("Legacy question?|answer"));
        assertEquals("", bank.hint(bank.random()));
        bank.load();
        assertTrue(bank.questions(KEY).stream().anyMatch(q -> !bank.hint(q).isBlank()));
    }
}
