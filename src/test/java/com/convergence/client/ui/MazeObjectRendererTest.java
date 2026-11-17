package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import static org.junit.Assert.*;

public class MazeObjectRendererTest {
    private BufferedImage decoration(char tile) {
        BufferedImage image = new BufferedImage(80, 80, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        var transform = graphics.getTransform();
        MazeObjectRenderer.paint(graphics, tile, 0, 0, 80);
        assertEquals(transform, graphics.getTransform());
        graphics.dispose();
        return image;
    }

    @Test public void collectedKeyFloorHasNoDecorationAndCheckpointCentreRemainsClear() {
        BufferedImage floor = decoration('.');
        for (int y = 0; y < 80; y++) for (int x = 0; x < 80; x++) {
            assertEquals(0, floor.getRGB(x, y));
        }
        BufferedImage clue = decoration('d');
        assertEquals(0, clue.getRGB(40, 40));
        assertTrue((clue.getRGB(8, 40) >>> 24) > 0);
    }

    @Test public void allKeyAndClueTilesUseSandWithoutChangingWallOrGateClassification() {
        for (char tile : "123456789defH".toCharArray()) {
            assertTrue(EnvironmentTileRenderer.sand(tile));
        }
        assertFalse(EnvironmentTileRenderer.sand('#'));
        assertTrue(EnvironmentTileRenderer.sand('a'));
        BufferedImage key = decoration('1');
        int pixels = 0;
        for (int y = 0; y < 80; y++) for (int x = 0; x < 80; x++) {
            if ((key.getRGB(x, y) >>> 24) > 0) pixels++;
        }
        assertTrue(pixels > 100 && pixels < 2000);
    }
}
