package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import static org.junit.Assert.*;

public class VineViewportFrameTest {
    @Test public void vinesCoverTheMiddleOfBothHorizontalEdges() {
        BufferedImage base = new BufferedImage(400, 400, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = base.createGraphics();
        Area rim = new Area(new Rectangle2D.Double(0, 0, 400, 400));
        rim.subtract(new Area(new Rectangle2D.Double(16, 16, 368, 368)));
        EnvironmentTextures.paint(g, EnvironmentTextures.Material.GRASS,
                new Rectangle2D.Double(0, 0, 200, 200), rim);
        g.setColor(new Color(3, 16, 9, 85)); g.fill(rim); g.dispose();
        BufferedImage frame = new BufferedImage(400, 400, BufferedImage.TYPE_INT_ARGB);
        g = frame.createGraphics(); VineViewportFrame.paint(g, 400, 16); g.dispose();
        int top = 0, bottom = 0;
        for (int x = 100; x < 300; x++) for (int y = 0; y < 16; y++) {
            if (frame.getRGB(x, y) != base.getRGB(x, y)) top++;
            if (frame.getRGB(x, 399 - y) != base.getRGB(x, 399 - y)) bottom++;
        }
        assertTrue("Top must have winding vines, not only the flat grass band", top > 200);
        assertTrue("Bottom must have winding vines, not only the flat grass band", bottom > 200);
        for (int y = 80; y < 320; y++) for (int x = 80; x < 320; x++) {
            assertEquals("Keep the central path clear", 0, frame.getRGB(x, y));
        }
    }

    @Test public void repaintIsStableAndDoesNotAlterTheCallerTransform() {
        BufferedImage a = new BufferedImage(500, 500, BufferedImage.TYPE_INT_ARGB);
        BufferedImage b = new BufferedImage(500, 500, BufferedImage.TYPE_INT_ARGB);
        for (BufferedImage image : new BufferedImage[]{a, b}) {
            Graphics2D g = image.createGraphics(); g.translate(10, 10);
            var before = g.getTransform(); VineViewportFrame.paint(g, 480, 19.2);
            assertEquals(before, g.getTransform()); g.dispose();
        }
        assertArrayEquals(a.getRGB(0, 0, 500, 500, null, 0, 500),
                b.getRGB(0, 0, 500, 500, null, 0, 500));
    }
}
