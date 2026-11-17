package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import javax.swing.SwingUtilities;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.Set;
import static org.junit.Assert.*;

public class EnvironmentTextureTest {
    private char[][] view(String... rows) {
        char[][] result = new char[rows.length][];
        for (int row = 0; row < rows.length; row++) result[row] = rows[row].toCharArray();
        return result;
    }

    private BufferedImage environment(char[][] view, int top, int left) {
        BufferedImage image = new BufferedImage(400, 400, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        for (int row = 0; row < view.length; row++) for (int col = 0; col < view[row].length; col++) {
            EnvironmentTileRenderer.paint(graphics, view, row, col, top + row, left + col, 80);
        }
        graphics.dispose();
        return image;
    }

    @Test public void standaloneResourcesLoadWithOpaqueVariedTextureData() {
        for (var material : EnvironmentTextures.Material.values()) {
            BufferedImage image = material.image;
            assertTrue(image.getWidth() >= 128); assertTrue(image.getHeight() >= 128);
            Set<Integer> colours = new HashSet<>();
            for (int y = 0; y < image.getHeight(); y += 31) {
                for (int x = 0; x < image.getWidth(); x += 31) {
                    int pixel = image.getRGB(x, y);
                    assertEquals(255, pixel >>> 24);
                    colours.add(pixel);
                }
            }
            assertTrue("Material detail: " + material, colours.size() > 20);
        }
    }

    @Test public void repeatedFramesAndSameWorldCellAfterCameraMovementHaveIdenticalPixels() {
        for (String row : new String[]{".....", "#####"}) {
            char[][] cells = view(row, row, row, row, row);
            BufferedImage first = environment(cells, 10, 20);
            BufferedImage again = environment(cells, 10, 20);
            assertArrayEquals(first.getRGB(0, 0, 400, 400, null, 0, 400),
                    again.getRGB(0, 0, 400, 400, null, 0, 400));
            BufferedImage shifted = environment(cells, 10, 21);
            assertArrayEquals(first.getRGB(80, 80, 80, 80, null, 0, 80),
                    shifted.getRGB(0, 80, 80, 80, null, 0, 80));
        }
    }

    @Test public void grassFillsEntireWallRegardlessOfNeighboursWithoutPaintingAdjacentFloor() {
        BufferedImage plain = environment(view("###", "###", "###"), 0, 0);
        BufferedImage wall = new BufferedImage(240, 240, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = wall.createGraphics();
        graphics.setColor(Color.MAGENTA); graphics.fillRect(0, 0, 240, 240);
        EnvironmentTileRenderer.paint(graphics, view("###", "#.#", "###"), 0, 1, 0, 1, 80);
        graphics.dispose();
        BufferedImage expected = new BufferedImage(240, 240, BufferedImage.TYPE_INT_RGB);
        graphics = expected.createGraphics();
        EnvironmentTextures.paint(graphics, EnvironmentTextures.Material.GRASS,
                new java.awt.geom.Rectangle2D.Double(0, 0, 320, 320),
                new Rectangle(80, 0, 80, 80));
        graphics.dispose();
        assertArrayEquals(expected.getRGB(80, 0, 80, 80, null, 0, 80),
                wall.getRGB(80, 0, 80, 80, null, 0, 80));
        assertArrayEquals(plain.getRGB(80, 0, 80, 80, null, 0, 80),
                wall.getRGB(80, 0, 80, 80, null, 0, 80));
        assertEquals(Color.MAGENTA.getRGB(), wall.getRGB(120, 80));
        assertEquals(Color.MAGENTA.getRGB(), wall.getRGB(120, 120));
    }

    @Test public void objectPlaceholdersAndLabelsRemainSeparateFromEnvironmentMaterials()
            throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            char[][] objects = view("123ab", "defTF", "..H..", ".A.B.", "#####");
            BufferedImage untouched = new BufferedImage(400, 400, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = untouched.createGraphics();
            for (int row = 0; row < 2; row++) for (int col = 0; col < 5; col++) {
                boolean ground = EnvironmentTileRenderer.sand(objects[row][col]);
                assertEquals(ground,
                        EnvironmentTileRenderer.paint(graphics, objects, row, col, row, col, 80));
            }
            graphics.dispose();
            assertNotEquals(0xff000000, untouched.getRGB(40, 40));
            MazePanel maze = new MazePanel();
            maze.setView(2, 3, "123ab/defTF/..H../.A.B./#####");
            maze.setSize(400, 400);
            BufferedImage painted = new BufferedImage(400, 400, BufferedImage.TYPE_INT_RGB);
            graphics = painted.createGraphics(); maze.paint(graphics); graphics.dispose();
            assertNotEquals(new Color(240, 190, 30).getRGB(), painted.getRGB(5, 5));
            assertNotEquals(new Color(120, 150, 200).getRGB(), painted.getRGB(245, 5));
            assertNotEquals(new Color(140, 70, 200).getRGB(), painted.getRGB(5, 85));
            int labelPixels = 0;
            for (int y = 2; y < 20; y++) for (int x = 3; x < 30; x++) {
                if (painted.getRGB(x, y) == Color.BLACK.getRGB()) labelPixels++;
            }
            assertEquals("No numbered key badge is painted", 0, labelPixels);
        });
    }
}
