package com.convergence.client.ui;

import com.convergence.client.networking.*;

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
            light.setPaint(new GradientPaint(0, 0, new Color(255, 221, 159, 22),
                    image.getWidth(), image.getHeight(), new Color(5, 12, 20, 74)));
            light.fillRect(0, 0, image.getWidth(), image.getHeight());

            // A soft black side shade adds volume without changing transparent sprite edges.

            light.setPaint(new GradientPaint(image.getWidth() * 0.3f, 0,
                    new Color(0, 0, 0, 0), image.getWidth(), image.getHeight() * 0.8f,
                    new Color(0, 0, 0, 76)));
            light.fillRect(0, 0, image.getWidth(), image.getHeight());
        } finally {
            light.dispose();
        }
        return image;
    }

    // Generated walking poses have different exposure. Match each direction to its cached idle pose.
    // Luminance mapping preserves hue and alpha; no shading work runs during painting.

    static BufferedImage matchIdle(BufferedImage moving, BufferedImage idle) {
        int[] source = tones(moving), target = tones(idle);
        double[] from = {0, source[0], source[1], source[2], 255};
        double[] to = {0, target[0], target[1], target[2], 255};
        for (int y = 0; y < moving.getHeight(); y++) for (int x = 0; x < moving.getWidth(); x++) {
            int pixel = moving.getRGB(x, y), alpha = pixel >>> 24;
            if (alpha == 0) continue;
            int red = (pixel >>> 16) & 255, green = (pixel >>> 8) & 255, blue = pixel & 255;
            double luminance = .2126 * red + .7152 * green + .0722 * blue;
            int segment = 0;
            while (segment < 3 && luminance > from[segment + 1]) segment++;
            double span = Math.max(1, from[segment + 1] - from[segment]);
            double amount = Math.max(0, Math.min(1, (luminance - from[segment]) / span));
            double mapped = to[segment] + amount * (to[segment + 1] - to[segment]);
            double gain = luminance < .01 ? 0 : mapped / luminance;
            int r = Math.min(255, (int) Math.round(red * gain));
            int g = Math.min(255, (int) Math.round(green * gain));
            int b = Math.min(255, (int) Math.round(blue * gain));
            moving.setRGB(x, y, alpha << 24 | r << 16 | g << 8 | b);
        }
        return moving;
    }

    static int[] tones(BufferedImage image) {
        int[] histogram = new int[256]; int count = 0;
        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
            int pixel = image.getRGB(x, y);
            if ((pixel >>> 24) < 160) continue;
            int level = (int) Math.round(.2126 * ((pixel >>> 16) & 255)
                    + .7152 * ((pixel >>> 8) & 255) + .0722 * (pixel & 255));
            histogram[level]++; count++;
        }
        int[] result = new int[3]; double[] fractions = {.10, .50, .90};
        for (int i = 0; i < result.length; i++) {
            int sum = 0, threshold = Math.max(1, (int) Math.ceil(count * fractions[i]));
            for (int level = 0; level < histogram.length; level++) {
                sum += histogram[level];
                if (sum >= threshold) { result[i] = level; break; }
            }
        }
        return result;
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
