package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import java.awt.*;
import java.awt.image.BufferedImage;
import static org.junit.Assert.*;

/** Checks authoritative effects, restore settling and privacy clipping without a live window. */
public class FinalePresentationTest {
    @Test public void fillThenBothLeavesOpenOnlyAfterThirdAcceptedProgress() {
        FinalePresentation scene = new FinalePresentation();
        long now = 1_000_000_000L;
        scene.update(1, true, now);
        assertEquals(0, scene.fill(now), .001);
        assertEquals(1.0 / 3, scene.fill(now + 800_000_000L), .001);
        assertEquals(0, scene.gate(now + 8_000_000_000L), .001);
        scene.update(3, true, now + 1_000_000_000L);
        assertEquals(0, scene.gate(now + 1_500_000_000L), .001);
        double middle = scene.gate(now + 2_750_000_000L);
        assertTrue(middle > 0 && middle < 1);
        assertEquals(1, scene.gate(now + 4_000_000_000L), .001);
        assertFalse(scene.active(now + 4_000_000_000L));
        scene.update(3, true, now + 5_000_000_000L);
        assertEquals(1, scene.gate(now + 5_000_000_000L), .001);
    }

    @Test public void restoreAndResetNeverReplayVictory() {
        FinalePresentation scene = new FinalePresentation();
        scene.update(3, false, 10);
        assertEquals(1, scene.fill(10), .001);
        assertEquals(1, scene.gate(10), .001);
        assertFalse(scene.active(10));
        scene.update(0, false, 20);
        assertEquals(0, scene.fill(20), .001);
        assertEquals(0, scene.gate(20), .001);
    }

    @Test public void courtyardNeverPaintsReceivedBlockedTilesOrOutsideView() {
        BufferedImage image = new BufferedImage(200, 200, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        char[][] view = {"#####".toCharArray(), "#...#".toCharArray(),
                "#.F.#".toCharArray(), "#...#".toCharArray(), "#####".toCharArray()};
        CentreGroundRenderer.paint(g, view, 40); g.dispose();
        for (int y = 0; y < 200; y++) for (int x = 0; x < 200; x++) {
            if (view[y / 40][x / 40] == '#') assertEquals(0, image.getRGB(x, y));
        }
    }

    @Test public void elixirFillUsesPurpleAndPortraitsHaveRealAlpha() {
        BufferedImage image = new BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB);
        JarIndicator vessel = new JarIndicator(); vessel.setProgress(3);
        Graphics2D g = image.createGraphics(); vessel.paint(g, 0, 0, 100); g.dispose();
        Color liquid = new Color(image.getRGB(50, 60), true);
        assertTrue(liquid.getRed() > liquid.getGreen());
        assertTrue(liquid.getBlue() > liquid.getGreen());
        assertTrue(WizardAssets.FRONT.getColorModel().hasAlpha());
        assertTrue(WizardAssets.VICTORY.getColorModel().hasAlpha());
        assertEquals(0, WizardAssets.FRONT.getRGB(0, 0) >>> 24);
    }
}
