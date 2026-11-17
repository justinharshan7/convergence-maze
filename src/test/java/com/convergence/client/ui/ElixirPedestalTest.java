package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.common.FinaleCircle;
import com.convergence.common.FinaleLayout;
import com.convergence.game.*;
import org.junit.Test;
import java.awt.*;
import java.awt.image.BufferedImage;
import static org.junit.Assert.*;

public class ElixirPedestalTest {
    private GameState prepared() {
        GameState state = new GameState(); state.addPlayer("A"); state.addPlayer("B");
        state.prepareDevelopmentFinale(); return state;
    }

    @Test public void theWholeJarTileIsOutsideTheGoldenCircle() {
        int row = 6 + FinaleLayout.JAR_ROW_OFFSET, col = 23 + FinaleLayout.JAR_COL_OFFSET;
        double left = col + FinaleLayout.JAR_X_SHIFT;
        assertTrue(left >= 23.5 + FinaleCircle.RADIUS_X);
        assertEquals("Pedestal touches the outside rim without a broad gap", 24.75, left, .001);
        for (double x : new double[]{left, left + .5, left + 1}) {
            for (double y : new double[]{row, row + .5, row + 1}) {
                assertFalse(FinaleCircle.contains(6, 23, x, y));
            }
        }
    }

    @Test public void legacyMovesCannotEnterThePedestalButCanWalkAroundIt() {
        GameState state = prepared(); Player player = state.getPlayer(2);
        player.row = 7; player.col = 26;
        assertFalse(state.move(player.id, "LEFT"));
        assertTrue(state.move(player.id, "UP"));
        assertTrue(state.move(player.id, "LEFT"));
        assertFalse(state.move(player.id, "DOWN"));
        assertTrue(state.move(player.id, "LEFT"));
        assertEquals(24, player.col);
    }

    @Test public void freeMovementIsBlockedFromAllFourSidesByTheServer() {
        int[][] starts = {{7, 24}, {7, 26}, {6, 25}, {8, 25}};
        String[] directions = {"RIGHT", "LEFT", "DOWN", "UP"};
        for (int i = 0; i < starts.length; i++) {
            GameState state = prepared(); Player player = state.getPlayer(1);
            player.row = starts[i][0]; player.col = starts[i][1];
            if (i >= 2) player.offsetX = -400; // Align feet with the narrower pedestal centre.
            long now = 1_000_000_000L;
            state.step(player.id, "STOP", now);
            for (int n = 1; n <= 20; n++) state.step(player.id, directions[i], now + n * 60_000_000L);
            double x = player.col + .5 + player.offsetX / 1000.0;
            double y = player.row + .5 + player.offsetY / 1000.0;
            assertFalse(FinaleLayout.blocksFoot(6, 23, x, y, .16));
            if (i == 0) assertTrue(x <= 24.59 + .002);
            if (i == 1) assertTrue(x >= 25.61 - .002);
            if (i == 2) assertTrue(y <= 6.84 + .002);
            if (i == 3) assertTrue(y >= 7.86 - .002);
        }
    }

    @Test public void correctAnswerFillRemainsVisibleInTheRelocatedJarArtwork() {
        JarIndicator jar = new JarIndicator();
        BufferedImage empty = render(jar, 0), full = render(jar, 3);
        int changed = 0;
        for (int y = 0; y < 200; y++) for (int x = 0; x < 200; x++) {
            if (empty.getRGB(x, y) != full.getRGB(x, y)) changed++;
        }
        assertTrue(changed > 1000);
    }

    private BufferedImage render(JarIndicator jar, int completed) {
        jar.setProgress(completed);
        BufferedImage image = new BufferedImage(200, 200, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics(); jar.paint(graphics, 0, 0, 200); graphics.dispose();
        return image;
    }
}
