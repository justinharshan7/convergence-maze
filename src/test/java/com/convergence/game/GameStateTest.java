package com.convergence.game;

import org.junit.Test;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.*;
import static org.junit.Assert.*;

public class GameStateTest {
    private final Maze maze = Maze.load();

    @Test public void simultaneousJoinsAllocateExactlyTwoDistinctRoutes() throws Exception {
        GameState state = new GameState();
        ExecutorService pool = Executors.newFixedThreadPool(12);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Player>> futures = new ArrayList<>();
            for (int i = 0; i < 12; i++) futures.add(pool.submit(() -> { start.await(); return state.addPlayer("Player"); }));
            start.countDown();
            Set<Integer> routes = new HashSet<>();
            int accepted = 0;
            for (Future<Player> future : futures) {
                Player player = future.get(5, TimeUnit.SECONDS);
                if (player != null) { accepted++; routes.add(player.team); }
            }
            assertEquals(2, accepted);
            assertEquals(Set.of(0, 1), routes);
            assertTrue(state.isFull());
            assertNull(state.addPlayer("Third"));
        } finally { pool.shutdownNow(); }
    }

    @Test public void movementBlocksWallsInvalidDirectionsAndClosedGates() {
        GameState state = new GameState();
        Player a = state.addPlayer("A");
        Player b = state.addPlayer("B");
        assertEquals(0, a.team);
        assertEquals(1, b.team);
        assertFalse(state.move(a.id, "UP"));
        assertFalse(state.move(a.id, "TELEPORT"));
        assertFalse(state.move(-1, "DOWN"));
        assertTrue(state.move(a.id, "DOWN"));
        MapObject gate = maze.object(0, TileType.GATE, 1);
        a.row = gate.row(); a.col = gate.col()-1;
        assertFalse(state.move(a.id, "RIGHT"));
        // Even a player at the centre may not walk onto the opposite private route.
        a.row = 8; a.col = 27;
        assertFalse(state.move(a.id, "DOWN"));
    }

    @Test public void eachTrapReturnsOnlyItsPlayerToTheCorrespondingChoice() {
        GameState state = new GameState();
        Player a = state.addPlayer("A");
        Player b = state.addPlayer("B");
        for (Player player : List.of(a, b)) {
            Player other = player == a ? b : a;
            for (int n = 1; n <= 3; n++) {
                int otherRow = other.row, otherCol = other.col;
                MapObject trap = maze.object(player.team, TileType.TRAP, n);
                MapObject choice = maze.object(player.team, TileType.CHOICE, n);
                player.row = trap.row(); player.col = trap.col();
                assertTrue(state.isOnTrap(player.id));
                state.sendPlayerBackToChoice(player.id);
                assertEquals(choice.row(), player.row);
                assertEquals(choice.col(), player.col);
                assertEquals(otherRow, other.row);
                assertEquals(otherCol, other.col);
            }
        }
        state.restart();
        assertArrayEquals(maze.spawn(0), new int[]{a.row,a.col});
        assertArrayEquals(maze.spawn(1), new int[]{b.row,b.col});
    }

    @Test public void positionsAreVisibleOnlyWhenBothPlayersAreInsideTheCentreAndInRange() {
        GameState state = new GameState();
        Player a = state.addPlayer("A");
        Player b = state.addPlayer("B");
        assertTrue(state.visiblePlayersFor(a.id).isEmpty());
        a.row=8; a.col=19;
        b.row=8; b.col=27;
        assertTrue(state.visiblePlayersFor(a.id).isEmpty());
        a.col=25;
        assertEquals(b.id, state.visiblePlayersFor(a.id).get(0).id());
        b.row=9;
        assertTrue(state.visiblePlayersFor(a.id).isEmpty());
    }
}
