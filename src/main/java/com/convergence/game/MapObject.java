package com.convergence.game;

/** OWNER: Harshan. Immutable server-side identity; numbers repeat only on the other route. */
public record MapObject(int team, char type, int number, int row, int col) {
    public String id() {
        String route = team < 0 ? "SHARED" : team == 0 ? "A" : "B";
        String kind = switch (type) {
            case TileType.KEY -> "KEY";
            case TileType.GATE -> "GATE";
            case TileType.CLUE -> "CLUE";
            case TileType.CHOICE -> "CHOICE";
            case TileType.TRAP -> "TRAP";
            case TileType.START_A, TileType.START_B -> "START";
            case TileType.FINAL_PUZZLE -> "FINAL";
            default -> throw new IllegalStateException("Unknown object type");
        };
        return route + "-" + kind + "-" + number;
    }

    /** Only the tile's public identity is sent; future answers remain on the server. */
    public char viewTile() {
        return switch (type) {
            case TileType.KEY -> (char) ('0' + number);
            case TileType.GATE -> (char) ('a' + number - 1);
            case TileType.CLUE -> (char) ('d' + number - 1);
            default -> type;
        };
    }
}
