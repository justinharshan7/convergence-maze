package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.game.TileType;
import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;

/** Sparse buried bones and pumpkins in visible grass; never obstacles or hidden-map data. */
final class GardenDecorationRenderer {
    private static final BufferedImage[] ASSETS = load();

    private GardenDecorationRenderer() {}

    // Three equal transparent cells are cropped and cached once, outside the drawing loop.

    private static BufferedImage[] load() {
        try (var stream = GardenDecorationRenderer.class.getResourceAsStream(
                "/sprites/decorations/buried-garden-strip.png")) {
            if (stream == null) throw new IllegalStateException("Missing garden decorations");
            BufferedImage source = ImageIO.read(stream);
            if (source == null || !source.getColorModel().hasAlpha()
                    || source.getWidth() % 3 != 0) {
                throw new IllegalStateException("Garden strip needs three transparent equal cells");
            }
            BufferedImage[] assets = new BufferedImage[3];
            int width = source.getWidth() / 3;
            for (int cell = 0; cell < assets.length; cell++) {
                int left = width, top = source.getHeight(), right = -1, bottom = -1;
                for (int y = 0; y < source.getHeight(); y++) for (int x = 0; x < width; x++) {
                    if ((source.getRGB(cell * width + x, y) >>> 24) < 24) continue;
                    left = Math.min(left, x); right = Math.max(right, x);
                    top = Math.min(top, y); bottom = Math.max(bottom, y);
                }
                if (right < left) throw new IllegalStateException("Empty garden decoration");
                assets[cell] = source.getSubimage(cell * width + left, top,
                        right - left + 1, bottom - top + 1);
            }
            return assets;
        } catch (IOException error) {
            throw new IllegalStateException("Cannot load garden decorations", error);
        }
    }

    // Placement depends only on world coordinates, so camera movement never shuffles props.

    static int decorationAt(int row, int col) {
        long hash = (row * 73856093L) ^ (col * 19349663L);
        hash = (hash ^ (hash >>> 13)) * 1274126177L;
        int selection = (int) Math.floorMod(hash, 15);
        return selection < 3 ? selection : -1;
    }

    static void paint(Graphics2D graphics, char[][] view, int top, int left, int size) {
        Graphics2D props = (Graphics2D) graphics.create();
        try {
            props.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            for (int row = 0; row < view.length; row++) {
                for (int col = 0; col < view[row].length; col++) {
                    if (TileType.kind(view[row][col]) != TileType.WALL) continue;
                    int kind = decorationAt(top + row, left + col);
                    if (kind < 0) continue;
                    BufferedImage image = ASSETS[kind];
                    int width = (int) Math.round(size * (kind == 2 ? 0.45 : 0.56));
                    int height = width * image.getHeight() / image.getWidth();
                    int x = col * size + (size - width) / 2;
                    int y = row * size + (size - height) / 2;
                    props.drawImage(image, x, y, width, height, null);
                }
            }
        } finally {
            props.dispose();
        }
    }
}
