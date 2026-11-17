package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import static org.junit.Assert.*;

public class GateSceneRendererTest {
    private char[][] view(String... rows) {
        char[][] cells = new char[rows.length][];
        for (int i = 0; i < rows.length; i++) cells[i] = rows[i].toCharArray();
        return cells;
    }

    private BufferedImage paint(char[][] view) {
        BufferedImage image = new BufferedImage(400, 400, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        var transform = graphics.getTransform();
        GateSceneRenderer.paint(graphics, view, 80, false);
        assertEquals(transform, graphics.getTransform());
        graphics.dispose();
        return image;
    }

    @Test public void orientationUsesOnlyKnownGrassBanks() {
        assertTrue(GateSceneRenderer.horizontalPassage(view("###", ".a.", "###"), 1, 1));
        assertFalse(GateSceneRenderer.horizontalPassage(view("#.#", "#a#", "#.#"), 1, 1));
        assertFalse(GateSceneRenderer.horizontalPassage(view("a"), 0, 0));
    }

    @Test public void supportsAreOnVisibleGrassAndUnknownNeighboursStayEmpty() {
        BufferedImage scene = paint(view("###", ".a.", "###"));
        int above = 0, below = 0;
        for (int y = 0; y < 240; y++) for (int x = 80; x < 160; x++) {
            if ((scene.getRGB(x, y) >>> 24) == 0) continue;
            if (y < 80) above++;
            if (y >= 160) below++;
        }
        assertTrue(above > 10 && below > 10);
        BufferedImage edge = paint(view("a"));
        for (int y = 0; y < 400; y++) for (int x = 0; x < 400; x++) {
            if (x >= 80 || y >= 80) assertEquals(0, edge.getRGB(x, y));
        }
    }
}
