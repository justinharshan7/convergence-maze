package com.convergence.game;

/** OWNER: Member 1. Player data. team: 0 = Team A, 1 = Team B. */
public class Player {
    public final int id;
    public final String name;
    public final int team;
    public int row, col;

    public Player(int id, String name, int team, int row, int col) {
        this.id = id;
        this.name = name;
        this.team = team;
        this.row = row;
        this.col = col;
    }
}
