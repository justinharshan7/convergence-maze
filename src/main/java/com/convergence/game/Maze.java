package com.convergence.game;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** OWNER: Harshan. Fixed mirrored map and numbered object metadata, retained only by the server. */
public final class Maze {
    public static final int SHARED = -1;
    private final char[][] grid;
    private final Map<Integer, MapObject> objects = new HashMap<>();
    private final Map<String, MapObject> identities = new HashMap<>();

    Maze(List<String> rows, List<String> metadata) {
        if (rows.isEmpty() || rows.get(0).isEmpty()) throw new IllegalArgumentException("Empty map");
        grid = new char[rows.size()][];
        for (int r = 0; r < rows.size(); r++) {
            grid[r] = rows.get(r).toCharArray();
            if (grid[r].length != rows.get(0).length()) throw new IllegalArgumentException("Ragged map");
        }
        for (String line : metadata) {
            if (line.isBlank() || line.startsWith("#")) continue;
            String[] fields = line.split(",");
            if (fields.length != 5) throw new IllegalArgumentException("Invalid object: " + line);
            MapObject object = new MapObject(Integer.parseInt(fields[0]), fields[1].charAt(0),
                    Integer.parseInt(fields[2]), Integer.parseInt(fields[3]), Integer.parseInt(fields[4]));
            char physicalTile = tile(object.row(), object.col());
            boolean choiceAlias = object.type() == TileType.CHOICE && physicalTile == TileType.CLUE;
            if ((!choiceAlias && physicalTile != object.type())
                    || ownerAt(object.row(), object.col()) != object.team()
                    || identities.putIfAbsent(object.id(), object) != null) {
                throw new IllegalArgumentException("Object does not match map: " + line);
            }
            int position = index(object.row(), object.col());
            MapObject previous = objects.get(position);
            if (previous != null && !matchingCheckpoint(previous, object)) {
                throw new IllegalArgumentException("Unrelated objects overlap: " + line);
            }
            if (previous == null || object.type() == TileType.CLUE) objects.put(position, object);
        }
        for (MapObject object : identities.values()) {
            if (object.type() == TileType.CHOICE && tile(object.row(), object.col()) == TileType.CLUE
                    && !matchingCheckpoint(object, objectAt(object.row(), object.col()))) {
                throw new IllegalArgumentException("Choice alias requires its matching clue");
            }
        }
    }

    // Only a matching clue and choice may share one physical tile, in either loading order.

    private boolean matchingCheckpoint(MapObject first, MapObject second) {
        return first.team() == second.team() && first.number() == second.number()
                && ((first.type() == TileType.CLUE && second.type() == TileType.CHOICE)
                || (first.type() == TileType.CHOICE && second.type() == TileType.CLUE));
    }

    public static Maze load() {
        try {
            return new Maze(read("/maps/convergence.txt"), read("/maps/objects.csv"));
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load Convergence Maze resources", e);
        }
    }

    private static List<String> read(String resource) throws IOException {
        InputStream stream = Maze.class.getResourceAsStream(resource);
        if (stream == null) throw new IOException("Missing resource " + resource);
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            return reader.lines().toList();
        }
    }

    private int index(int row, int col) { return row * getCols() + col; }
    public int getRows() { return grid.length; }
    public int getCols() { return grid[0].length; }

    /** Shared centre floor is stored as '+' but rendered as ordinary path. */
    public char tile(int row, int col) {
        if (row < 0 || col < 0 || row >= getRows() || col >= getCols()) return TileType.WALL;
        char value = grid[row][col];
        return value == '+' ? TileType.PATH : value;
    }

    public boolean isWall(int row, int col) { return tile(row, col) == TileType.WALL; }

    public int ownerAt(int row, int col) {
        if (isWall(row, col)) return -2;
        if (grid[row][col] == '+' || grid[row][col] == TileType.FINAL_PUZZLE) return SHARED;
        return col < getCols() / 2 ? 0 : 1;
    }

    public boolean isShared(int row, int col) { return ownerAt(row, col) == SHARED; }

    public boolean permits(int team, int row, int col) {
        int owner = ownerAt(row, col);
        return owner == team || owner == SHARED;
    }

    public MapObject objectAt(int row, int col) {
        if (row < 0 || col < 0 || row >= getRows() || col >= getCols()) return null;
        return objects.get(index(row, col));
    }

    public List<MapObject> objects() { return List.copyOf(identities.values()); }

    public MapObject object(int team, char type, int number) {
        return identities.values().stream()
                .filter(o -> o.team() == team && o.type() == type && o.number() == number)
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Unknown map object"));
    }

    public MapObject choiceAt(int row, int col) {
        return identities.values().stream().filter(object -> object.type() == TileType.CHOICE
                && object.row() == row && object.col() == col).findFirst().orElse(null);
    }

    public int[] spawn(int team) {
        MapObject start = object(team, team == 0 ? TileType.START_A : TileType.START_B, 0);
        return new int[]{start.row(), start.col()};
    }

    /** Mask the other route even when it is geometrically inside the 5 x 5 square. */
    public String viewAround(int team, int row, int col, int radius) {
        StringBuilder result = new StringBuilder();
        for (int r = row - radius; r <= row + radius; r++) {
            if (r > row - radius) result.append('/');
            for (int c = col - radius; c <= col + radius; c++) {
                MapObject object = objectAt(r, c);
                result.append(!permits(team, r, c) ? TileType.WALL
                        : object == null ? tile(r, c) : object.viewTile());
            }
        }
        return result.toString();
    }
}
