package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import static org.junit.Assert.*;

public class CinematicArtworkTest {
    @Test public void spareSpaceNeverReflectsASecondButtonOrTitle() {
        BufferedImage source=new BufferedImage(100,60,BufferedImage.TYPE_INT_RGB);
        Graphics2D sg=source.createGraphics();sg.setColor(Color.BLUE);sg.fillRect(0,0,100,60);
        sg.setColor(Color.MAGENTA);sg.fillRect(80,2,17,10);sg.fillRect(20,45,60,12);sg.dispose();
        for(int[] size:new int[][]{{180,60},{100,120}}) {
            BufferedImage out=new BufferedImage(size[0],size[1],BufferedImage.TYPE_INT_RGB);
            Graphics2D g=out.createGraphics();CinematicArtwork.paint(g,source,size[0],size[1]);g.dispose();
            Rectangle centre=CinematicArtwork.bounds(source,size[0],size[1]);
            for(int y=0;y<size[1];y++)for(int x=0;x<size[0];x++) {
                if(!centre.contains(x,y))assertNotEquals("Baked-in controls must never repeat beyond the artwork",Color.MAGENTA.getRGB(),out.getRGB(x,y));
            }
            assertEquals(Color.MAGENTA.getRGB(),out.getRGB(centre.x+85,centre.y+5));
        }
    }

    @Test public void instructionButtonStaysAlignedAndMouseEnterAndEscapeWork() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            int[] calls={0,0};InstructionsScreen screen=new InstructionsScreen(()->calls[0]++,()->calls[1]++);
            for(int[] size:new int[][]{{944,680},{1360,860},{1920,990}}) {
                screen.setSize(size[0],size[1]);screen.doLayout();screen.card.doLayout();
                assertTrue(CinematicArtwork.bounds(MenuAssets.INSTRUCTIONS,size[0],size[1]).contains(screen.card.action.getBounds()));
            }
            screen.card.action.doClick();
            screen.card.getActionMap().get("continue").actionPerformed(null);
            screen.getActionMap().get("back").actionPerformed(null);
            assertArrayEquals(new int[]{2,1},calls);
        });
    }
}
