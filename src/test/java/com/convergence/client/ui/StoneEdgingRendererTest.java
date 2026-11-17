package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.Set;
import static org.junit.Assert.*;

/** Offscreen checks for cosmetic-only placement, visible neighbours and stable stone sampling. */
public class StoneEdgingRendererTest {
    private char[][] view(String... rows) {
        char[][] cells = new char[rows.length][];
        for (int row = 0; row < rows.length; row++) cells[row] = rows[row].toCharArray();
        return cells;
    }

    private BufferedImage paint(char[][] cells, int top, int left, int size) {
        BufferedImage image = new BufferedImage(cells[0].length * size,
                cells.length * size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        var transform = graphics.getTransform();
        var clip = graphics.getClip();
        StoneEdgingRenderer.paint(graphics, cells, top, left, size);
        assertEquals(transform, graphics.getTransform());
        assertEquals(clip, graphics.getClip());
        graphics.dispose();
        return image;
    }

    private int[] pixels(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    @Test public void uniformAndUnknownNeighboursProduceNoEdging() {
        for (char[][] cells : new char[][][]{view("###", "###", "###"),
                view("...", "...", "..."), view("."), view("#")}) {
            for (int pixel : pixels(paint(cells, 10, 20, 80))) assertEquals(0, pixel);
        }
    }

    @Test public void narrowEdgesKeepGrassObjectsAndTheWholePassageCentreClear() {
        for (int size : new int[]{40, 80, 160}) {
            BufferedImage image = paint(view("###", "#.#", "###"), 7, 13, size);
            int opaque = 0;
            for (int y = 0; y < size * 3; y++) for (int x = 0; x < size * 3; x++) {
                boolean edge = x >= size && x < size * 2 && y >= size && y < size * 2
                        && (x < size * 1.09 || x >= size * 1.91
                        || y < size * 1.09 || y >= size * 1.91);
                if (!edge) assertEquals("Leave grass and passage centre unchanged", 0,
                        image.getRGB(x, y));
                if ((image.getRGB(x, y) >>> 24) > 200) opaque++;
            }
            assertTrue("Visible small stones", opaque > size);
        }
        for (char object : "123456789abcdefHTF".toCharArray()) {
            BufferedImage image = paint(view("###", "#" + object + "#", "###"), 0, 0, 80);
            if (EnvironmentTileRenderer.sand(object)) {
                assertArrayEquals(pixels(paint(view("###", "#.#", "###"), 0, 0, 80)),
                        pixels(image));
            } else {
                for (int pixel : pixels(image)) assertEquals(0, pixel);
            }
        }
    }

    @Test public void diagonalCornerRequiresBothKnownAdjoiningSandTiles() {
        BufferedImage corner = paint(view("#.", ".."), 0, 0, 80);
        assertTrue((corner.getRGB(82, 82) >>> 24) > 200);
        assertEquals(0, corner.getRGB(120, 120));
        BufferedImage unconfirmed = paint(view("#.", "x."), 0, 0, 80);
        for (int y = 80; y < 160; y++) for (int x = 80; x < 160; x++) {
            assertEquals(0, unconfirmed.getRGB(x, y));
        }
    }

    @Test public void sameWorldEdgesKeepTextureShapeAndMossAcrossCameraUpdates() {
        char[][] cells = view("#####", ".....", ".....", ".....", ".....");
        BufferedImage first = paint(cells, 10, 20, 80);
        assertArrayEquals(pixels(first), pixels(paint(cells, 10, 20, 80)));
        BufferedImage shifted = paint(cells, 10, 21, 80);
        assertArrayEquals(first.getRGB(80, 80, 80, 80, null, 0, 80),
                shifted.getRGB(0, 80, 80, 80, null, 0, 80));
        Set<Integer> colours = new HashSet<>();
        int moss = 0;
        for (int pixel : pixels(first)) {
            Color colour = new Color(pixel, true);
            if (colour.getAlpha() > 200) {
                colours.add(pixel);
                if (colour.getGreen() > colour.getRed() * 1.2 && colour.getGreen() > 70) moss++;
            }
        }
        assertTrue("Stone texture has visible detail", colours.size() > 40);
        assertTrue("Occasional grass overlaps the stones", moss > 0);
    }

    @Test public void fractionalScaleMatchesAJoinedOverlayAtTileBoundaries() {
        char[][] cells = view("#..", "#..", "#..");
        BufferedImage nativeImage = paint(cells, 10, 20, 80);
        BufferedImage expected = new BufferedImage(335, 335, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = expected.createGraphics();
        graphics.scale(1.395, 1.395);
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.drawImage(nativeImage, 0, 0, null);
        graphics.dispose();
        BufferedImage actual = new BufferedImage(335, 335, BufferedImage.TYPE_INT_ARGB);
        graphics = actual.createGraphics();
        graphics.scale(1.395, 1.395);
        StoneEdgingRenderer.paint(graphics, cells, 10, 20, 80);
        graphics.dispose();
        assertArrayEquals(pixels(expected), pixels(actual));
    }
}
