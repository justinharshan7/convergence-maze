package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import javax.swing.*;
import java.awt.event.*;
import java.util.ArrayList;
import static org.junit.Assert.*;

public class FreeMovementUiTest {
    @Test public void confirmedPositionsInterpolateWhileSnapsNeverTraverseTheMap() {
        FreePosition p = new FreePosition(); long now=1_000_000_000L;
        p.observe(3.5,2.5,true,now);
        assertTrue(p.observe(3.58,2.5,false,now+50_000_000L));
        assertEquals(3.54,p.x(now+75_000_000L),0.0001);
        assertEquals(3.58,p.x(now+100_000_000L),0.0001);
        assertFalse(p.observe(9.5,6.5,true,now+150_000_000L));
        assertEquals(9.5,p.x(now+150_000_000L),0.0001);
        assertFalse(p.active(now+150_000_000L));
    }

    @Test public void autoRepeatTypingAndLostFocusDoNotProduceUnboundedMovement() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            JPanel panel=new JPanel(); var messages=new ArrayList<String>();
            MovementInput input=new MovementInput(panel,messages::add,direction->{});
            input.setEnabled(true);
            KeyEvent press=new KeyEvent(panel,KeyEvent.KEY_PRESSED,0,0,KeyEvent.VK_D,'d');
            for(int i=0;i<20;i++) input.keyPressed(press);
            assertEquals(java.util.List.of("STEP RIGHT"),messages);
            input.keyReleased(new KeyEvent(panel,KeyEvent.KEY_RELEASED,0,0,KeyEvent.VK_D,'d'));
            assertEquals("STEP STOP",messages.get(1));
            input.keyPressed(press);
            for(var listener:panel.getFocusListeners()) listener.focusLost(new FocusEvent(panel,FocusEvent.FOCUS_LOST));
            assertEquals("STEP STOP",messages.get(messages.size()-1));
            int count=messages.size();input.setEnabled(false);input.keyPressed(press);
            assertEquals(count,messages.size());
        });
    }


    @Test public void staleMotionCannotReplaceANewerConfirmedPosition() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            MazePanel maze=new MazePanel();maze.setTeam(0);maze.setSize(400,400);
            maze.setView(2,3,"#####/##.##/##A##/##1##/##d##");
            maze.setMotion(true,1,2,3,0,160,PlayerFacing.DOWN,10,"SNAP");
            var first=new java.awt.image.BufferedImage(400,400,java.awt.image.BufferedImage.TYPE_INT_ARGB);
            var g=first.createGraphics();maze.paint(g);g.dispose();
            maze.setMotion(true,1,2,3,0,-240,PlayerFacing.UP,9,"SNAP");
            var next=new java.awt.image.BufferedImage(400,400,java.awt.image.BufferedImage.TYPE_INT_ARGB);
            g=next.createGraphics();maze.paint(g);g.dispose();
            assertArrayEquals(first.getRGB(0,0,400,400,null,0,400),next.getRGB(0,0,400,400,null,0,400));
        });
    }


    @Test public void holdAcknowledgementsDoNotRestartPositionInterpolation() {
        FreePosition p=new FreePosition();long now=1_000_000_000L;
        p.observe(3.5,2.5,true,now);
        p.observe(3.62,2.5,false,now+50_000_000L);
        p.observe(3.62,2.5,false,now+75_000_000L);
        assertEquals(3.62,p.x(now+100_000_000L),0.0001);
        assertFalse(p.active(now+100_000_000L));
    }

    @Test public void walkingOffsetsKeepTheFoliageFrameCoveredWithoutBlackBands() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            for(int[] size : new int[][]{{400,400},{640,480}}) {
                MazePanel maze=new MazePanel();maze.setTeam(0);maze.setSize(size[0],size[1]);
                maze.setView(2,3,"...../...../...../...../.....");
                maze.setMotion(true,1,2,3,0,0,PlayerFacing.DOWN,1,"SNAP");
                var first=new java.awt.image.BufferedImage(size[0],size[1],
                        java.awt.image.BufferedImage.TYPE_INT_ARGB);
                var g=first.createGraphics();maze.paint(g);g.dispose();
                int side=Math.min(size[0],size[1]),left=(size[0]-side)/2;
                int[][] corners={{left+2,2},{left+side-3,2},
                        {left+2,side-3},{left+side-3,side-3}};
                long version=2;
                for(int[] offset:new int[][]{{340,340},{-340,-340},{340,-340},{-340,340}}) {
                    maze.setMotion(true,1,2,3,offset[0],offset[1],PlayerFacing.RIGHT,version++,"SNAP");
                    var next=new java.awt.image.BufferedImage(size[0],size[1],
                            java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    g=next.createGraphics();maze.paint(g);g.dispose();
                    for(int[] corner:corners) {
                        assertEquals(first.getRGB(corner[0],corner[1]),next.getRGB(corner[0],corner[1]));
                        assertNotEquals(new java.awt.Color(8,14,15).getRGB(),
                                next.getRGB(corner[0],corner[1]));
                    }
                }
            }
        });
    }

    @Test public void cameraStaysContinuousAcrossEveryNormalCellBoundary() {
        for (boolean horizontal : new boolean[]{true, false}) {
            for (int sign : new int[]{-1, 1}) {
                double x = 10.5 + (horizontal ? sign * 0.56 : 0);
                double y = 10.5 + (horizontal ? 0 : sign * 0.56);
                FreeCamera.Frame before = FreeCamera.follow(x, y, 10, 10);
                int col = 10 + (horizontal ? sign : 0);
                int row = 10 + (horizontal ? 0 : sign);
                FreeCamera.Frame after = FreeCamera.follow(x, y, row, col);
                assertEquals(before.x() + 8, after.x() + col - 2, 0.000001);
                assertEquals(before.y() + 8, after.y() + row - 2, 0.000001);
            }
        }
    }

    @Test public void cameraNeverExposesUnauthorisedTerrainInsideTheFoliageRim() {
        double halfInterior = FreeCamera.VISIBLE_TILES / 2 - FreeCamera.RIM_TILES;
        for (double x = -2; x < 9; x += 0.07) {
            FreeCamera.Frame camera = FreeCamera.follow(x, x, 0, 0);
            assertTrue(camera.x() - halfInterior >= -0.000001);
            assertTrue(camera.x() + halfInterior <= 5.000001);
            assertTrue(camera.y() - halfInterior >= -0.000001);
            assertTrue(camera.y() + halfInterior <= 5.000001);
        }
    }
}
