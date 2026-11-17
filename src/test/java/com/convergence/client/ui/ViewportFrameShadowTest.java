package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import static org.junit.Assert.*;

public class ViewportFrameShadowTest {
    private BufferedImage frame(int edges) {
        BufferedImage image = new BufferedImage(400, 400, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        ViewportFrameShadow.paint(graphics, 400, 80, edges);
        graphics.dispose();
        return image;
    }

    @Test public void layoutMarginsSelectOnlyExposedBrickBoundaries() {
        assertEquals(ViewportFrameShadow.LEFT | ViewportFrameShadow.RIGHT,
                ViewportFrameShadow.visibleEdges(900, 400, new Rectangle2D.Double(250, 0, 400, 400)));
        assertEquals(ViewportFrameShadow.TOP | ViewportFrameShadow.BOTTOM,
                ViewportFrameShadow.visibleEdges(400, 900, new Rectangle2D.Double(0, 250, 400, 400)));
        assertEquals(0, ViewportFrameShadow.visibleEdges(400, 400,
                new Rectangle2D.Double(0, 0, 400, 400)));
    }

    @Test public void narrowFrameFadesInwardWithoutInternalTileBorders() {
        BufferedImage image = frame(ViewportFrameShadow.LEFT | ViewportFrameShadow.RIGHT);
        int previous = 255;
        for (int x = 0; x < 8; x++) {
            int alpha = image.getRGB(x, 200) >>> 24;
            assertTrue(alpha <= previous); assertTrue(alpha <= 26); previous = alpha;
        }
        assertTrue((image.getRGB(0, 200) >>> 24) > 0);
        assertEquals(0, image.getRGB(8, 200));
        assertEquals(0, image.getRGB(200, 0));
        assertEquals(0, image.getRGB(80, 200));
        assertEquals(0, image.getRGB(200, 200));
        assertTrue((image.getRGB(399, 200) >>> 24) > 0);
    }

    @Test public void frameCornersUseMaximumOpacityAndSquareLayoutHasNoEffect() {
        BufferedImage left = frame(ViewportFrameShadow.LEFT);
        BufferedImage corner = frame(ViewportFrameShadow.LEFT | ViewportFrameShadow.TOP);
        assertEquals(left.getRGB(0, 200) >>> 24, corner.getRGB(0, 0) >>> 24);
        BufferedImage none = frame(0);
        for (int pixel : none.getRGB(0, 0, 400, 400, null, 0, 400)) assertEquals(0, pixel);
    }
}
