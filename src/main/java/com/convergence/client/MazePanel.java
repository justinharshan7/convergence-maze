package com.convergence.client;

import com.convergence.common.GameConfig;
import com.convergence.game.TileType;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * OWNER: Member 1. Draws ONLY the 5 x 5 window around the player (fog of war).
 * The player stays in the middle. The other player is drawn only when permitted by the server.
 * TODO (Member 1): progress counters and animations.
 */
public class MazePanel extends JPanel {
    private static final int TILE = 80;
    private static final int RADIUS = GameConfig.VIEW_RADIUS;
    private static final int SIZE = 2 * RADIUS + 1;

    private final char[][] view = new char[SIZE][SIZE];
    private int myRow, myCol;
    private Color teamColor = Color.BLUE;
    private final Map<Integer, int[]> mates = new ConcurrentHashMap<>();

    public MazePanel() {
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) view[r][c] = TileType.WALL;
        }
        setPreferredSize(new Dimension(SIZE * TILE, SIZE * TILE));
        setMinimumSize(getPreferredSize());

        // NEW: clicking the maze gives it the keyboard focus
        addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mousePressed(java.awt.event.MouseEvent e) {
                requestFocusInWindow();
            }
        });
    }

    public void setTeam(int team) {
        teamColor = team == 0 ? new Color(40, 110, 230) : new Color(220, 60, 60);
        repaint();
    }

    /** data = the 5 rows joined with '/'. */
    public void setView(int row, int col, String data) {
        myRow = row;
        myCol = col;
        String[] rows = data.split("/");
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                boolean ok = r < rows.length && c < rows[r].length();
                view[r][c] = ok ? rows[r].charAt(c) : TileType.WALL;
            }
        }
        repaint();
    }

    public void setTeammate(int id, int row, int col) {
        mates.put(id, new int[]{row, col});
        repaint();
    }

    public void clearPlayers() {
        mates.clear();
        repaint();
    }

    private Color colorOf(char t) {
        switch (TileType.kind(t)) {
            case TileType.WALL: return new Color(34, 100, 34);
            case TileType.KEY: return new Color(240, 190, 30);
            case TileType.GATE: return new Color(120, 150, 200);
            case TileType.TRAP: return new Color(200, 40, 40);
            case TileType.CLUE: return new Color(140, 70, 200);
            case TileType.CHOICE: return new Color(250, 235, 190);
            case TileType.FINAL_PUZZLE: return Color.BLACK;
            default: return new Color(232, 222, 190);
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                g.setColor(colorOf(view[r][c]));
                g.fillRect(c * TILE, r * TILE, TILE, TILE);
                char kind = TileType.kind(view[r][c]);
                int number = TileType.number(view[r][c]);
                if (number > 0) {
                    g.setColor(Color.BLACK);
                    String prefix = kind == TileType.KEY ? "K" : kind == TileType.GATE ? "G" : "C";
                    g.drawString(prefix + number, c * TILE + TILE / 2 - 8, r * TILE + TILE / 2 + 5);
                } else if (kind == TileType.TRAP || kind == TileType.CHOICE || kind == TileType.FINAL_PUZZLE) {
                    g.setColor(kind == TileType.FINAL_PUZZLE ? Color.WHITE : Color.BLACK);
                    g.drawString(String.valueOf(kind), c * TILE + TILE / 2 - 4, r * TILE + TILE / 2 + 5);
                }
            }
        }
        // Other player: server sends positions only in the shared centre.
        for (int[] m : mates.values()) {
            int dr = m[0] - myRow + RADIUS;
            int dc = m[1] - myCol + RADIUS;
            if (dr >= 0 && dr < SIZE && dc >= 0 && dc < SIZE) {
                g.setColor(teamColor.brighter());
                g.fillOval(dc * TILE + TILE / 5, dr * TILE + TILE / 5, TILE * 3 / 5, TILE * 3 / 5);
            }
        }
        // me, always in the middle
        g.setColor(teamColor);
        g.fillOval(RADIUS * TILE + TILE / 5, RADIUS * TILE + TILE / 5, TILE * 3 / 5, TILE * 3 / 5);
    }
}
