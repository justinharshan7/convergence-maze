package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;

/** Artwork is decoded once off Swing; gameplay sprites remain separate. */
public final class MenuAssets {
    public static final BufferedImage GARDEN = load("moonlit-background.png");
    static final BufferedImage INTRO = load("moonlit-intro.png");
    static final BufferedImage INSTRUCTIONS = load("how-to-play.png");
    static final BufferedImage VICTORY = load("wonders-azure-crimson.png");
    private static final BufferedImage AZURE_AMBER = load("wonders-azure-amber.png");
    private static final BufferedImage CRIMSON_AMBER = load("wonders-crimson-amber.png");
    static final BufferedImage[] PORTRAITS = {
            load("portrait-azure.png"), load("portrait-crimson.png"), load("portrait-amber.png")};

    private MenuAssets() {}

    /** Pair order is cosmetic; server avatar reservations remain authoritative. */
    static BufferedImage ending(int first, int second) {
        int low = Math.min(first, second), high = Math.max(first, second);
        if (low == 0 && high == 2) return AZURE_AMBER;
        if (low == 1 && high == 2) return CRIMSON_AMBER;
        return VICTORY;
    }

    private static BufferedImage load(String file) {
        try (var stream = MenuAssets.class.getResourceAsStream("/sprites/menu/" + file)) {
            if (stream == null) throw new IllegalStateException("Missing menu art: " + file);
            BufferedImage image = ImageIO.read(stream);
            if (image == null) throw new IllegalStateException("Invalid menu art: " + file);
            return image;
        } catch (IOException error) { throw new IllegalStateException("Cannot load " + file, error); }
    }
}
