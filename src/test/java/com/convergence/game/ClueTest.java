package com.convergence.game;

import org.junit.Test;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.Assert.*;

public class ClueTest {
    private final Maze maze = Maze.load();

    private GameState.Interaction question(GameState state, Player player, char kind, int number) {
        MapObject object = maze.object(player.team, kind, number);
        player.row = object.row(); player.col = object.col();
        return state.interact(player.id);
    }

    @Test public void allTwentyFourAssignmentsAreDistinctAndStable() {
        GameState state = new GameState();
        Set<String> prompts = new HashSet<>();
        for (Player player : List.of(state.addPlayer("A"), state.addPlayer("B"))) {
            for (char kind : new char[]{TileType.KEY, TileType.CLUE}) {
                for (int number = 1; number <= (kind == TileType.KEY ? 9 : 3); number++) {
                    var first = question(state, player, kind, number);
                    assertTrue(prompts.add(first.text()));
                    state.cancel(player.id, first.id());
                    var reopened = state.interact(player.id);
                    assertEquals(first.text(), reopened.text());
                    assertNotEquals(first.id(), reopened.id());
                }
            }
        }
        assertEquals(24, prompts.size());
    }

    @Test public void bothOutcomesConsumeAllSixCluesExactlyOnceAndSurvivePositionRestart()
            throws Exception {
        for (boolean correct : new boolean[]{true, false}) {
            GameState state = new GameState();
            Player a = state.addPlayer("A"), b = state.addPlayer("B");
            for (Player player : List.of(a, b)) {
                for (int number = 1; number <= 3; number++) {
                    var q = question(state, player, TileType.CLUE, number);
                    assertEquals("CLUE", q.kind());
                    String answer = correct ? KeyProgressTest.solution(q.text()) : "wrong";
                    var result = state.answer(player.id, q.id(), answer);
                    assertEquals("CLUE_SUBMITTED", result.status());
                    assertEquals("Clue submitted. A direction has been sent to your partner.",
                            result.text());
                    assertFalse(result.gateOpened());
                    assertEquals(1 - player.team, result.hint().recipientRoute());
                    assertEquals(number, result.hint().choice());
                    assertEquals(Clue.directionFor(1 - player.team, number, correct),
                            result.hint().direction());
                    assertEquals("STALE", state.answer(player.id, q.id(), answer).status());
                    assertEquals("CONSUMED", state.interact(player.id).status());
                    assertEquals('.', state.viewFor(player.id).split("/")[2].charAt(2));
                    assertEquals(number, state.hintsForRoute(1 - player.team).size());
                }
            }
            state.restart();
            assertEquals(3, state.hintsForRoute(0).size());
            assertEquals(3, state.hintsForRoute(1).size());
            for (Player player : List.of(a, b)) for (int number = 1; number <= 3; number++) {
                assertEquals("CONSUMED", question(state, player, TileType.CLUE, number).status());
            }
        }
    }

    @Test public void cancellationBlockedMovementAndRejectedSubmissionsNeverConsume() throws Exception {
        GameState state = new GameState();
        Player a = state.addPlayer("A"), b = state.addPlayer("B");
        var first = question(state, a, TileType.CLUE, 1);
        String correct = KeyProgressTest.solution(first.text());
        assertEquals("INVALID", state.answer(a.id, first.id(), "  ").status());
        assertEquals("STALE", state.answer(b.id, first.id(), correct).status());
        assertEquals("STALE", state.answer(a.id, "forged", correct).status());
        state.cancel(a.id, first.id());
        assertEquals("STALE", state.answer(a.id, first.id(), correct).status());
        var next = state.interact(a.id);
        assertEquals(first.text(), next.text());
        assertFalse(state.move(a.id, "RIGHT"));
        assertEquals(next, state.interact(a.id));
        state.cancel(a.id, next.id());
        assertEquals("STALE", state.answer(a.id, next.id(), correct).status());
        var offTile = question(state, a, TileType.CLUE, 1);
        a.col++;
        assertEquals("STALE", state.answer(a.id, offTile.id(), correct).status());
        assertTrue(state.hintsForRoute(1).isEmpty());
        assertEquals("QUESTION", question(state, a, TileType.CLUE, 1).status());
    }

    @Test public void unavailableRecipientPreservesPendingAndAcceptedHintSurvivesDeliveryRace()
            throws Exception {
        GameState state = new GameState();
        Player a = state.addPlayer("A"), b = state.addPlayer("B");
        var q = question(state, a, TileType.CLUE, 1);
        state.setConnected(b.id, false);
        assertEquals("UNAVAILABLE", state.answer(a.id, q.id(), "wrong").status());
        assertEquals(q, state.interact(a.id));
        assertTrue(state.hintsForRoute(1).isEmpty());
        state.setConnected(a.id, false);
        assertEquals("UNAVAILABLE", state.answer(a.id, q.id(), "wrong").status());
        state.setConnected(a.id, true);
        state.setConnected(b.id, true);
        var accepted = state.answer(a.id, q.id(), "wrong");
        state.setConnected(b.id, false);
        assertEquals(List.of(accepted.hint()), state.hintsForRoute(1));
        assertEquals("STALE", state.answer(a.id, q.id(), "wrong").status());
        assertEquals("CONSUMED", state.interact(a.id).status());
    }

    @Test public void concurrentSubmissionsGenerateOnlyOneHint() throws Exception {
        GameState state = new GameState();
        Player a = state.addPlayer("A"); state.addPlayer("B");
        var q = question(state, a, TileType.CLUE, 1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<GameState.Interaction>> results = new ArrayList<>();
            for (int i = 0; i < 2; i++) results.add(pool.submit(() -> {
                start.await(); return state.answer(a.id, q.id(), "wrong");
            }));
            start.countDown();
            int hints = 0;
            for (var result : results) if (result.get(5, TimeUnit.SECONDS).hint() != null) hints++;
            assertEquals(1, hints);
            assertEquals(1, state.hintsForRoute(1).size());
        } finally { pool.shutdownNow(); }
    }

    @Test public void allDirectionPairsFollowMapBranchesToNextKeyOrLinkedTrap() {
        String[][] correct = {{"DOWN", "DOWN", "RIGHT"}, {"DOWN", "DOWN", "LEFT"}};
        String[][] wrong = {{"RIGHT", "LEFT", "DOWN"}, {"LEFT", "RIGHT", "DOWN"}};
        for (int route = 0; route < 2; route++) for (int n = 1; n <= 3; n++) {
            MapObject choice = maze.object(route, TileType.CHOICE, n);
            assertEquals(correct[route][n - 1], Clue.directionFor(route, n, true));
            assertEquals(wrong[route][n - 1], Clue.directionFor(route, n, false));
            assertTrue(branchReaches(choice, correct[route][n - 1],
                    maze.object(route, TileType.KEY, n * 3 - 1)));
            assertTrue(branchReaches(choice, wrong[route][n - 1],
                    maze.object(route, TileType.TRAP, n)));
            assertFalse(branchReaches(choice, wrong[route][n - 1],
                    maze.object(route, TileType.KEY, n * 3 - 1)));
            assertFalse(branchReaches(choice, correct[route][n - 1],
                    maze.object(route, TileType.TRAP, n)));
        }
    }

    // Block the original junction so a first-step test cannot turn back to another branch.

    private boolean branchReaches(MapObject choice, String direction, MapObject target) {
        int dr = direction.equals("DOWN") ? 1 : 0;
        int dc = direction.equals("RIGHT") ? 1 : direction.equals("LEFT") ? -1 : 0;
        Deque<int[]> queue = new ArrayDeque<>();
        Set<String> seen = new HashSet<>();
        seen.add(choice.row() + "," + choice.col());
        queue.add(new int[]{choice.row() + dr, choice.col() + dc});
        while (!queue.isEmpty()) {
            int[] point = queue.remove(); int r = point[0], c = point[1];
            if (!maze.permits(choice.team(), r, c) || !seen.add(r + "," + c)) continue;
            if (r == target.row() && c == target.col()) return true;
            if (maze.tile(r, c) == TileType.TRAP) continue;
            for (int[] d : new int[][]{{-1,0},{1,0},{0,-1},{0,1}}) {
                queue.add(new int[]{r + d[0], c + d[1]});
            }
        }
        return false;
    }
}
