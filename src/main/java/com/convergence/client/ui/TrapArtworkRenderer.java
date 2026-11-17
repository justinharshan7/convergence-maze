package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;

/** Cosmetic pit artwork; server trap collision and penalties remain unchanged. */
final class TrapArtworkRenderer {
    private static final BufferedImage IMAGE = load();

    private TrapArtworkRenderer() {}

    // Decode once; transparent padding leaves a visible strip of path around the pit.

    private static BufferedImage load() {
        try (var stream = TrapArtworkRenderer.class.getResourceAsStream(
                "/sprites/items/stone-spike-trap.png")) {
            if (stream == null) throw new IllegalStateException("Missing trap artwork");
            BufferedImage image = ImageIO.read(stream);
            if (image == null || !image.getColorModel().hasAlpha()) {
                throw new IllegalStateException("Trap artwork requires transparency");
            }
            return image;
        } catch (IOException error) {
            throw new IllegalStateException("Cannot read trap artwork", error);
        }
    }

    static void paint(Graphics2D graphics, double x, double y, double size) {
        Graphics2D trap = (Graphics2D) graphics.create();
        try {
            trap.clip(new Rectangle2D.Double(x, y, size, size));
            trap.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            trap.drawImage(IMAGE, (int) Math.round(x), (int) Math.round(y),
                    (int) Math.round(size), (int) Math.round(size), null);
        } finally {
            trap.dispose();
        }
    }
}
