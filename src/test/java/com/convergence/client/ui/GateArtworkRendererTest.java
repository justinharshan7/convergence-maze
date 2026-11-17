package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import static org.junit.Assert.*;

public class GateArtworkRendererTest {
    private BufferedImage paint(char tile, boolean won) {
        BufferedImage image = new BufferedImage(240, 240, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        var transform = graphics.getTransform();
        GateArtworkRenderer.paint(graphics, tile, 80, 80, 80, won);
        assertEquals(transform, graphics.getTransform());
        graphics.dispose();
        return image;
    }

    @Test public void gatesStayInsideTheirTileAndFloorHasNoGate() {
        for (char tile : "abcF".toCharArray()) {
            BufferedImage image = paint(tile, false);
            for (int y = 0; y < 240; y++) for (int x = 0; x < 240; x++) {
                if (x < 80 || x >= 160 || y < 80 || y >= 160) {
                    assertEquals(0, image.getRGB(x, y));
                }
            }
            assertTrue((image.getRGB(120, 125) >>> 24) > 0);
        }
        assertEquals(0, paint('.', false).getRGB(120, 125));
    }

    @Test public void goldenFinalGateHasDistinctMaterialAndOpenVictoryPose() {
        int[] steel = paint('a', false).getRGB(80, 80, 80, 80, null, 0, 80);
        int[] gold = paint('F', false).getRGB(80, 80, 80, 80, null, 0, 80);
        assertFalse(Arrays.equals(steel, gold));
        assertEquals(0, paint('F', true).getRGB(120, 125));
        assertFalse(Arrays.equals(gold,
                paint('F', true).getRGB(80, 80, 80, 80, null, 0, 80)));
    }
}
