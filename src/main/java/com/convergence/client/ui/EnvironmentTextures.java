package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.TexturePaint;
import java.awt.RenderingHints;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;

/** OWNER: Harshan. Cached standalone material images; no map or gameplay knowledge. */
final class EnvironmentTextures {
    enum Material {
        GRASS("deep-green-grass.png"), SAND("dark-stone-path.png"),
        SIDE_BRICK("side-bricks.png"), MAZE_WALL("maze-wall.png"),
        CHARCOAL_STONE("charcoal-stone.png");

        final BufferedImage image;

        Material(String filename) { image = load(filename); }
    }

    private EnvironmentTextures() {}

    private static BufferedImage load(String filename) {
        String path = "/textures/environment/" + filename;
        try (var stream = EnvironmentTextures.class.getResourceAsStream(path)) {
            if (stream == null) throw new IllegalStateException("Missing environment texture: " + path);
            BufferedImage image = ImageIO.read(stream);
            if (image == null) throw new IllegalStateException("Invalid environment texture: " + path);
            return image;
        } catch (IOException error) {
            throw new IllegalStateException("Cannot read environment texture: " + path, error);
        }
    }

    // Fixed anchors make every sample stable across repaints, resizing and camera movement.

    static void paint(Graphics2D graphics, Material material, Rectangle2D anchor, Shape area) {
        Graphics2D texture = (Graphics2D) graphics.create();
        try {
            texture.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            texture.setPaint(new TexturePaint(material.image, anchor));
            texture.fill(area);
        } finally {
            texture.dispose();
        }
    }
}
