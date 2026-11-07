package com.convergence.game;

import org.junit.Test;
import com.convergence.common.GameConfig;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import static org.junit.Assert.*;

public class MazeTest {
    private final Maze maze = Maze.load();

    @Test public void drawingHasMirroredRoutesAndAllNumberedObjects() {
        assertEquals(45, maze.objects().size());
        for (int team = 0; team < 2; team++) {
            for (char type : new char[]{TileType.KEY, TileType.GATE, TileType.CLUE, TileType.CHOICE, TileType.TRAP}) {
                int count = type == TileType.KEY ? 9 : 3;
                for (int n = 1; n <= count; n++) {
                    MapObject object = maze.object(team, type, n);
                    assertEquals(type == TileType.CHOICE ? TileType.CLUE : type,
                            maze.tile(object.row(), object.col()));
                    MapObject mirror = maze.object(1 - team, type, n);
                    assertEquals(object.row(), mirror.row());
                    assertEquals(maze.getCols() - 1 - object.col(), mirror.col());
                }
            }
        }
        for (int r = 0; r < maze.getRows(); r++) {
            for (int c = 0; c < maze.getCols(); c++) {
                char tile = maze.tile(r, c);
                char mirror = maze.tile(r, maze.getCols() - 1 - c);
                assertEquals(tile == 'A' ? 'B' : tile == 'B' ? 'A' : tile, mirror);
            }
        }
        assertEquals(TileType.FINAL_PUZZLE, maze.object(-1, TileType.FINAL_PUZZLE, 0).type());
    }

    @Test public void eachGateSeparatesItsStageWithoutBlockingRequiredKeys() {
        for (int team = 0; team < 2; team++) {
            for (int opened = 0; opened <= 3; opened++) {
                Set<String> reachable = reachable(team, opened);
                for (int key = 1; key <= 9; key++) {
                    assertEquals("route " + team + " key " + key + " opened " + opened,
                            key <= (opened + 1) * 3, contains(reachable, maze.object(team, TileType.KEY, key)));
                }
                for (int clue = 1; clue <= 3; clue++) {
                    assertEquals(clue <= opened + 1, contains(reachable, maze.object(team, TileType.CLUE, clue)));
                    assertEquals(clue <= opened + 1, contains(reachable, maze.object(team, TileType.CHOICE, clue)));
                }
                assertEquals(opened == 3, contains(reachable, maze.object(-1, TileType.FINAL_PUZZLE, 0)));
                for (int key = 1; key <= 9; key++) {
                    assertFalse("Cannot enter the other route through the centre",
                            contains(reachable, maze.object(1 - team, TileType.KEY, key)));
                }
            }
        }
    }

    private boolean contains(Set<String> points, MapObject object) {
        return points.contains(object.row() + "," + object.col());
    }

    private Set<String> reachable(int team, int openGates) {
        ArrayDeque<int[]> pending = new ArrayDeque<>();
        Set<String> seen = new HashSet<>();
        pending.add(maze.spawn(team));
        while (!pending.isEmpty()) {
            int[] point = pending.remove();
            int r = point[0], c = point[1];
            if (!maze.permits(team, r, c) || maze.tile(r, c) == TileType.TRAP) continue;
            MapObject object = maze.objectAt(r, c);
            if (object != null && object.type() == TileType.GATE && object.number() > openGates) continue;
            if (!seen.add(r + "," + c)) continue;
            for (int[] d : new int[][]{{-1,0},{1,0},{0,-1},{0,1}}) pending.add(new int[]{r+d[0],c+d[1]});
        }
        return seen;
    }

    @Test public void boundaryIsClosedAndViewsNeverLeakOpposingRouteTiles() {
        for (int r = -1; r <= maze.getRows(); r++) {
            assertTrue(maze.isWall(r, 0));
            assertTrue(maze.isWall(r, maze.getCols()-1));
        }
        for (int c = -1; c <= maze.getCols(); c++) {
            assertTrue(maze.isWall(0, c));
            assertTrue(maze.isWall(maze.getRows()-1, c));
        }
        for (int team = 0; team < 2; team++) {
            for (int r = 0; r < maze.getRows(); r++) {
                for (int c = 0; c < maze.getCols(); c++) {
                    if (!maze.permits(team, r, c)) continue;
                    int radius = GameConfig.VIEW_RADIUS;
                    int size = 2 * radius + 1;
                    String[] view = maze.viewAround(team, r, c, radius).split("/");
                    assertEquals(5, view.length);
                    for (int y = 0; y < size; y++) {
                        assertEquals(5, view[y].length());
                        for (int x = 0; x < size; x++) {
                            if (maze.ownerAt(r+y-radius, c+x-radius) == 1-team) assertEquals('#', view[y].charAt(x));
                        }
                    }
                }
            }
        }
    }

    @Test public void trapsAndBranchEndsAreOutsideTheChoiceView() {
        for (int team = 0; team < 2; team++) {
            for (int n = 1; n <= 3; n++) {
                MapObject choice = maze.object(team, TileType.CHOICE, n);
                MapObject trap = maze.object(team, TileType.TRAP, n);
                assertTrue(Math.max(Math.abs(choice.row()-trap.row()), Math.abs(choice.col()-trap.col()))
                        > GameConfig.VIEW_RADIUS + 1);
                assertFalse(maze.viewAround(team, choice.row(), choice.col(), GameConfig.VIEW_RADIUS)
                        .contains(String.valueOf(TileType.TRAP)));
            }
        }
    }
}
