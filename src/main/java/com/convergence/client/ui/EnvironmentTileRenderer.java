package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.game.TileType;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Rectangle2D;

/** OWNER: Harshan. Paint only environment types already present in the authorised view. */
final class EnvironmentTileRenderer {
    private EnvironmentTileRenderer() {}

    // Object decorations share the same ground material as ordinary paths.

    static boolean sand(char tile) {
        char kind = TileType.kind(tile);
        return kind == TileType.PATH || kind == TileType.START_A
                || kind == TileType.START_B || kind == TileType.KEY
                || kind == TileType.CLUE || kind == TileType.CHOICE
                || kind == TileType.GATE || kind == TileType.OPEN_GATE || kind == TileType.FINAL_PUZZLE
                || kind == TileType.TRAP;
    }

    static boolean paint(Graphics2D graphics, char[][] view, int row, int col,
                         int worldRow, int worldCol, int size) {
        char kind = TileType.kind(view[row][col]);
        boolean wall = kind == TileType.WALL;
        if (!wall && kind != TileType.PATH
                && !sand(view[row][col])) return false;
        int x = col * size, y = row * size;
        Rectangle area = new Rectangle(x, y, size, size);
        Rectangle2D anchor = new Rectangle2D.Double(x - worldCol * (double) size,
                y - worldRow * (double) size, 4 * size, 4 * size);

        // Grass fills blocked cells visually; their authoritative wall meaning is unchanged.

        EnvironmentTextures.paint(graphics, wall ? EnvironmentTextures.Material.GRASS
                : EnvironmentTextures.Material.SAND, anchor, area);
        return true;
    }
}
