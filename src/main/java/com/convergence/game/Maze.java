package com.convergence.game;

/**
 * OWNER: Member 1.
 * The map (server side only: clients never get the whole maze).
 * For now this is a SMALL PLACEHOLDER maze.
 * TODO (Member 1): replace sample() with the exact path from ConvergenceMaze.pdf.
 */
public class Maze {
    private final char[][] grid;

    public Maze(char[][] grid) {
        this.grid = grid;
    }

    public static Maze sample() {
        String[] rows = {
            "###########",
            "#A.......B#",
            "#.#######.#",
            "#.#.....#.#",
            "#.#.###.#.#",
            "#...#F#...#",
            "#.#.###.#.#",
            "#.#.....#.#",
            "#.#######.#",
            "#.........#",
            "###########"
        };
        char[][] g = new char[rows.length][];
        for (int i = 0; i < rows.length; i++) {
            g[i] = rows[i].toCharArray();
        }
        return new Maze(g);
    }

    public int getRows() { return grid.length; }
    public int getCols() { return grid[0].length; }

    /** Outside the map counts as a wall. */
    public char tile(int r, int c) {
        if (r < 0 || c < 0 || r >= getRows() || c >= getCols()) return TileType.WALL;
        return grid[r][c];
    }

    public boolean isWall(int r, int c) { return tile(r, c) == TileType.WALL; }

    /** Finds the first tile of this type. Returns {row, col} or {1, 1} if missing. */
    public int[] find(char type) {
        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < grid[r].length; c++) {
                if (grid[r][c] == type) return new int[]{r, c};
            }
        }
        return new int[]{1, 1};
    }

    /** The (2*radius+1) x (2*radius+1) tiles around a position as one text: row1/row2/... (no spaces). */
    public String viewAround(int row, int col, int radius) {
        StringBuilder sb = new StringBuilder();
        for (int r = row - radius; r <= row + radius; r++) {
            if (r > row - radius) sb.append('/');
            for (int c = col - radius; c <= col + radius; c++) {
                sb.append(tile(r, c));
            }
        }
        return sb.toString();
    }
}
