package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;

/** UI artwork is decoded and reduced once, never each time a question opens. */
final class WizardAssets {
    static final BufferedImage PORTRAIT = load("wizard-riddle-keeper.png", 640);
    static final BufferedImage PLEASED = load("wizard-correct.png", 640);
    static final BufferedImage STERN = load("wizard-wrong.png", 640);
    static final BufferedImage FRONT = load("wizard-front.png", 640);
    static final BufferedImage VICTORY = load("wizard-victory.png", 640);
    static final BufferedImage SCROLL = load("parchment-scroll.png", 640);

    private WizardAssets() {}

    private static BufferedImage load(String filename, int maxWidth) {
        try (var stream = WizardAssets.class.getResourceAsStream("/sprites/ui/" + filename)) {
            if (stream == null) throw new IllegalStateException("Missing wizard UI asset: " + filename);
            BufferedImage source = ImageIO.read(stream);
            if (source == null || !source.getColorModel().hasAlpha()) {
                throw new IllegalStateException("Wizard UI requires transparent artwork");
            }
            int width = Math.min(maxWidth, source.getWidth());
            int height = width * source.getHeight() / source.getWidth();
            BufferedImage cached = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g = cached.createGraphics();
            try {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.drawImage(source, 0, 0, width, height, null);
            } finally {
                g.dispose();
            }
            return cached;
        } catch (IOException error) {
            throw new IllegalStateException("Cannot load wizard UI artwork", error);
        }
    }
}
