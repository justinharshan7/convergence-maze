package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;

/** Decode premium centre artwork once; animation reuses these cached layers. */
final class FinaleAssets {
    static final BufferedImage FRAME = load("gold-frame-walls.png", 1400);
    static final BufferedImage DOORS = load("gold-door-leaves.png", 800);
    static final BufferedImage ELIXIR = load("slender-elixir.png", 700);
    static final BufferedImage FENCES = load("vine-fences.png", 1400);
    private FinaleAssets() { }

    private static BufferedImage load(String file, int limit) {
        try (var stream = FinaleAssets.class.getResourceAsStream("/sprites/finale/" + file)) {
            if (stream == null) throw new IllegalStateException("Missing finale art: " + file);
            BufferedImage source = ImageIO.read(stream);
            if (source == null || !source.getColorModel().hasAlpha()) {
                throw new IllegalStateException("Finale artwork needs transparency");
            }
            double scale = Math.min(1, limit / (double) source.getWidth());
            BufferedImage cached = new BufferedImage((int) (source.getWidth() * scale),
                    (int) (source.getHeight() * scale), BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g = cached.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(source, 0, 0, cached.getWidth(), cached.getHeight(), null); g.dispose();
            return cached;
        } catch (java.io.IOException e) { throw new IllegalStateException("Cannot load finale artwork", e); }
    }
}
