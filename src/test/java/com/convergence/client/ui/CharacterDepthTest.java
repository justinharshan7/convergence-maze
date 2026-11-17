package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import java.awt.image.BufferedImage;
import static org.junit.Assert.*;

public class CharacterDepthTest {
    @Test public void allThreeAvatarsKeepIdleContrastThroughoutEveryWalkingDirectionAndFrame() {
        for (int avatar = 0; avatar < 3; avatar++) for (PlayerFacing direction : PlayerFacing.values()) {
            int[] idle = CharacterLighting.tones(PlayerAssets.forAvatar(avatar, direction).image());
            for (int frame = 0; frame < 2; frame++) {
                var sprite = PlayerWalkAssets.forAvatar(avatar, direction, frame);
                int[] moving = CharacterLighting.tones(sprite.image());
                for (int tone = 0; tone < 3; tone++) {
                    assertEquals("Exposure jump: avatar " + avatar + " " + direction + " frame " + frame,
                            idle[tone], moving[tone], 3);
                }
                assertTrue("Retain highlights above shadows", moving[2] - moving[0] > 40);
            }
        }
    }

    @Test public void tonalMatchingRetainsExactTransparencyAndColourProportions() {
        BufferedImage walking = new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB_PRE);
        BufferedImage idle = new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB_PRE);
        int[] alpha = new int[400];
        for (int y = 0; y < 20; y++) for (int x = 0; x < 20; x++) {
            int a = x == 0 ? 0 : x == 1 ? 110 : 255;
            int brightness = 55 + y * 8;
            walking.setRGB(x, y, a << 24 | brightness << 16 | brightness / 2 << 8 | brightness / 4);
            int darker = brightness * 3 / 4;
            idle.setRGB(x, y, a << 24 | darker << 16 | darker / 2 << 8 | darker / 4);
            alpha[y * 20 + x] = walking.getRGB(x, y) >>> 24;
        }
        CharacterLighting.matchIdle(walking, idle);
        for (int y = 0; y < 20; y++) for (int x = 0; x < 20; x++) {
            int pixel = walking.getRGB(x, y);
            assertEquals(alpha[y * 20 + x], pixel >>> 24);
            if ((pixel >>> 24) == 255) {
                int r = (pixel >>> 16) & 255, g = (pixel >>> 8) & 255, b = pixel & 255;
                assertEquals(r / 2.0, g, 1.5);
                assertEquals(r / 4.0, b, 1.5);
            }
        }
        assertTrue(walking.getRGB(10, 10) != 0);
    }
}
