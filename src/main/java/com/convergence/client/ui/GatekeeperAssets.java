package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;

/** One cached transparent portrait; no image work on each repaint. */
final class GatekeeperAssets {
    static final BufferedImage PORTRAIT = load();
    private GatekeeperAssets() {}
    private static BufferedImage load() {
        try (var input = GatekeeperAssets.class.getResourceAsStream("/sprites/gatekeeper/goblin.png")) {
            if (input == null) throw new IllegalStateException("Missing gatekeeper portrait");
            BufferedImage image = ImageIO.read(input);
            if (image == null) throw new IllegalStateException("Invalid gatekeeper portrait");
            return image;
        } catch (java.io.IOException error) { throw new IllegalStateException(error); }
    }
}
