package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import javax.swing.*;
import static org.junit.Assert.*;

public class FinalExitUiTest {
    @Test public void fullJarKeepsGateClosedUntilAuthoritativeWin() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            MazePanel maze=new MazePanel();
            maze.setFinalProgress(3,false);maze.setExitReady(0);
            assertEquals(0,maze.finalGateOpening(System.nanoTime()),.001);
            maze.openFinalGate(false);
            assertEquals(1,maze.finalGateOpening(System.nanoTime()),.001);
            maze.resetRound();assertEquals(0,maze.finalGateOpening(System.nanoTime()),.001);
        });
    }
    @Test public void guidanceCanCloseReopenAndSurvivePauseWithoutAnAnswerField() throws Exception {
        MenuUiTest.RecordingClient network=new MenuUiTest.RecordingClient();
        GamePanel[] game=new GamePanel[1];
        SwingUtilities.invokeAndWait(()->game[0]=new GamePanel("A",network));
        try {
            network.session().handle("START");
            game[0].receive("FINAL_PROGRESS test 3 3");game[0].receive("FINAL_EXIT test 0");MenuUiTest.flush();
            SwingUtilities.invokeAndWait(()->{
                QuestionPanel panel=MenuUiTest.find(game[0],QuestionPanel.class);
                assertTrue(panel.isVisible());assertFalse(panel.answer.isVisible());assertFalse(panel.submit.isVisible());
                assertTrue(panel.prompt.getText().contains("golden platform"));
                panel.cancel.doClick();assertFalse(panel.isVisible());
            });
            game[0].receive("INTERACTION - EXIT_READY Stand together on the golden platform.");
            game[0].receive("FINAL_EXIT test 1");MenuUiTest.flush();
            network.session().handle("PAUSE 30");network.session().handle("RESUME");MenuUiTest.flush();
            SwingUtilities.invokeAndWait(()->{
                QuestionPanel panel=MenuUiTest.find(game[0],QuestionPanel.class);
                assertTrue(panel.isVisible());assertTrue(panel.cancel.isEnabled());
                assertTrue(panel.status.getText().contains("Waiting for your partner"));
            });
        } finally {SwingUtilities.invokeAndWait(game[0]::stop);}
    }
}
