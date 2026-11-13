package com.convergence.game;

/** OWNER: Member 1. Characters used in the map data. */
public class TileType {
    public static final char WALL = '#';
    public static final char PATH = '.';
    public static final char START_A = 'A';
    public static final char START_B = 'B';
    public static final char KEY = 'K';
    public static final char GATE = 'G';
    public static final char OPEN_GATE = 'O';
    public static final char TRAP = 'T';
    public static final char CLUE = '?';
    public static final char CHOICE = 'H';
    public static final char FINAL_PUZZLE = 'F';

    /** VIEW encoding: 1-9 = keys, a-c = closed gates, d-f = clues, j-l = open gates. Metadata stays server-side. */
    public static char kind(char tile) {
        if (tile >= '1' && tile <= '9') return KEY;
        if (tile >= 'a' && tile <= 'c') return GATE;
        if (tile >= 'j' && tile <= 'l') return OPEN_GATE;
        if (tile >= 'd' && tile <= 'f') return CLUE;
        return tile;
    }

    public static int number(char tile) {
        if (tile >= '1' && tile <= '9') return tile - '0';
        if (tile >= 'a' && tile <= 'c') return tile - 'a' + 1;
        if (tile >= 'j' && tile <= 'l') return tile - 'j' + 1;
        if (tile >= 'd' && tile <= 'f') return tile - 'd' + 1;
        return 0;
    }
}
