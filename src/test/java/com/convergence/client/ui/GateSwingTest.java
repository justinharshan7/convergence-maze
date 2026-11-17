package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import static org.junit.Assert.*;

public class GateSwingTest {
    @Test public void bothHingesStayFixedAndLeavesSwingInDepth() {
        double depthX = Math.tan(Math.toRadians(75));
        double depthY = 1 / (Math.cos(Math.toRadians(75)) * 0.324);
        for (int side : new int[]{-1, 1}) {
            int hinge = side < 0 ? 17 : 63;
            for (double progress : new double[]{0, 0.25, 0.5, 1}) {
                var transform = GateArtworkRenderer.leafTransform(side, progress, depthX, depthY);
                Point2D fixed = transform.transform(new Point2D.Double(hinge, 68), null);
                assertEquals(hinge, fixed.getX(), 0.00001);
                assertEquals(68, fixed.getY(), 0.00001);
            }
            var opened = GateArtworkRenderer.leafTransform(side, 1, depthX, depthY);
            Point2D tip = opened.transform(new Point2D.Double(40, 68), null);
            // Inverse projection compensates the steep closed-gate angle, preserving visible leaf width.

            assertTrue(Math.abs(tip.getX() - hinge) > 60);
        }
    }

    @Test public void fullyOpenedLeavesRemainVisibleOnBothBanks() {
        char[][] cells = {"#####".toCharArray(), "#####".toCharArray(),
                "..j..".toCharArray(), "#####".toCharArray(), "#####".toCharArray()};
        BufferedImage image = new BufferedImage(400, 400, BufferedImage.TYPE_INT_ARGB);
        var g = image.createGraphics();
        GateSceneRenderer.paint(g, cells, 80, false, n -> 1); g.dispose();
        int upper = 0, lower = 0;
        // The opened bars extend to the right of their pillars, rather than collapsing into the arch.

        for (int y = 95; y < 240; y++) for (int x = 230; x < 267; x++) {
            if ((image.getRGB(x, y) >>> 24) < 150) continue;
            if (y < 165) upper++; else lower++;
        }
        assertTrue("far leaf visible", upper > 20);
        assertTrue("near leaf visible", lower > 20);
    }
}
