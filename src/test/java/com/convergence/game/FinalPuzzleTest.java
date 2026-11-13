package com.convergence.game;

import com.convergence.server.QuestionBank;
import org.junit.Test;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.Assert.*;

public class FinalPuzzleTest {
    private final Maze maze = Maze.load();

    @Test public void approvedMultiwordAnswerWorksThroughGameState() throws Exception {
        QuestionBank bank = new QuestionBank() {
            @Override public List<Question> distinctFinal(int count) {
                var all = questions(Category.FINAL);
                var phrase = all.stream().filter(q -> q.answer.equals("deck of cards")).findFirst().orElseThrow();
                return List.of(phrase, all.get(0), all.get(1));
            }
        };
        bank.load();
        GameState state = new GameState(bank);
        Player a = state.addPlayer("A"), b = state.addPlayer("B");
        completeRoute(state, a, 0); completeRoute(state, b, 0);
        centre(a, b);
        var first = state.interact(a.id).finale();
        assertEquals(11, first.letters());
        assertEquals("FINAL_ADVANCED", state.answer(b.id, first.token(), "  DECK OF CARDS  ").status());
    }

    public static String solution(String prompt) throws Exception {
        try (var reader = new java.io.BufferedReader(new java.io.InputStreamReader(
                FinalPuzzleTest.class.getResourceAsStream("/questions.txt")))) {
            return reader.lines().filter(line -> line.startsWith("FINAL|"))
                    .map(line -> line.substring(6))
                    .filter(line -> line.substring(0, line.lastIndexOf('|')).equals(prompt))
                    .map(line -> line.substring(line.lastIndexOf('|') + 1)).findFirst().orElseThrow();
        }
    }

    private void completeRoute(GameState state, Player player, int missingKey) throws Exception {
        for (int number = 1; number <= 9; number++) {
            if (number == missingKey) continue;
            MapObject key = maze.object(player.team, TileType.KEY, number);
            player.row = key.row(); player.col = key.col();
            var q = state.interact(player.id);
            assertEquals("COLLECTED", state.answer(player.id, q.id(),
                    KeyProgressTest.solution(q.text())).status());
        }
        for (int gate = 1; gate <= 3; gate++) {
            if (missingKey == 0 || (missingKey - 1) / 3 + 1 != gate) {
                KeyProgressTest.openGate(state, maze, player, gate);
            }
        }
    }

    private void centre(Player a, Player b) {
        a.row = 6; a.col = 23;
        b.row = 6; b.col = 24;
    }

    @Test public void sharedFRequiresBothRoutesEveryGateAndBothConnectedPlayersInCentre()
            throws Exception {
        for (int route = 0; route < 2; route++) for (int gate = 1; gate <= 3; gate++) {
            GameState state = new GameState();
            Player a = state.addPlayer("A"), b = state.addPlayer("B");
            completeRoute(state, a, route == 0 ? gate * 3 : 0);
            completeRoute(state, b, route == 1 ? gate * 3 : 0);
            centre(a, b);
            assertFalse(state.finalEligible());
            assertEquals("NOT_READY", state.interact(a.id).status());
            assertNull(state.finalSnapshot());
        }
        GameState state = new GameState();
        Player a = state.addPlayer("A");
        a.row = 6; a.col = 23;
        assertEquals("NOT_READY", state.interact(a.id).status());
        Player b = state.addPlayer("B");
        completeRoute(state, a, 0); completeRoute(state, b, 0);
        centre(a, b);
        state.setConnected(b.id, false);
        assertEquals("NOT_READY", state.interact(a.id).status());
        state.setConnected(b.id, true);
        b.row = 9; b.col = 27;
        assertFalse(state.finalEligible());
        centre(a, b);
        assertTrue(state.finalEligible());
        var opened = state.interact(a.id);
        assertEquals("FINAL_OPEN", opened.status());
        b.row = 6; b.col = 23;
        assertEquals(opened.finale(), state.interact(b.id).finale());
        assertEquals(Maze.SHARED, maze.ownerAt(6, 23));
    }

    @Test public void threeSharedQuestionsRetryAndPreserveProgressUntilOneSharedWin()
            throws Exception {
        GameState state = new GameState();
        Player a = state.addPlayer("A"), b = state.addPlayer("B");
        MapObject clue = maze.object(0, TileType.CLUE, 1);
        a.row = clue.row(); a.col = clue.col();
        var clueQuestion = state.interact(a.id);
        state.answer(a.id, clueQuestion.id(), "wrong");
        var retainedHints = state.hintsForRoute(1);
        completeRoute(state, a, 0); completeRoute(state, b, 0);
        centre(a, b);
        var snapshot = state.interact(a.id).finale();
        Set<String> prompts = new HashSet<>();
        for (int progress = 0; progress < 3; progress++) {
            assertEquals(progress, snapshot.completed());
            assertEquals(3, snapshot.total());
            assertTrue(prompts.add(snapshot.prompt()));
            String correct = solution(snapshot.prompt());
            assertEquals(correct.replace(" ", "").length(), snapshot.letters());
            assertEquals("STALE", state.answer(a.id, "forged:" + snapshot.questionId(), correct).status());
            assertEquals("STALE", state.answer(a.id, snapshot.sessionId() + ":q999", correct).status());
            assertEquals("INVALID", state.answer(a.id, snapshot.token(), "two2 words").status());
            for (int retry = 0; retry < 10; retry++) {
                assertEquals("RETRY", state.answer(a.id, snapshot.token(), "wrong").status());
                assertEquals(snapshot, state.finalSnapshot());
            }
            assertEquals("CANCELLED", state.cancel(a.id, snapshot.token()).status());
            assertEquals(snapshot, state.interact(a.id).finale());
            var result = state.answer(progress % 2 == 0 ? a.id : b.id, snapshot.token(),
                    "  " + correct.toUpperCase(Locale.ROOT) + "  ");
            assertEquals(progress == 2 ? "FINAL_COMPLETE" : "FINAL_ADVANCED", result.status());
            assertEquals(progress + 1, result.finale().completed());
            assertEquals(progress == 2 ? "FINISHED" : "STALE",
                    state.answer(b.id, snapshot.token(), correct).status());
            snapshot = result.finale();
        }
        assertEquals(3, prompts.size());
        assertTrue(state.elixirComplete()); assertFalse(state.isWon());
        assertFalse(state.activateFinalGate());
        a.row=5; a.col=23; b.row=5; b.col=23;
        assertTrue(state.activateFinalGate());
        assertTrue(state.isWon());
        assertEquals(GameState.Outcome.WON, state.outcome());
        assertFalse(state.move(a.id, "LEFT"));
        assertFalse(state.move(b.id, "RIGHT"));
        assertEquals(retainedHints, state.hintsForRoute(1));
        for (int route = 0; route < 2; route++) for (int gate = 1; gate <= 3; gate++) {
            assertTrue(state.gateOpen(route, gate));
        }
        state.restart();
        assertEquals(snapshot, state.finalSnapshot());
        assertTrue(state.isWon());
    }

    @Test public void eligibilityLossAndPositionRestartRetainSessionAndAcceptedProgress()
            throws Exception {
        GameState state = new GameState();
        Player a = state.addPlayer("A"), b = state.addPlayer("B");
        completeRoute(state, a, 0); completeRoute(state, b, 0);
        centre(a, b);
        var first = state.interact(a.id).finale();
        state.answer(a.id, first.token(), solution(first.prompt()));
        var second = state.finalSnapshot();
        state.setConnected(b.id, false);
        assertEquals("NOT_READY", state.answer(a.id, second.token(), solution(second.prompt())).status());
        assertEquals(second, state.finalSnapshot());
        state.setConnected(b.id, true);
        b.row = 9; b.col = 27;
        assertEquals("NOT_READY", state.answer(a.id, second.token(), "wrong").status());
        state.restart();
        assertEquals(second, state.finalSnapshot());
        assertFalse(state.finalEligible());
        centre(a, b);
        assertEquals(second, state.interact(a.id).finale());
    }

    @Test public void simultaneousAnswersAdvanceOnlyCurrentQuestionAndWinOnce() throws Exception {
        GameState state = new GameState();
        Player a = state.addPlayer("A"), b = state.addPlayer("B");
        completeRoute(state, a, 0); completeRoute(state, b, 0);
        centre(a, b); state.interact(a.id);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            for (int progress = 0; progress < 3; progress++) {
                var q = state.finalSnapshot();
                String correct = solution(q.prompt());
                CountDownLatch start = new CountDownLatch(1);
                List<Future<GameState.Interaction>> results = new ArrayList<>();
                for (Player player : List.of(a, b)) results.add(pool.submit(() -> {
                    start.await(); return state.answer(player.id, q.token(), correct);
                }));
                start.countDown();
                int advances = 0;
                for (var result : results) {
                    if (result.get(5, TimeUnit.SECONDS).finale() != null) advances++;
                }
                assertEquals(1, advances);
                assertEquals(progress + 1, state.finalSnapshot().completed());
            }
        } finally { pool.shutdownNow(); }
    }

    @Test public void finalCategoryIsSeparateAndAcceptsAlphabeticWords() throws Exception {
        QuestionBank bank = new QuestionBank(); bank.load();
        var ordinary = bank.distinct(24);
        var finale = bank.distinctFinal(3);
        assertEquals(3, finale.stream().map(q -> q.text).distinct().count());
        for (var q : finale) {
            assertTrue(q.answer.matches("[a-z]+( [a-z]+)*"));
            assertFalse(ordinary.stream().anyMatch(other -> other.text.equals(q.text)));
        }
        try {
            new FinalPuzzle(List.of(new QuestionBank.Question("Invalid", "two words!"),
                    finale.get(0), finale.get(1)));
            fail("Final answers must be alphabetic words");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("alphabetic"));
        }
    }
}
