package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;

/** Cached two-frame cycles; rows alternate legs and columns select direction. */
final class PlayerWalkAssets {
    private static final PlayerAssets.Sprite[][][] AVATARS = {
        load(0, "player-a-walk.png"), load(1, "player-b-walk.png"),
        load(2, "player-girl-gold-walk.png")
    };

    private PlayerWalkAssets() {}

    static PlayerAssets.Sprite forAvatar(int avatar, PlayerFacing facing, int frame) {
        if (avatar < 0 || avatar >= AVATARS.length || frame < 0 || frame > 1) {
            throw new IllegalArgumentException("Unknown walking avatar/frame");
        }
        return AVATARS[avatar][facing.cell][frame];
    }

    // Fractional grid boundaries also support generated sheets with odd pixel dimensions.

    private static PlayerAssets.Sprite[][] load(int avatar, String filename) {
        String path = "/sprites/players/" + filename;
        try (var stream = PlayerWalkAssets.class.getResourceAsStream(path)) {
            if (stream == null) throw new IllegalStateException("Missing walk sheet: " + path);
            BufferedImage image = ImageIO.read(stream);
            if (image == null || !image.getColorModel().hasAlpha()) {
                throw new IllegalStateException("Walk sheet requires transparency: " + path);
            }
            var frames = new PlayerAssets.Sprite[4][2];
            for (int col = 0; col < 4; col++) for (int row = 0; row < 2; row++) {
                int x = col * image.getWidth() / 4, y = row * image.getHeight() / 2;
                int right = (col + 1) * image.getWidth() / 4;
                int bottom = (row + 1) * image.getHeight() / 2;
                int left = right, top = bottom, maxX = -1, maxY = -1;
                for (int sy = y; sy < bottom; sy++) for (int sx = x; sx < right; sx++) {
                    if ((image.getRGB(sx, sy) >>> 24) <= 24) continue;
                    left = Math.min(left, sx); top = Math.min(top, sy);
                    maxX = Math.max(maxX, sx); maxY = Math.max(maxY, sy);
                }
                if (maxX < left) throw new IllegalStateException("Empty walk frame: " + path);
                BufferedImage prepared = PlayerAssets.prepare(image, left, top,
                        maxX - left + 1, maxY - top + 1);
                CharacterLighting.matchIdle(prepared,
                        PlayerAssets.forAvatar(avatar, PlayerFacing.values()[col]).image());
                frames[col][row] = new PlayerAssets.Sprite(prepared, 0, 0,
                        prepared.getWidth(), prepared.getHeight());
            }
            return frames;
        } catch (IOException error) {
            throw new IllegalStateException("Cannot read walk sheet: " + path, error);
        }
    }
}
