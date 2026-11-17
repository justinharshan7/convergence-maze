package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.game.GameState;
import org.junit.Test;
import java.awt.*;
import java.awt.image.BufferedImage;
import static org.junit.Assert.*;

public class FinalGateBoundaryTest {
    @Test public void closedAndOpenGateLayersStayOffWalkableCourtyard() {
        char[][] view = {"#####".toCharArray(), ".....".toCharArray(),
                "..F..".toCharArray(), ".....".toCharArray(), ".....".toCharArray()};
        for (double opening : new double[]{0, .5, 1}) {
            BufferedImage image = new BufferedImage(400, 400, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            FinalGateBoundaryRenderer.paint(g, view, 2, 2, 80, opening); g.dispose();
            int painted = 0;
            for (int y = 0; y < 400; y++) for (int x = 0; x < 400; x++) {
                int alpha = image.getRGB(x, y) >>> 24;
                if (y >= 80) assertEquals("Never cover walkable floor", 0, alpha);
                else if (alpha > 0) painted++;
            }
            assertTrue(painted > 1000);
        }
    }

    @Test public void goldenWallsReachBothSidesEvenWhenFIsOutsideTheReceivedColumns() {
        char[][] view = {"#####".toCharArray(), ".....".toCharArray(),
                ".....".toCharArray(), ".....".toCharArray(), ".....".toCharArray()};
        for (int anchor : new int[]{-2, 2, 6}) {
            BufferedImage image = new BufferedImage(400, 400, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            FinalGateBoundaryRenderer.paint(g, view, 2, anchor, 80, 0); g.dispose();
            for (int x : new int[]{2, 397}) {
                int coverage = 0;
                for (int y = 30; y < 77; y++) if ((image.getRGB(x, y) >>> 24) > 0) coverage++;
                assertTrue("Gold walls must cover the visible edge", coverage > 35);
            }
        }
    }

    @Test public void bothDoorLeavesRemainVisibleThroughOpeningAndSettledVictory() {
        char[][] view = {"#####".toCharArray(), "#####".toCharArray(),
                ".....".toCharArray(), "..F..".toCharArray(), ".....".toCharArray()};
        var bounds = FinalGateBoundaryRenderer.frameBounds(3, 2, 80);
        BufferedImage frameOnly = new BufferedImage(400, 400, BufferedImage.TYPE_INT_ARGB);
        Graphics2D base = frameOnly.createGraphics();
        base.drawImage(FinaleAssets.FRAME, (int) Math.round(bounds.getX()), (int) Math.round(bounds.getY()),
                (int) Math.round(bounds.getWidth()), (int) Math.round(bounds.getHeight()), null);
        base.dispose();
        int leftEdge = (int) (bounds.getX() + bounds.getWidth() * .32);
        int rightEdge = (int) (bounds.getX() + bounds.getWidth() * .68);
        for (double progress : new double[]{0, .25, .5, .75, 1}) {
            BufferedImage image = new BufferedImage(400, 400, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            FinalGateBoundaryRenderer.paint(g, view, 3, 2, 80, progress); g.dispose();
            int[] visible = new int[2];
            for (int side = 0; side < 2; side++) {
                int x0 = side == 0 ? leftEdge + 1 : rightEdge - 13;
                for (int y = 75; y < 150; y++) for (int x = x0; x < x0 + 12; x++) {
                    if (image.getRGB(x, y) != frameOnly.getRGB(x, y)
                            && (image.getRGB(x, y) >>> 24) > 0) visible[side]++;
                }
                assertTrue("Opened leaf disappeared at " + progress, visible[side] > 60);
            }
        }
    }

    @Test public void gateKeepsItsNaturalAspectRatioAndBaseAtTheGrassBoundary() {
        var bounds = FinalGateBoundaryRenderer.frameBounds(3, 2, 80);
        assertEquals(FinaleAssets.FRAME.getWidth() / (double) FinaleAssets.FRAME.getHeight(),
                bounds.getWidth() / bounds.getHeight(), .001);
        assertEquals(160, bounds.getMaxY(), .001);
        assertEquals(120, bounds.getHeight(), .001);
    }

    @Test public void sceneMetadataIsOnlyAvailableInsideTheSharedCentre() {
        GameState state = new GameState(); var a = state.addPlayer("A"); state.addPlayer("B");
        assertNull(state.centreForPlayer(a.id));
        state.prepareDevelopmentFinale(); assertNotNull(state.centreForPlayer(a.id));
        a.row = 2; a.col = 3; assertNull(state.centreForPlayer(a.id));
    }

    @Test public void existingNorthWallCollisionKeepsPlayersInFrontOfTheGateBank() {
        GameState state = new GameState();
        var a = state.addPlayer("A"); state.addPlayer("B"); state.prepareDevelopmentFinale();
        a.row = 5; a.col = 23; a.offsetX = 0; a.offsetY = 0;
        long now = 1_000_000_000L;
        state.step(a.id, "STOP", now);
        for (int i = 1; i <= 20; i++) state.step(a.id, "UP", now + i * 60_000_000L);
        assertEquals(5, a.row);
        assertTrue("Feet remain below the boundary at row 5", a.offsetY > -500);
    }
}
