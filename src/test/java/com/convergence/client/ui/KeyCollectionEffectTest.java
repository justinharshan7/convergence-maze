package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import static org.junit.Assert.*;

public class KeyCollectionEffectTest {
    private int painted(KeyCollectionEffect effect, int top, long now) {
        BufferedImage image = new BufferedImage(400, 400, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        effect.paint(graphics, top, 0, 5, 5, 80, now);
        graphics.dispose();
        int count = 0;
        for (int pixel : image.getRGB(0, 0, 400, 400, null, 0, 400)) {
            if ((pixel >>> 24) != 0) count++;
        }
        return count;
    }

    @Test public void startsOnlyOnConfirmationAndCannotReplayTheSameKey() {
        KeyCollectionEffect effect = new KeyCollectionEffect();
        assertFalse(effect.active(0));
        assertEquals(0, painted(effect, 0, 0));
        assertTrue(effect.start(1, 2, 2, 10));
        assertTrue(effect.covers(2, 2, 11));
        assertFalse(effect.start(1, 2, 2, 12));
        assertFalse(effect.active(10 + KeyCollectionEffect.DURATION));
        assertTrue(effect.start(2, 2, 2, 20 + KeyCollectionEffect.DURATION));
    }

    @Test public void effectFadesAndNeverDrawsAnOffscreenCollection() {
        KeyCollectionEffect effect = new KeyCollectionEffect();
        effect.start(1, 2, 2, 0);
        assertTrue(painted(effect, 0, 1) > 0);
        assertTrue(painted(effect, 0, KeyCollectionEffect.DURATION / 2) > 0);
        assertEquals(0, painted(effect, 0, KeyCollectionEffect.DURATION));
        assertEquals(0, painted(effect, 10, 1));
    }
}
