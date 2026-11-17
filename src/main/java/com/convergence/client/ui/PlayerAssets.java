package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;

/** OWNER: Harshan. Cached transparent idle sprites; padding is measured once for foot alignment. */
final class PlayerAssets {
    record Sprite(BufferedImage image, int left, int top, int width, int height) {}
    private static final Sprite[] PLAYERS = {load("player-a-blue.png"), load("player-b-crimson.png"),
            load("player-girl-gold-directions.png", 0)};

    private static final Sprite[][] DIRECTIONS = {
        loadDirections("player-a-directions.png"), loadDirections("player-b-directions.png"),
        loadDirections("player-girl-gold-directions.png")
    };

    private PlayerAssets() {}

    static Sprite forAvatar(int avatar, PlayerFacing facing) { return forTeam(avatar, facing); }

    static Sprite forTeam(int team, PlayerFacing facing) {
        if (team < 0 || team >= DIRECTIONS.length) throw new IllegalArgumentException("Unknown route");
        return DIRECTIONS[team][facing.cell];
    }

    private static Sprite[] loadDirections(String filename) {
        Sprite[] sprites = new Sprite[4];
        for (int cell = 0; cell < sprites.length; cell++) sprites[cell] = load(filename, cell);
        return sprites;
    }

    static Sprite forTeam(int team) {
        if (team < 0 || team >= PLAYERS.length) throw new IllegalArgumentException("Unknown route");
        return PLAYERS[team];
    }

    private static Sprite load(String filename) {
        return load(filename, -1);
    }

    private static Sprite load(String filename, int cell) {
        String path = "/sprites/players/" + filename;
        try (var stream = PlayerAssets.class.getResourceAsStream(path)) {
            if (stream == null) throw new IllegalStateException("Missing player sprite: " + path);
            BufferedImage image = ImageIO.read(stream);
            if (image == null || !image.getColorModel().hasAlpha()) {
                throw new IllegalStateException("Player sprite must be transparent PNG: " + path);
            }
            if (cell >= 0) {
                if (image.getWidth() % 4 != 0) {
                    throw new IllegalStateException("Directional strip requires four equal cells: " + path);
                }
                int width = image.getWidth() / 4;
                image = image.getSubimage(cell * width, 0, width, image.getHeight());
            }
            int left = image.getWidth(), top = image.getHeight(), right = -1, bottom = -1;
            for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
                if ((image.getRGB(x, y) >>> 24) <= 16) continue;
                left = Math.min(left, x); top = Math.min(top, y);
                right = Math.max(right, x); bottom = Math.max(bottom, y);
            }
            if (right < left) throw new IllegalStateException("Empty player sprite: " + path);
            BufferedImage prepared = prepare(image, left, top, right - left + 1, bottom - top + 1);
            return new Sprite(prepared, 0, 0, prepared.getWidth(), prepared.getHeight());
        } catch (IOException error) {
            throw new IllegalStateException("Cannot load player sprite: " + path, error);
        }
    }

    // Prefilter large transparent artwork once, avoiding noisy edges when reduced to tile size.

    static BufferedImage prepare(BufferedImage source, int left, int top, int width, int height) {
        BufferedImage current = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D graphics = current.createGraphics();
        graphics.drawImage(source, 0, 0, width, height, left, top, left + width, top + height, null);
        graphics.dispose();
        while (current.getHeight() > 192) {
            int nextHeight = Math.max(192, current.getHeight() / 2);
            int nextWidth = Math.max(1, (int) Math.round(
                    current.getWidth() * nextHeight / (double) current.getHeight()));
            BufferedImage next = new BufferedImage(nextWidth, nextHeight, BufferedImage.TYPE_INT_ARGB_PRE);
            graphics = next.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.drawImage(current, 0, 0, nextWidth, nextHeight, null);
            graphics.dispose();
            current = next;
        }
        return CharacterLighting.prepare(current);
    }
}
