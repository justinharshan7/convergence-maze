package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import static org.junit.Assert.*;

public class PlayerGroundShadowTest {
    private BufferedImage shadow(Rectangle2D target, int size) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        var transform = graphics.getTransform();
        PlayerSpriteRenderer.paintGroundShadow(graphics, target);
        assertEquals(transform, graphics.getTransform());
        graphics.dispose();
        return image;
    }

    @Test public void contactIsSoftCharcoalWithASmoothOutwardFade() {
        Rectangle2D target = PlayerSpriteRenderer.bounds(0, 0, 0, 160, 0);
        BufferedImage image = shadow(target, 160);
        int x = (int) (target.getCenterX() + target.getWidth() * 0.035);
        int y = (int) (target.getMaxY() + target.getHeight() * 0.012);
        int previous = 255;
        assertTrue((image.getRGB(x, y) >>> 24) > 50);
        for (int col = x; col < 160; col++) {
            int alpha = image.getRGB(col, y) >>> 24;
            assertTrue("Fade has no opaque disk or hard ring", alpha <= previous && alpha <= 145);
            previous = alpha;
        }
        assertEquals(0, previous);
        int pixel = image.getRGB(x, y);
        assertTrue((pixel & 255) > ((pixel >>> 16) & 255));
        assertTrue((image.getRGB((int) target.getCenterX(), (int) target.getMaxY()) >>> 24) > 35);
    }

    @Test public void flattenedOvalTracksFeetAndScalesForBothSharedTileSlots() {
        for (int team : new int[]{0, 1}) for (int slot : new int[]{-1, 0, 1}) {
            for (int size : new int[]{80, 160}) {
                Rectangle2D target = PlayerSpriteRenderer.bounds(team, 0, 0, size, slot);
                BufferedImage image = shadow(target, size);
                int minX = size, minY = size, maxX = -1, maxY = -1;
                double weight = 0, weightedX = 0, weightedY = 0;
                for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
                    int alpha = image.getRGB(x, y) >>> 24;
                    if (alpha == 0) continue;
                    minX = Math.min(minX, x); maxX = Math.max(maxX, x);
                    minY = Math.min(minY, y); maxY = Math.max(maxY, y);
                    weight += alpha; weightedX += (x + 0.5) * alpha;
                    weightedY += (y + 0.5) * alpha;
                }
                assertTrue("Flattened footprint", maxY - minY < (maxX - minX) * 0.25);
                assertTrue("Feet intersect the oval", minY < target.getMaxY()
                        && maxY > target.getMaxY());
                assertTrue("Small right offset", weightedX / weight > target.getCenterX()
                        && weightedX / weight < target.getCenterX() + size * 0.025);
                assertTrue("Small downward offset", weightedY / weight > target.getMaxY()
                        && weightedY / weight < target.getMaxY() + size * 0.025);
                assertTrue(minX >= 0 && maxX < size && minY >= 0 && maxY < size);
                assertEquals(target.getWidth(), maxX - minX, size * 0.05);
            }
        }
    }
}
