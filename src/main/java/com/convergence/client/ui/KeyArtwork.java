package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Color;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.IOException;

/** Cached antique key artwork; its footprint is about 10% smaller than the earlier icon. */
final class KeyArtwork {
    private static final BufferedImage IMAGE = load();
    private static final int WIDTH = 45;

    private KeyArtwork() {}

    // Keep loading and alpha-padding measurements out of the repaint loop.

    private static BufferedImage load() {
        try (var stream = KeyArtwork.class.getResourceAsStream(
                "/sprites/items/antique-golden-key.png")) {
            if (stream == null) throw new IllegalStateException("Missing antique key artwork");
            BufferedImage source = ImageIO.read(stream);
            if (source == null || !source.getColorModel().hasAlpha()) {
                throw new IllegalStateException("Antique key requires a transparent PNG");
            }
            int left = source.getWidth(), top = source.getHeight(), right = -1, bottom = -1;
            for (int y = 0; y < source.getHeight(); y++) {
                for (int x = 0; x < source.getWidth(); x++) {
                    if ((source.getRGB(x, y) >>> 24) <= 16) continue;
                    left = Math.min(left, x); top = Math.min(top, y);
                    right = Math.max(right, x); bottom = Math.max(bottom, y);
                }
            }
            if (right < left) throw new IllegalStateException("Empty antique key artwork");
            return source.getSubimage(left, top, right - left + 1, bottom - top + 1);
        } catch (IOException error) {
            throw new IllegalStateException("Cannot load antique key artwork", error);
        }
    }

    // A flattened radial shadow grounds only the floor key; floating keys stay shadow-free.

    static void paint(Graphics2D graphics, boolean grounded) {
        Graphics2D key = (Graphics2D) graphics.create();
        try {
            if (grounded) {
                Graphics2D shadow = (Graphics2D) key.create();
                try {
                    shadow.translate(44, 62);
                    shadow.scale(1, 0.28);
                    shadow.setPaint(new RadialGradientPaint(0, 0, 19,
                            new float[]{0, 0.45f, 1}, new Color[]{
                            new Color(3, 6, 9, 155), new Color(3, 6, 9, 80),
                            new Color(3, 6, 9, 0)}));
                    shadow.fill(new Ellipse2D.Double(-19, -19, 38, 38));
                } finally {
                    shadow.dispose();
                }
            }
            key.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            int height = (int) Math.round(WIDTH * IMAGE.getHeight() / (double) IMAGE.getWidth());
            key.drawImage(IMAGE, 40 - WIDTH / 2, 38 - height / 2, WIDTH, height, null);
        } finally {
            key.dispose();
        }
    }
}
