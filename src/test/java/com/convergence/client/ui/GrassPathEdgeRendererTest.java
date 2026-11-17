package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.Set;
import static org.junit.Assert.*;

/** Offscreen checks of edge coverage, privacy, lighting and world-space stability. */
public class GrassPathEdgeRendererTest {
    private char[][] view(String... rows) {
        char[][] result = new char[rows.length][];
        for (int row = 0; row < rows.length; row++) result[row] = rows[row].toCharArray();
        return result;
    }

    private BufferedImage paint(char[][] view, int top, int left, int size) {
        BufferedImage image = new BufferedImage(view[0].length * size,
                view.length * size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        var transform = graphics.getTransform();
        var clip = graphics.getClip();
        GrassPathEdgeRenderer.paint(graphics, view, top, left, size);
        assertEquals(transform, graphics.getTransform());
        assertEquals(clip, graphics.getClip());
        graphics.dispose();
        return image;
    }

    private int[] pixels(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    private int alpha(BufferedImage image, int x, int y) { return image.getRGB(x, y) >>> 24; }

    private boolean charcoal(int pixel) {
        Color colour = new Color(pixel, true);
        return colour.getAlpha() > 0 && colour.getRed() < 30 && colour.getGreen() < 30
                && colour.getBlue() < 30 && Math.abs(colour.getGreen() - colour.getRed()) <= 3;
    }

    private int strongestShadow(BufferedImage image) {
        int strongest = 0;
        for (int y = 80; y < 160; y++) for (int x = 80; x < 160; x++) {
            if (charcoal(image.getRGB(x, y))) strongest = Math.max(strongest, alpha(image, x, y));
        }
        return strongest;
    }

    @Test public void noSeamsOrAssumedNeighboursOnUniformOrSingleTileViews() {
        for (char[][] cells : new char[][][]{view("###", "###", "###"),
                view("...", "...", "..."), view("."), view("#")}) {
            for (int pixel : pixels(paint(cells, 10, 20, 80))) assertEquals(0, pixel);
        }
    }

    @Test public void effectsStayOnSandLeavingObjectsGrassAndPathCentreUntouched() {
        BufferedImage effects = paint(view("###", "#.#", "###"), 0, 0, 80);
        assertTrue(alpha(effects, 120, 81) > 0);
        assertEquals(0, effects.getRGB(120, 120));
        for (int y = 0; y < 240; y++) for (int x = 0; x < 240; x++) {
            if (x < 80 || x >= 160 || y < 80 || y >= 160) {
                assertEquals("Grass remains unchanged", 0, effects.getRGB(x, y));
            }
        }
        for (char object : "123456789abcdefHTF".toCharArray()) {
            BufferedImage objectView = paint(view("###", "#" + object + "#", "###"), 0, 0, 80);
            if (EnvironmentTileRenderer.sand(object)) {
                assertArrayEquals(pixels(effects), pixels(objectView));
            } else {
                for (int pixel : pixels(objectView)) assertEquals(0, pixel);
            }
        }
    }

    @Test public void upperLeftLightingCastsStrongerLowerRightShadowsWithoutCornerDoubling() {
        BufferedImage north = paint(view(".#.", "...", "..."), 0, 0, 80);
        BufferedImage south = paint(view("...", "...", ".#."), 0, 0, 80);
        assertTrue(strongestShadow(north) > strongestShadow(south));
        BufferedImage west = paint(view("...", "#..", "..."), 0, 0, 80);
        BufferedImage east = paint(view("...", "..#", "..."), 0, 0, 80);
        assertTrue(strongestShadow(west) > strongestShadow(east));
        BufferedImage corner = paint(view("###", "#..", "#.."), 0, 0, 80);
        assertTrue(alpha(corner, 84, 84) > 0);
        assertEquals(Math.max(alpha(north, 84, 84), alpha(west, 84, 84)),
                alpha(corner, 84, 84));
    }

    @Test public void charcoalContactIsVisibleAtFringeThenFadesSmoothlyAcrossFivePercent() {
        int size = 160;
        BufferedImage effects = paint(view(".#.", "...", "..."), 7, 13, size);
        int first = -1, last = -1, peak = 0, previous = 255;
        for (int y = size; y < size * 2; y++) {
            int pixel = effects.getRGB(size + size / 2, y);
            if (first < 0 && charcoal(pixel)) first = y;
            if (first >= 0) {
                int opacity = pixel >>> 24;
                assertTrue("Smooth fade, no hard band", opacity <= previous);
                previous = opacity;
                if (opacity > 0) last = y;
                peak = Math.max(peak, opacity);
            }
        }
        assertTrue("Visible 25-35 percent contact", peak >= 64 && peak <= 90);
        assertTrue(first >= size);
        int width = last - first + 1;
        assertTrue("Narrow proportional fade", width >= size * 0.04 && width <= size * 0.06);
        assertEquals(0, effects.getRGB(size + size / 2, size + size / 2));
    }

    @Test public void fringeIsIrregularNarrowAndScalesWithTileSize() {
        for (int size : new int[]{40, 80, 160}) {
            BufferedImage effects = paint(view(".#.", "...", "..."), 7, 13, size);
            Set<Integer> depths = new HashSet<>();
            for (int x = size + 5; x < size * 2 - 5; x++) {
                int depth = 0;
                for (int y = 0; y < size / 4; y++) {
                    Color colour = new Color(effects.getRGB(x, size + y), true);
                    if (colour.getAlpha() > 0 && colour.getGreen() > colour.getRed() * 1.2
                            && colour.getGreen() > colour.getBlue() * 1.1) depth = y + 1;
                }
                assertTrue("Narrow fringe", depth <= Math.ceil(size * 0.06));
                depths.add(depth);
            }
            assertTrue("Irregular grass edge", depths.size() > 1);
            assertEquals(0, effects.getRGB(size + size / 2, size + size / 2));
        }
    }

    @Test public void knownDiagonalCornersAreSoftAndConfinedToTheirVisibleSandCorner() {
        String[][] cases = {{"#..", "...", "..."}, {"..#", "...", "..."},
                {"...", "...", "#.."}, {"...", "...", "..#"}};
        int[][] points = {{81, 81}, {158, 81}, {81, 158}, {158, 158}};
        for (int corner = 0; corner < cases.length; corner++) {
            BufferedImage effects = paint(view(cases[corner]), 0, 0, 80);
            assertTrue(alpha(effects, points[corner][0], points[corner][1]) > 0);
            assertEquals(0, effects.getRGB(120, 120));
        }
    }

    @Test public void repeatAndCameraMovementKeepTheSameKnownWorldEdgePixels() {
        char[][] cells = view("#####", ".....", ".....", ".....", ".....");
        BufferedImage first = paint(cells, 10, 20, 80);
        assertArrayEquals(pixels(first), pixels(paint(cells, 10, 20, 80)));
        BufferedImage shifted = paint(cells, 10, 21, 80);
        assertArrayEquals(first.getRGB(80, 80, 80, 80, null, 0, 80),
                shifted.getRGB(0, 80, 80, 80, null, 0, 80));
    }

    @Test public void fractionalScalingMatchesOneJoinedOverlayWithoutTileJoinLines() {
        char[][] cells = view("#..", "#..", "#..");
        BufferedImage nativeImage = paint(cells, 10, 20, 80);
        BufferedImage expected = new BufferedImage(335, 335, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = expected.createGraphics();
        graphics.scale(1.395, 1.395);
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.drawImage(nativeImage, 0, 0, null); graphics.dispose();
        BufferedImage actual = new BufferedImage(335, 335, BufferedImage.TYPE_INT_ARGB);
        graphics = actual.createGraphics(); graphics.scale(1.395, 1.395);
        GrassPathEdgeRenderer.paint(graphics, cells, 10, 20, 80); graphics.dispose();
        for (int join : new int[]{112, 223}) for (int y = join - 2; y <= join + 2; y++) {
            for (int x = 110; x < 150; x++) {
                assertEquals(expected.getRGB(x, y), actual.getRGB(x, y));
            }
        }
        for (int y = 0; y < 335; y++) assertEquals(0, actual.getRGB(140, y));
    }
}
