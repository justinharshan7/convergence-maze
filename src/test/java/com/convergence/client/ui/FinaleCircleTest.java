package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.game.*;
import com.convergence.net.NetTestClient;
import com.convergence.net.server.host.HostedServer;
import org.junit.Test;
import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import static org.junit.Assert.*;

public class FinaleCircleTest {
    private GameState prepared() {
        GameState state = new GameState(); state.addPlayer("A"); state.addPlayer("B");
        state.prepareDevelopmentFinale();
        return state;
    }

    @Test public void anyFloorPositionInsideTheSealOpensTheSameSharedQuestion() {
        GameState state = prepared(); Player player = state.getPlayer(1);
        String session = null;
        for (int[] tile : new int[][]{{6, 22}, {6, 23}, {6, 24}, {7, 23}}) {
            player.row = tile[0]; player.col = tile[1];
            var result = state.interact(1);
            assertEquals("FINAL_OPEN", result.status());
            if (session == null) session = result.finale().sessionId();
            assertEquals(session, result.finale().sessionId());
            assertEquals(0, result.finale().completed());
        }
    }

    @Test public void outerCourtyardExplainsTheCircleAndFixedPointOffsetsMatchItsBoundary() {
        GameState state = prepared(); Player player = state.getPlayer(1);
        player.row = 5; player.col = 23;
        assertEquals("FINAL_AREA", state.interact(1).status());
        assertTrue(state.interact(1).text().contains("golden circle"));
        assertNull(state.finalSnapshot());
        player.row = 7; player.col = 24;
        assertEquals("FINAL_AREA", state.interact(1).status());
        player.offsetX = -400;
        assertEquals("FINAL_OPEN", state.interact(1).status());
    }

    @Test public void widerInteractionStillRequiresBothRoutesAndConnectedPlayers() {
        GameState state = new GameState(); Player player = state.addPlayer("A"); state.addPlayer("B");
        player.row = 6; player.col = 22;
        assertEquals("NOT_READY", state.interact(1).status());
        state = prepared(); player = state.getPlayer(1); player.col = 22;
        state.setConnected(2, false);
        assertEquals("NOT_READY", state.interact(1).status());
        assertNull(state.finalSnapshot());
    }

    @Test public void realServerOpensFromTheCircleBesideTheOldFTile() throws Exception {
        try (HostedServer host = HostedServer.start(0, false);
             NetTestClient a = new NetTestClient(host.port());
             NetTestClient b = new NetTestClient(host.port())) {
            a.send("JOIN A"); a.until("SESSION "); b.send("JOIN B"); b.until("SESSION ");
            a.send("READY"); b.send("READY"); a.until("START"); b.until("START");
            host.server().getState().prepareDevelopmentFinale();
            Player player = host.server().getState().getPlayer(1); player.col = 22;
            a.send("INTERACT");
            String question = a.until("FINAL_PUZZLE ");
            assertEquals(question, b.until("FINAL_PUZZLE "));
            assertEquals("0", question.split(" ")[3]);
        }
    }

    @Test public void clickMatchesBothLegacyAndOffsetFreeCameraAndRejectsTheRim() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            MazePanel maze = new MazePanel(); maze.setSize(500, 500);
            maze.setView(7, 23, "...../..F../...../...../....."); maze.setCentre(6, 23);
            assertTrue(maze.finalCircleAt(250, 180));
            assertFalse(maze.finalCircleAt(20, 450));
            maze.setMotion(true, 1, 7, 23, 340, 0, PlayerFacing.DOWN, 1, "SNAP");
            assertTrue(maze.finalCircleAt(208, 163));
            assertFalse(maze.finalCircleAt(250, 340));
            assertFalse(maze.finalCircleAt(5, 5));
            maze.clearCentre(); assertFalse(maze.finalCircleAt(208, 163));
            maze.stopMotion();
        });
    }

    @Test public void circleClickUsesInteractAndObeysPauseWhileThePromptCoversTheCourtyard() throws Exception {
        MenuUiTest.RecordingClient client = new MenuUiTest.RecordingClient();
        GamePanel[] game = new GamePanel[1];
        SwingUtilities.invokeAndWait(() -> game[0] = new GamePanel("A", client));
        try {
            game[0].receive("WELCOME 1 0");
            game[0].receive("VIEW 7 23 ...../..F../...../...../.....");
            game[0].receive("CENTRE 6 23"); client.session().handle("START"); MenuUiTest.flush();
            SwingUtilities.invokeAndWait(() -> {
                MazePanel maze = MenuUiTest.find(game[0], MazePanel.class); maze.setSize(500, 500);
                assertTrue(MenuUiTest.find(game[0], InteractionPrompt.class).available());
                click(maze, 250, 180); assertEquals(1, client.sent.stream().filter("INTERACT"::equals).count());
                click(maze, 20, 450); assertEquals(1, client.sent.stream().filter("INTERACT"::equals).count());
            });
            client.session().handle("PAUSE 30"); MenuUiTest.flush();
            SwingUtilities.invokeAndWait(() -> {
                click(MenuUiTest.find(game[0], MazePanel.class), 250, 180);
                assertEquals(1, client.sent.stream().filter("INTERACT"::equals).count());
            });
        } finally { SwingUtilities.invokeAndWait(game[0]::stop); }
    }

    @Test public void goldSealHasNoUnfilledInteriorAndNeverPaintsUnknownGrass() {
        char[][] view = {"#####".toCharArray(), ".....".toCharArray(), "..F..".toCharArray(),
                ".....".toCharArray(), ".....".toCharArray()};
        BufferedImage image = new BufferedImage(400, 400, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        CentreGroundRenderer.paint(graphics, view, 80, 2, 2); graphics.dispose();
        for (int y = 170; y < 270; y++) for (int x = 130; x < 270; x++) {
            double dx = (x - 200.0) / 100, dy = (y - 224.0) / 65;
            if (dx * dx + dy * dy < .9) assertEquals(255, image.getRGB(x, y) >>> 24);
        }
        for (int y = 0; y < 80; y++) for (int x = 0; x < 400; x++) {
            assertEquals(0, image.getRGB(x, y) >>> 24);
        }
        assertEquals(0, image.getRGB(20, 350) >>> 24);
    }

    private static void click(MazePanel maze, int x, int y) {
        MouseEvent event = new MouseEvent(maze, MouseEvent.MOUSE_PRESSED, 0, 0, x, y,
                1, false, MouseEvent.BUTTON1);
        for (var listener : maze.getMouseListeners()) listener.mousePressed(event);
    }
}
