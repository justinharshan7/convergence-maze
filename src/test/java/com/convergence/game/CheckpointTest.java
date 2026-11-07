package com.convergence.game;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class CheckpointTest {
    private final Maze maze = Maze.load();

    private void place(Player player, char type, int number) {
        MapObject object = maze.object(player.team, type, number);
        player.row = object.row(); player.col = object.col();
    }

    @Test public void loaderRetainsBothIdentitiesAndPrefersClueRegardlessOfRecordOrder() {
        List<String> rows = List.of("#######", "#######", "##?####", "#######");
        for (var records : List.of(List.of("0,?,1,2,2", "0,H,1,2,2"),
                List.of("0,H,1,2,2", "0,?,1,2,2"))) {
            Maze fixture = new Maze(rows, records);
            assertEquals(2, fixture.objects().size());
            assertEquals("A-CLUE-1", fixture.objectAt(2, 2).id());
            assertEquals("A-CHOICE-1", fixture.choiceAt(2, 2).id());
        }
        for (int route = 0; route < 2; route++) for (int number = 1; number <= 3; number++) {
            MapObject clue = maze.object(route, TileType.CLUE, number);
            MapObject choice = maze.object(route, TileType.CHOICE, number);
            assertEquals(choice.row(), clue.row()); assertEquals(choice.col(), clue.col());
            assertEquals(clue, maze.objectAt(choice.row(), choice.col()));
        }
    }

    @Test public void loaderRejectsUnrelatedOverlapsDuplicatesAndMissingClueAliases() {
        List<String> rows = List.of("#######", "#######", "##?####", "#######");
        for (var records : List.of(List.of("0,?,1,2,2", "0,H,2,2,2"),
                List.of("0,?,1,2,2", "1,H,1,2,2"), List.of("0,?,1,2,2", "0,K,1,2,2"),
                List.of("0,?,1,2,2", "0,?,1,2,2"), List.of("0,H,1,2,2"))) {
            try { new Maze(rows, records); fail("Invalid overlap accepted: " + records); }
            catch (IllegalArgumentException expected) { assertNotNull(expected.getMessage()); }
        }
    }

    @Test public void ownSubmissionAndIncomingHintAreBothRequiredWithoutPartnerCoLocation()
            throws Exception {
        for (boolean correct : new boolean[]{true, false}) for (int route = 0; route < 2; route++) {
            GameState state = new GameState();
            Player a = state.addPlayer("A"), b = state.addPlayer("B");
            Player me = route == 0 ? a : b, partner = route == 0 ? b : a;
            for (int number = 1; number <= 3; number++) {
                place(me, TileType.CHOICE, number);
                var q = state.interact(me.id);
                assertEquals("CLUE", q.kind());
                for (String direction : List.of("UP", "DOWN", "LEFT", "RIGHT")) {
                    assertFalse(state.move(me.id, direction));
                    assertEquals(q, state.interact(me.id));
                }
                assertFalse(state.checkpointFor(me.id).released());
                assertEquals("INVALID", state.answer(me.id, q.id(), " ").status());
                state.cancel(me.id, q.id());
                assertEquals("STALE", state.answer(me.id, q.id(), "wrong").status());
                assertFalse(state.checkpointFor(me.id).submitted());
                q = state.interact(me.id);
                state.answer(me.id, q.id(), correct ? KeyProgressTest.solution(q.text()) : "wrong");
                assertTrue(state.checkpointFor(me.id).submitted());
                assertFalse(state.checkpointFor(me.id).hintReady());
                assertFalse(state.move(me.id, Clue.directionFor(route, number, true)));
                place(partner, TileType.CLUE, number);
                var other = state.interact(partner.id);
                state.answer(partner.id, other.id(), "wrong");
                partner.row = 2; partner.col = partner.team == 0 ? 3 : 43;
                state.setConnected(partner.id, false);
                assertTrue(state.checkpointFor(me.id).released());
                assertTrue(state.move(me.id, Clue.directionFor(route, number, true)));
                place(me, TileType.TRAP, number);
                state.sendPlayerBackToChoice(me.id);
                assertTrue(state.checkpointFor(me.id).released());
                assertTrue(state.move(me.id, Clue.directionFor(route, number, true)));
                state.setConnected(partner.id, true);
            }
            state.restart();
            for (int number = 1; number <= 3; number++) {
                assertTrue(state.checkpointReleased(route, number));
            }
        }
    }

    @Test public void earlyHintCountsButCannotReplaceOwnSubmission() {
        GameState state = new GameState();
        Player a = state.addPlayer("A"), b = state.addPlayer("B");
        place(b, TileType.CLUE, 1);
        var first = state.interact(b.id); state.answer(b.id, first.id(), "wrong");
        place(a, TileType.CHOICE, 2);
        assertFalse(state.checkpointFor(a.id).hintReady());
        place(b, TileType.CLUE, 2);
        var q = state.interact(b.id); state.answer(b.id, q.id(), "wrong");
        assertEquals(2, state.hintsForRoute(0).size());
        place(a, TileType.CHOICE, 2);
        assertTrue(state.checkpointFor(a.id).hintReady());
        assertFalse(state.checkpointFor(a.id).submitted());
        assertFalse(state.move(a.id, "DOWN"));
        var own = state.interact(a.id); state.answer(a.id, own.id(), "wrong");
        assertTrue(state.checkpointFor(a.id).released());
        assertTrue(state.move(a.id, "DOWN"));
    }

    @Test public void checkpointsCutAllBranchesAndAreReachableInOrderWithoutClueDeadlock() {
        for (int route = 0; route < 2; route++) for (int number = 1; number <= 3; number++) {
            MapObject choice = maze.object(route, TileType.CHOICE, number);
            MapObject clue = maze.object(route, TileType.CLUE, number);
            Set<String> blocked = reachable(route, choice);
            for (MapObject target : List.of(maze.object(route, TileType.KEY, number * 3 - 1),
                    maze.object(route, TileType.TRAP, number))) {
                assertFalse(blocked.contains(target.row() + "," + target.col()));
            }
            assertTrue(reachable(route, null).contains(clue.row() + "," + clue.col()));
            int[][] old = route == 0 ? new int[][]{{2,2},{17,9},{25,3}}
                    : new int[][]{{2,44},{17,37},{25,43}};
            assertEquals('.', maze.tile(old[number - 1][0], old[number - 1][1]));
        }
    }

    private Set<String> reachable(int route, MapObject blocked) {
        Deque<int[]> queue = new ArrayDeque<>(); queue.add(maze.spawn(route));
        Set<String> seen = new HashSet<>();
        while (!queue.isEmpty()) {
            int[] point = queue.remove(); int r = point[0], c = point[1];
            if (!maze.permits(route, r, c) || blocked != null
                    && blocked.row() == r && blocked.col() == c) continue;
            if (!seen.add(r + "," + c) || maze.tile(r, c) == TileType.TRAP) continue;
            for (int[] d : new int[][]{{-1,0},{1,0},{0,-1},{0,1}}) {
                queue.add(new int[]{r + d[0], c + d[1]});
            }
        }
        return seen;
    }
}
