package com.convergence.client;

import com.convergence.common.GameConfig;
import com.convergence.game.TileType;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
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
    private final JarIndicator jar = new JarIndicator();

    public MazePanel() {
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) view[r][c] = TileType.WALL;
        }
        setPreferredSize(new Dimension(SIZE * TILE, SIZE * TILE));
        setMinimumSize(new Dimension(0, 0));

        // Clicking the maze gives it keyboard focus.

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

    public void setFinalProgress(int completed) {
        jar.setProgress(completed);
        repaint();
    }

    // Decorate only a visible floor beside F, without hiding either player's marker.

    private void paintFinalJar(Graphics2D graphics) {
        for (int row = 0; row < SIZE; row++) for (int col = 0; col < SIZE; col++) {
            if (view[row][col] != TileType.FINAL_PUZZLE) continue;
            for (int[] offset : new int[][]{{0, 1}, {0, -1}, {-1, 0}, {1, 0}}) {
                int r = row + offset[0], c = col + offset[1];
                if (r < 0 || r >= SIZE || c < 0 || c >= SIZE
                        || view[r][c] != TileType.PATH || r == RADIUS && c == RADIUS) continue;
                boolean occupied = mates.values().stream().anyMatch(position ->
                        position[0] == myRow + r - RADIUS && position[1] == myCol + c - RADIUS);
                if (occupied) continue;
                jar.paint(graphics, c * TILE, r * TILE, TILE);
                return;
            }
        }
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
        Insets insets = getInsets();
        int width = getWidth() - insets.left - insets.right;
        int height = getHeight() - insets.top - insets.bottom;
        int side = Math.min(width, height);
        if (side <= 0) return;

        // Keep drawing in tile coordinates so labels and markers scale together.
        Graphics2D grid = (Graphics2D) g.create();
        try {
            grid.translate(insets.left + (width - side) / 2.0,
                    insets.top + (height - side) / 2.0);
            double scale = side / (double) (SIZE * TILE);
            grid.scale(scale, scale);
            grid.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            paintGrid(grid);
        } finally {
            grid.dispose();
        }
    }

    private void drawLabel(Graphics2D g, String text, int row, int col) {
        FontMetrics metrics = g.getFontMetrics();
        g.drawString(text, col * TILE + (TILE - metrics.stringWidth(text)) / 2,
                row * TILE + (TILE - metrics.getHeight()) / 2 + metrics.getAscent());
    }

    private void paintGrid(Graphics2D g) {
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                g.setColor(colorOf(view[r][c]));
                g.fillRect(c * TILE, r * TILE, TILE, TILE);
                char kind = TileType.kind(view[r][c]);
                int number = TileType.number(view[r][c]);
                if (number > 0) {
                    g.setColor(Color.BLACK);
                    String prefix = kind == TileType.KEY ? "K" : kind == TileType.GATE ? "G" : "C";
                    drawLabel(g, prefix + number, r, c);
                } else if (kind == TileType.TRAP || kind == TileType.CHOICE || kind == TileType.FINAL_PUZZLE) {
                    g.setColor(kind == TileType.FINAL_PUZZLE ? Color.WHITE : Color.BLACK);
                    drawLabel(g, String.valueOf(kind), r, c);
                }
            }
        }

        paintFinalJar(g);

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
