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
import java.awt.geom.Rectangle2D;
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
    private int myTeam;
    private boolean hasView;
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
        myTeam = team;
        repaint();
    }

    /** data = the 5 rows joined with '/'. */
    public void setView(int row, int col, String data) {
        myRow = row;
        myCol = col;
        hasView = true;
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

        Rectangle2D square = new Rectangle2D.Double(insets.left + (width - side) / 2.0,
                insets.top + (height - side) / 2.0, side, side);
        MasonryBackgroundPainter.paint((Graphics2D) g, getWidth(), getHeight(), square);
        int frameEdges = ViewportFrameShadow.visibleEdges(getWidth(), getHeight(), square);

        // Keep drawing in tile coordinates so labels and markers scale together.
        Graphics2D grid = (Graphics2D) g.create();
        try {
            grid.translate(insets.left + (width - side) / 2.0,
                    insets.top + (height - side) / 2.0);
            double scale = side / (double) (SIZE * TILE);
            grid.scale(scale, scale);
            grid.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            paintGrid(grid, frameEdges);
        } finally {
            grid.dispose();
        }
    }

    private void drawLabel(Graphics2D g, String text, int row, int col) {
        FontMetrics metrics = g.getFontMetrics();
        g.drawString(text, col * TILE + (TILE - metrics.stringWidth(text)) / 2,
                row * TILE + (TILE - metrics.getHeight()) / 2 + metrics.getAscent());
    }

    private String labelFor(char tile) {
        char kind = TileType.kind(tile);
        int number = TileType.number(tile);
        if (number > 0) {
            String prefix = kind == TileType.KEY ? "K" : kind == TileType.GATE ? "G" : "C";
            return prefix + number;
        }
        return kind == TileType.TRAP || kind == TileType.CHOICE || kind == TileType.FINAL_PUZZLE
                ? String.valueOf(kind) : null;
    }

    private boolean playerOnTile(int row, int col) {
        if (!hasView || TileType.kind(view[row][col]) == TileType.WALL) return false;
        if (row == RADIUS && col == RADIUS) return true;
        return mates.values().stream().anyMatch(position -> position[0] == myRow + row - RADIUS
                && position[1] == myCol + col - RADIUS);
    }

    // Occupied object labels move to a small top badge rather than hiding behind the sprite.

    private void paintOccupiedLabel(Graphics2D graphics, String label, int row, int col) {
        FontMetrics metrics = graphics.getFontMetrics();
        int x = col * TILE + 3, y = row * TILE + 2;
        graphics.setColor(new Color(248, 232, 197, 240));
        graphics.fillRoundRect(x, y, metrics.stringWidth(label) + 6, metrics.getHeight() + 2, 4, 4);
        graphics.setColor(Color.BLACK);
        graphics.drawString(label, x + 3, y + 1 + metrics.getAscent());
    }

    private void paintGrid(Graphics2D g, int frameEdges) {
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                boolean environment = EnvironmentTileRenderer.paint(g, view, r, c,
                        myRow + r - RADIUS, myCol + c - RADIUS, TILE);
                if (!environment) {
                    g.setColor(colorOf(view[r][c]));
                    g.fillRect(c * TILE, r * TILE, TILE, TILE);
                }
            }
        }

        GrassPathEdgeRenderer.paint(g, view, myRow - RADIUS, myCol - RADIUS, TILE);
        StoneEdgingRenderer.paint(g, view, myRow - RADIUS, myCol - RADIUS, TILE);
        ViewportFrameShadow.paint(g, SIZE * TILE, TILE, frameEdges);
        for (int row = 0; row < SIZE; row++) for (int col = 0; col < SIZE; col++) {
            String label = labelFor(view[row][col]);
            if (label != null && !playerOnTile(row, col)) {
                g.setColor(TileType.kind(view[row][col]) == TileType.FINAL_PUZZLE
                        ? Color.WHITE : Color.BLACK);
                drawLabel(g, label, row, col);
            }
        }
        paintFinalJar(g);

        // Only server-supplied positions are drawn; the two-player contract identifies the other route.

        boolean sharedTile = false;
        for (int[] m : mates.values()) {
            int dr = m[0] - myRow + RADIUS;
            int dc = m[1] - myCol + RADIUS;
            if (hasView && dr >= 0 && dr < SIZE && dc >= 0 && dc < SIZE
                    && TileType.kind(view[dr][dc]) != TileType.WALL) {
                boolean overlap = dr == RADIUS && dc == RADIUS;
                sharedTile |= overlap;
                int otherTeam = 1 - myTeam;
                PlayerSpriteRenderer.paint(g, otherTeam, dc * TILE, dr * TILE, TILE,
                        overlap ? (otherTeam == 0 ? -1 : 1) : 0);
            }
        }
        if (hasView && TileType.kind(view[RADIUS][RADIUS]) != TileType.WALL) {
            PlayerSpriteRenderer.paint(g, myTeam, RADIUS * TILE, RADIUS * TILE, TILE,
                    sharedTile ? (myTeam == 0 ? -1 : 1) : 0);
        }
        for (int row = 0; row < SIZE; row++) for (int col = 0; col < SIZE; col++) {
            String label = labelFor(view[row][col]);
            if (label != null && playerOnTile(row, col)) paintOccupiedLabel(g, label, row, col);
        }
    }
}
