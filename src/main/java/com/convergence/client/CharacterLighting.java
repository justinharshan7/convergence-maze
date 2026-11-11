package com.convergence.client;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

/** Gentle warm top light and cool lower shading, cached with each directional sprite. */
final class CharacterLighting {
    private CharacterLighting() {}

    // Shade only existing sprite pixels; transparent margins remain transparent.

    static BufferedImage prepare(BufferedImage image) {
        Graphics2D light = image.createGraphics();
        try {
            light.setComposite(AlphaComposite.SrcAtop);
            light.setPaint(new GradientPaint(0, 0, new Color(255, 221, 159, 30),
                    image.getWidth(), image.getHeight(), new Color(5, 12, 20, 64)));
            light.fillRect(0, 0, image.getWidth(), image.getHeight());

            // A soft black side shade adds volume without changing transparent sprite edges.

            light.setPaint(new GradientPaint(image.getWidth() * 0.3f, 0,
                    new Color(0, 0, 0, 0), image.getWidth(), image.getHeight() * 0.8f,
                    new Color(0, 0, 0, 65)));
            light.fillRect(0, 0, image.getWidth(), image.getHeight());
        } finally {
            light.dispose();
        }
        return image;
    }

    // A broad soft cast shadow complements the tight contact shadow beneath the boots.

    static void paintCastShadow(Graphics2D graphics, Rectangle2D target) {
        Graphics2D shadow = (Graphics2D) graphics.create();
        try {
            shadow.translate(target.getCenterX() + target.getWidth() * 0.30,
                    target.getMaxY() + target.getHeight() * 0.025);
            shadow.rotate(-0.20);
            shadow.scale(1, 0.38);
            float radius = (float) (target.getWidth() * 0.88);
            shadow.setPaint(new RadialGradientPaint(0, 0, radius,
                    new float[]{0, 0.4f, 1}, new Color[]{new Color(3, 6, 9, 115),
                    new Color(3, 6, 9, 58), new Color(6, 10, 12, 0)}));
            shadow.fill(new Ellipse2D.Double(-radius, -radius, radius * 2, radius * 2));
        } finally {
            shadow.dispose();
        }
    }
}
