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
 * OWNER: Member 1. Draws ONLY the 9 x 9 window around the player (fog of war).
 * The player is always in the middle. The teammate is drawn if inside the window.
 * TODO (Member 1): nicer tiles, numbered keys/gates, animations.
 */
public class MazePanel extends JPanel {
    private static final int TILE = 48;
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

    /** data = the 9 rows joined with '/'. */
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

    private Color colorOf(char t) {
        switch (t) {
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
            }
        }
        // teammate (only if inside my window)
        for (int[] m : mates.values()) {
            int dr = m[0] - myRow + RADIUS;
            int dc = m[1] - myCol + RADIUS;
            if (dr >= 0 && dr < SIZE && dc >= 0 && dc < SIZE) {
                g.setColor(teamColor.brighter());
                g.fillOval(dc * TILE + 10, dr * TILE + 10, TILE - 20, TILE - 20);
            }
        }
        // me, always in the middle
        g.setColor(teamColor);
        g.fillOval(RADIUS * TILE + 6, RADIUS * TILE + 6, TILE - 12, TILE - 12);
    }
}
