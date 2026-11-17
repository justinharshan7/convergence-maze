package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import javax.swing.SwingUtilities;
import java.awt.*;
import java.awt.image.BufferedImage;
import static org.junit.Assert.*;

public class PlayerSpriteRendererTest {
    private BufferedImage paint(MazePanel maze) {
        maze.setSize(400, 400);
        BufferedImage image = new BufferedImage(400, 400, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics(); maze.paint(graphics); graphics.dispose();
        return image;
    }

    private int[] pixels(BufferedImage image) { return image.getRGB(0, 0, 400, 400, null, 0, 400); }

    private int colourCount(BufferedImage image, int left, boolean blue) {
        int count = 0;
        for (int y = 175; y < 232; y++) for (int x = left; x < left + 40; x++) {
            Color colour = new Color(image.getRGB(x, y));
            if (blue ? colour.getBlue() > colour.getRed() * 1.03
                    && colour.getBlue() > colour.getGreen() * 1.02
                    : colour.getRed() > colour.getGreen() * 1.5
                    && colour.getRed() > colour.getBlue() * 1.4) count++;
        }
        return count;
    }

    @Test public void transparentCachedAssetsHaveConsistentFeetAndProportionalScale() {
        var a = PlayerAssets.forTeam(0); var b = PlayerAssets.forTeam(1);
        assertSame(a, PlayerAssets.forTeam(0)); assertNotSame(a.image(), b.image());
        for (var sprite : new PlayerAssets.Sprite[]{a, b}) {
            assertTrue(sprite.image().getColorModel().hasAlpha());
            assertEquals(0, sprite.image().getRGB(0, 0) >>> 24);
        }
        for (int size : new int[]{40, 80, 160}) for (int slot : new int[]{-1, 0, 1}) {
            var first = PlayerSpriteRenderer.bounds(0, 0, 0, size, slot);
            var second = PlayerSpriteRenderer.bounds(1, 0, 0, size, slot);
            assertEquals(size * 0.89, first.getMaxY(), 0.001);
            assertEquals(first.getMaxY(), second.getMaxY(), 0.001);
            assertEquals(first.getHeight(), second.getHeight(), 0.001);
            assertTrue(first.getX() >= 0 && first.getMaxX() <= size);
            assertTrue(second.getX() >= 0 && second.getMaxX() <= size);
        }
    }

    @Test public void onlyVisibleServerPositionsRenderAndOverlappingPlayersStayDistinct() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            MazePanel maze = new MazePanel(); maze.setTeam(0);
            maze.setView(6, 23, "...../...../...../...../.....");
            BufferedImage self = paint(maze);
            maze.setTeammate(2, 100, 100);
            assertArrayEquals(pixels(self), pixels(paint(maze)));
            maze.setTeammate(2, 6, 24);
            assertFalse(java.util.Arrays.equals(pixels(self), pixels(paint(maze))));
            maze.clearPlayers(); assertArrayEquals(pixels(self), pixels(paint(maze)));
            maze.setTeammate(2, 6, 23);
            BufferedImage together = paint(maze);
            assertTrue(colourCount(together, 160, true) > colourCount(together, 200, true));
            assertTrue(colourCount(together, 200, false) > colourCount(together, 160, false));
            maze.clearPlayers(); maze.setView(6, 23, "...../...../...#./...../.....");
            BufferedImage masked = paint(maze);
            maze.setTeammate(2, 6, 24);
            assertArrayEquals(pixels(masked), pixels(paint(maze)));
        });
    }

    @Test public void spritesStayInTileAndOccupiedKeysHaveNoNumberBadge() throws Exception {
        BufferedImage image = new BufferedImage(240, 240, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        PlayerSpriteRenderer.paint(graphics, 0, 80, 80, 80, 0); graphics.dispose();
        for (int y = 0; y < 240; y++) for (int x = 0; x < 240; x++) {
            if (x < 80 || x >= 160 || y < 80 || y >= 160) assertEquals(0, image.getRGB(x, y));
        }
        SwingUtilities.invokeAndWait(() -> {
            MazePanel maze = new MazePanel(); maze.setTeam(0);
            maze.setView(3, 3, "...../...../..1../...../.....");
            BufferedImage key = paint(maze);
            int letters = 0;
            for (int y = 162; y < 180; y++) for (int x = 163; x < 190; x++) {
                if (key.getRGB(x, y) == Color.BLACK.getRGB()) letters++;
            }
            assertEquals("No K1 badge above the player", 0, letters);
        });
    }
}
