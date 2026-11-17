package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import static org.junit.Assert.*;

public class GardenDecorationRendererTest {
    private BufferedImage paint(char tile, int row, int col) {
        BufferedImage image = new BufferedImage(80, 80, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        GardenDecorationRenderer.paint(graphics, new char[][]{{tile}}, row, col, 80);
        graphics.dispose();
        return image;
    }

    @Test public void propsNeverCoverPathsObjectsOrUnknownCells() {
        for (char tile : ".123abcdefTF+x".toCharArray()) {
            for (int pixel : paint(tile, 0, 0).getRGB(0, 0, 80, 80, null, 0, 80)) {
                assertEquals(0, pixel);
            }
        }
    }

    @Test public void stableSparseSelectionIncludesAllThreeDecorations() {
        int[] counts = new int[3];
        for (int row = 0; row < 35; row++) for (int col = 0; col < 47; col++) {
            int kind = GardenDecorationRenderer.decorationAt(row, col);
            assertEquals(kind, GardenDecorationRenderer.decorationAt(row, col));
            if (kind >= 0) counts[kind]++;
        }
        for (int count : counts) assertTrue(count > 30 && count < 180);
        int row = 0, col = 0;
        while (GardenDecorationRenderer.decorationAt(row, col) < 0) col++;
        BufferedImage image = paint('#', row, col);
        int pixels = 0;
        for (int pixel : image.getRGB(0, 0, 80, 80, null, 0, 80)) {
            if ((pixel >>> 24) != 0) pixels++;
        }
        assertTrue(pixels > 20 && pixels < 3000);
    }
}
