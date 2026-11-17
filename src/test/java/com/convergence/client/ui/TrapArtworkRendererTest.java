package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.game.TileType;
import org.junit.Test;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import static org.junit.Assert.*;

public class TrapArtworkRendererTest {
    @Test public void pitIsConfinedToItsTileAndPreservesTheCallerGraphics() {
        BufferedImage image = new BufferedImage(240, 240, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        var transform = graphics.getTransform();
        var clip = graphics.getClip();
        TrapArtworkRenderer.paint(graphics, 80, 80, 80);
        assertEquals(transform, graphics.getTransform());
        assertEquals(clip, graphics.getClip());
        graphics.dispose();
        assertTrue((image.getRGB(120, 120) >>> 24) > 100);
        for (int y = 0; y < 240; y++) for (int x = 0; x < 240; x++) {
            if (x < 80 || x >= 160 || y < 80 || y >= 160) assertEquals(0, image.getRGB(x, y));
        }
    }

    @Test public void trapKeepsPathGroundWithoutChangingItsAuthoritativeTileMeaning() {
        assertTrue(EnvironmentTileRenderer.sand(TileType.TRAP));
        assertEquals('T', TileType.kind(TileType.TRAP));
    }
}
