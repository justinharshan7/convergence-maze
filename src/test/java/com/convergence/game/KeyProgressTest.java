package com.convergence.game;

import com.convergence.server.QuestionBank;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class KeyProgressTest {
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

    @Test public void bothRoutesRequireTheirOwnThreeDistinctKeysAndRenderProgress() throws Exception {
        GameState state = new GameState();
        Maze maze = Maze.load();
        Player a = state.addPlayer("A"), b = state.addPlayer("B");
        Set<String> prompts = new HashSet<>();
        for (Player p : List.of(a, b)) {
            for (int n = 1; n <= 3; n++) {
                MapObject key = maze.object(p.team, TileType.KEY, n);
                p.row = key.row(); p.col = key.col();
                var question = state.interact(p.id);
                assertTrue(prompts.add(question.text()));
                assertEquals(question, state.interact(p.id));
                for (int i = 0; i < 20; i++) assertEquals("RETRY", state.answer(p.id, question.id(), "wrong").status());
                assertEquals("STALE", state.answer(p == a ? b.id : a.id, question.id(), solution(question.text())).status());
                assertEquals("STALE", state.answer(p.id, "forged", "anything").status());
                var result = state.answer(p.id, question.id(), solution(question.text()));
                assertEquals("COLLECTED", result.status());
                assertEquals(n == 3, result.gateOpened());
                assertEquals('.', state.viewFor(p.id).split("/")[2].charAt(2));
                assertEquals("STALE", state.answer(p.id, question.id(), solution(question.text())).status());
                assertEquals("EMPTY", state.interact(p.id).status());
                assertEquals(n == 3, state.gateOpen(p.team, 1));
                if (p == a) assertFalse(state.gateOpen(b.team, 1));
            }
            MapObject gate = maze.object(p.team, TileType.GATE, 1);
            p.row = gate.row(); p.col = gate.col() + (p.team == 0 ? -1 : 1);
            assertTrue(state.move(p.id, p.team == 0 ? "RIGHT" : "LEFT"));
            assertEquals('.', state.viewFor(p.id).split("/")[2].charAt(2));
            assertFalse(state.gateOpen(p.team, 2));
        }
        assertEquals(6, prompts.size());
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
        for (MapObject object : List.of(maze.object(0, TileType.KEY, 4), maze.object(0, TileType.CLUE, 1))) {
            p.row = object.row(); p.col = object.col();
            assertEquals("UNSUPPORTED", state.interact(p.id).status());
        }
        MapObject other = maze.object(1, TileType.KEY, 1);
        p.row = other.row(); p.col = other.col();
        assertEquals("STALE", state.interact(p.id).status());
    }

    @Test public void questionBankLoadsSixValidatedDistinctPromptsAndChecksNormalizedAnswers() throws Exception {
        QuestionBank bank = new QuestionBank(); bank.load(); bank.load();
        var questions = bank.distinct(6);
        assertEquals(6, questions.stream().map(q -> q.text).distinct().count());
        for (var q : questions) assertTrue(bank.check(q, " " + q.answer.toUpperCase(Locale.ROOT) + " "));
    }
}
