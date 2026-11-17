package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import javax.swing.SwingUtilities;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import static org.junit.Assert.*;

public class PlayerWalkTest {
    @Test public void adjacentStepsAlternateThenReturnToIdleWithoutResettingOnDuplicateViews() {
        PlayerWalkState walk = new PlayerWalkState();
        long now = 1_000_000_000L;
        walk.observe(2, 2, false, now);
        assertEquals(-1, walk.frame(now));
        walk.observe(2, 3, false, now);
        assertEquals(0, walk.frame(now));
        assertEquals(1, walk.frame(now + 120_000_000L));
        walk.observe(2, 3, false, now + 130_000_000L);
        assertEquals(1, walk.frame(now + 140_000_000L));
        assertEquals(-1, walk.frame(now + 220_000_000L));
    }

    @Test public void repeatedStepsKeepCadenceWhileSnapsAndTeleportsStopImmediately() {
        PlayerWalkState walk = new PlayerWalkState();
        long now = 1_000_000_000L;
        walk.observe(2, 2, true, now);
        walk.observe(2, 3, false, now);
        walk.observe(2, 4, false, now + 100_000_000L);
        assertEquals(1, walk.frame(now + 120_000_000L));
        assertTrue(walk.active(now + 250_000_000L));
        walk.observe(5, 5, false, now + 260_000_000L);
        assertEquals(-1, walk.frame(now + 260_000_000L));
        walk.observe(5, 6, false, now + 270_000_000L);
        walk.observe(5, 5, true, now + 280_000_000L);
        assertEquals(-1, walk.frame(now + 280_000_000L));
    }

    @Test public void allThreeAvatarsHaveCachedDistinctTransparentWalkingFrames() {
        for (int avatar = 0; avatar < 3; avatar++) for (PlayerFacing facing : PlayerFacing.values()) {
            var first = PlayerWalkAssets.forAvatar(avatar, facing, 0);
            var second = PlayerWalkAssets.forAvatar(avatar, facing, 1);
            assertSame(first, PlayerWalkAssets.forAvatar(avatar, facing, 0));
            assertTrue(first.image().getColorModel().hasAlpha());
            assertEquals(first.height(), second.height());
            long one = fingerprint(first.image()), two = fingerprint(second.image());
            assertNotEquals("Opposite walking frames must differ", one, two);
        }
    }

    @Test public void sideWalkingHasWideStrideAndNarrowPassingLegSilhouettes() {
        for (int avatar = 0; avatar < 3; avatar++) {
            for (PlayerFacing facing : new PlayerFacing[]{PlayerFacing.LEFT, PlayerFacing.RIGHT}) {
                int wide = lowerLegSpan(PlayerWalkAssets.forAvatar(avatar, facing, 0).image());
                int narrow = lowerLegSpan(PlayerWalkAssets.forAvatar(avatar, facing, 1).image());
                assertTrue("Side legs must visibly change: " + avatar + " " + facing,
                        wide > narrow * 1.15);
            }
        }
    }

    private int lowerLegSpan(BufferedImage image) {
        int left = image.getWidth(), right = -1;
        for (int y = image.getHeight() * 3 / 4; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if ((image.getRGB(x, y) >>> 24) < 100) continue;
                left = Math.min(left, x); right = Math.max(right, x);
            }
        }
        return right - left + 1;
    }

    private long fingerprint(BufferedImage image) {
        long result = 17;
        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
            result = result * 31 + image.getRGB(x, y);
        }
        return result;
    }

    @Test public void refreshingHiddenPlayersDoesNotRenderTheirRetainedAnimationHistory()
            throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            MazePanel maze = new MazePanel();
            maze.setTeam(0);
            maze.setView(6, 23, "...../...../...../...../.....");
            int[] alone = pixels(maze);
            maze.setTeammate(2, 6, 24);
            maze.setTeammate(2, 7, 24);
            assertFalse(java.util.Arrays.equals(alone, pixels(maze)));
            maze.beginPlayerRefresh();
            assertArrayEquals(alone, pixels(maze));
            maze.clearPlayers();
        });
    }

    private int[] pixels(MazePanel maze) {
        maze.setSize(400, 400);
        BufferedImage image = new BufferedImage(400, 400, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        maze.paint(graphics);
        graphics.dispose();
        return image.getRGB(0, 0, 400, 400, null, 0, 400);
    }
}
