package com.convergence.game;

import com.convergence.server.QuestionBank;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class KeyProgressTest {
    @Test public void assignmentsUseSeparateKeyAndClueCategories() throws Exception {
        QuestionBank bank = new QuestionBank(); bank.load();
        GameState state = new GameState(bank);
        Player a = state.addPlayer("A"), b = state.addPlayer("B");
        Maze maze = Maze.load();
        Set<String> prompts = new HashSet<>();
        for (Player player : List.of(a, b)) {
            for (char type : new char[]{'K', '?'}) {
                var category = type == 'K' ? QuestionBank.Category.KEY : QuestionBank.Category.CLUE;
                Set<String> expected = new HashSet<>();
                bank.questions(category).forEach(q -> expected.add(q.text));
                for (int number = 1; number <= (type == 'K' ? 9 : 3); number++) {
                    var object = maze.object(player.team, type, number);
                    player.row = object.row(); player.col = object.col();
                    var question = state.interact(player.id);
                    assertEquals("QUESTION", question.status());
                    assertTrue(expected.contains(question.text()));
                    assertTrue(prompts.add(question.text()));
                }
            }
        }
        assertEquals(24, prompts.size());
        assertEquals(32, bank.selectKeys(32).size());
        assertEquals(14, bank.selectClues(14).size());
    }
    public static String solution(String prompt) throws Exception {
        try (var reader = new java.io.BufferedReader(new java.io.InputStreamReader(
                KeyProgressTest.class.getResourceAsStream("/questions.txt"), java.nio.charset.StandardCharsets.UTF_8))) {
            return reader.lines().filter(s -> !s.startsWith("#") && s.contains("|"))
                    .filter(s -> {
                        String[] fields = s.split("\\|", -1);
                        return fields[fields.length - 2].equals(prompt);
                    })
                    .map(s -> s.substring(s.lastIndexOf('|') + 1)).findFirst().orElseThrow();
        }
    }

    @Test public void bothRoutesRequireTheirOwnNineDistinctKeysAndRenderProgress() throws Exception {
        GameState state = new GameState();
        Maze maze = Maze.load();
        Player a = state.addPlayer("A"), b = state.addPlayer("B");
        Set<String> prompts = new HashSet<>();
        for (Player p : List.of(a, b)) {
            for (int n = 1; n <= 9; n++) {
                MapObject key = maze.object(p.team, TileType.KEY, n);
                p.row = key.row(); p.col = key.col();
                var question = state.interact(p.id);
                assertTrue(prompts.add(question.text()));
                assertEquals(question, state.interact(p.id));
                for (int i = 0; i < 20; i++) {
                    assertEquals("RETRY", state.answer(p.id, question.id(), "wrong").status());
                }
                assertEquals(question, state.interact(p.id));
                assertEquals("STALE", state.answer(p == a ? b.id : a.id,
                        question.id(), solution(question.text())).status());
                assertEquals("STALE", state.answer(p.id, "forged", "anything").status());
                var result = state.answer(p.id, question.id(), solution(question.text()));
                assertEquals("COLLECTED", result.status());
                assertFalse(result.gateOpened());
                assertEquals(0, result.openedGate());
                assertEquals('.', state.viewFor(p.id).split("/")[2].charAt(2));
                assertEquals("STALE", state.answer(p.id, question.id(),
                        solution(question.text())).status());
                assertEquals("EMPTY", state.interact(p.id).status());
                if (n % 3 == 0) {
                    assertFalse(state.gateOpen(p.team, n / 3));
                    openGate(state, maze, p, n / 3);
                }
                for (int gate = 1; gate <= 3; gate++) {
                    assertEquals(n >= gate * 3, state.gateOpen(p.team, gate));
                    if (p == a) assertFalse(state.gateOpen(b.team, gate));
                }
                if (n % 3 == 0) assertGatePassage(state, maze, p, n / 3, true);
            }
        }
        assertEquals(18, prompts.size());
    }

    // Test missing keys in every group without relying on the map's stage order.

    @Test public void eachGateRequiresItsExactKeySetEvenWhenCollectedOutOfOrder() throws Exception {
        for (int team = 0; team < 2; team++) {
            for (int requiredGate = 1; requiredGate <= 3; requiredGate++) {
                GameState state = new GameState();
                Maze maze = Maze.load();
                Player a = state.addPlayer("A"), b = state.addPlayer("B");
                Player player = team == 0 ? a : b;
                int missingKey = requiredGate * 3 - 1;
                for (int number = 9; number >= 1; number--) {
                    if (number == missingKey) continue;
                    collect(state, maze, player, number);
                }
                for (int gate = 1; gate <= 3; gate++) {
                    if (gate != requiredGate) openGate(state, maze, player, gate);
                }
                assertGatePassage(state, maze, player, requiredGate, false);
                for (int gate = 1; gate <= 3; gate++) {
                    assertEquals(gate != requiredGate, state.gateOpen(team, gate));
                    assertFalse(state.gateOpen(1 - team, gate));
                }
                var reward = collect(state, maze, player, missingKey);
                assertEquals(0, reward.openedGate());
                openGate(state, maze, player, requiredGate);
                assertGatePassage(state, maze, player, requiredGate, true);
                assertFalse(state.gateOpen(team, 0));
                assertFalse(state.gateOpen(team, 4));
            }
        }
    }

    public static GameState.Interaction openGate(GameState state, Maze maze, Player player, int number) {
        MapObject gate = maze.object(player.team, TileType.GATE, number);
        player.row = gate.row();
        player.col = gate.col() + (player.team == 0 ? -1 : 1);
        var offer = state.interact(player.id);
        assertEquals("GATE", offer.kind());
        var result = state.answer(player.id, offer.id(), "PLACE_KEYS");
        assertEquals("GATE_OPENED", result.status());
        assertEquals(number, result.openedGate());
        return result;
    }

    private GameState.Interaction collect(GameState state, Maze maze, Player player, int number)
            throws Exception {
        MapObject key = maze.object(player.team, TileType.KEY, number);
        player.row = key.row(); player.col = key.col();
        var question = state.interact(player.id);
        var reward = state.answer(player.id, question.id(), solution(question.text()));
        assertEquals("COLLECTED", reward.status());
        return reward;
    }

    // Approach each mirrored gate from the corridor used by its route.

    private void assertGatePassage(GameState state, Maze maze, Player player, int number,
                                   boolean open) {
        MapObject gate = maze.object(player.team, TileType.GATE, number);
        player.row = gate.row();
        player.col = gate.col() + (player.team == 0 ? -1 : 1);
        String[] before = state.viewFor(player.id).split("/");
        assertEquals(open ? (char) ('j' + number - 1) : (char) ('a' + number - 1),
                before[2].charAt(player.team == 0 ? 3 : 1));
        assertEquals(open, state.move(player.id, player.team == 0 ? "RIGHT" : "LEFT"));
        if (open) assertEquals((char) ('j' + number - 1), state.viewFor(player.id).split("/")[2].charAt(2));
    }

    @Test public void movementCancellationOffTileAndStaleIdsCannotRewardOrCancelNewQuestion() throws Exception {
        GameState state = new GameState(); Player p = state.addPlayer("A");
        state.move(p.id, "DOWN");
        var first = state.interact(p.id);
        state.move(p.id, "UP"); state.move(p.id, "DOWN");
        assertEquals("STALE", state.answer(p.id, first.id(), solution(first.text())).status());
        var second = state.interact(p.id);
        assertNotEquals(first.id(), second.id()); assertEquals(first.text(), second.text());
        assertEquals("STALE", state.cancel(p.id, first.id()).status());
        p.row = 2;
        assertEquals("STALE", state.answer(p.id, second.id(), solution(second.text())).status());
        p.row = 3;
        var third = state.interact(p.id);
        assertEquals("CANCELLED", state.cancel(p.id, third.id()).status());
        assertEquals("STALE", state.answer(p.id, third.id(), solution(third.text())).status());
        Maze maze = Maze.load();
        MapObject other = maze.object(1, TileType.KEY, 1);
        p.row = other.row(); p.col = other.col();
        assertEquals("STALE", state.interact(p.id).status());
    }

    @Test public void questionBankLoadsTwentyFourDistinctPromptsAndChecksNormalizedAnswers()
            throws Exception {
        QuestionBank bank = new QuestionBank(); bank.load(); bank.load();
        var questions = bank.distinct(24);
        assertEquals(24, questions.stream().map(q -> q.text).distinct().count());
        for (var q : questions) {
            assertFalse(q.text.isBlank());
            assertFalse(q.answer.isBlank());
            assertTrue(bank.check(q, " " + q.answer.toUpperCase(Locale.ROOT) + " "));
        }
        try {
            bank.distinct(27);
            fail("Insufficient question content must fail instead of reusing prompts");
        } catch (IllegalStateException expected) {
            assertTrue(expected.getMessage().contains("Not enough"));
        }
    }
}
