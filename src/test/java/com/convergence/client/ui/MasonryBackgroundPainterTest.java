package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import javax.swing.SwingUtilities;
import java.awt.*;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import static org.junit.Assert.*;

public class MasonryBackgroundPainterTest {
    private boolean isSand(int rgb) {
        Color colour = new Color(rgb);
        return Math.abs(colour.getRed() - colour.getGreen()) < 18
                && Math.abs(colour.getGreen() - colour.getBlue()) < 18
                && colour.getRed() < 155;
    }

    @Test public void painterLeavesMazeSquareAndCallerGraphicsUntouched() {
        BufferedImage image = new BufferedImage(400, 200, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.MAGENTA);
        graphics.fillRect(0, 0, 400, 200);
        var transform = graphics.getTransform();
        var clip = graphics.getClip();
        MasonryBackgroundPainter.paint(graphics, 400, 200,
                new Rectangle2D.Double(100, 0, 200, 200));
        for (int y = 0; y < 200; y++) for (int x = 100; x < 300; x++) {
            assertEquals(Color.MAGENTA.getRGB(), image.getRGB(x, y));
        }
        assertNotEquals(Color.MAGENTA.getRGB(), image.getRGB(20, 20));
        assertNotEquals(Color.MAGENTA.getRGB(), image.getRGB(380, 180));
        assertEquals(transform, graphics.getTransform());
        assertEquals(clip, graphics.getClip());
        graphics.dispose();
    }

    @Test public void mazeKeepsLargestCentredSquareAtWideTallSquareAndSmallSizes() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            MazePanel maze = new MazePanel();
            maze.setTeam(0);
            maze.setView(2, 3, "...../...../...../...../.....");
            for (int[] size : new int[][]{{900, 400}, {400, 900}, {400, 400}, {250, 180}}) {
                maze.setSize(size[0], size[1]);
                BufferedImage image = new BufferedImage(size[0], size[1], BufferedImage.TYPE_INT_RGB);
                Graphics2D graphics = image.createGraphics();
                maze.paint(graphics); graphics.dispose();
                int side = Math.min(size[0], size[1]);
                int left = (size[0] - side) / 2, top = (size[1] - side) / 2;
                assertTrue(isSand(image.getRGB(left + 1, top + 1)));
                assertTrue(isSand(image.getRGB(left + side - 2, top + side - 2)));
                assertTrue(isSand(image.getRGB(left + side / 10, top + side / 10)));
                if (left > 0) assertNotEquals(image.getRGB(left + side / 10, top + side / 10),
                        image.getRGB(20, size[1] / 2));
                if (top > 0) assertNotEquals(image.getRGB(left + side / 10, top + side / 10),
                        image.getRGB(size[0] / 2, 20));
            }
        });
    }
}
