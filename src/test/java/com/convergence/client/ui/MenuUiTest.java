package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.net.common.LobbyState;
import com.convergence.net.common.RoundOutcome;
import org.junit.Test;
import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public class MenuUiTest {
    static final class RecordingClient extends NetworkClient {
        final List<String> sent = new ArrayList<>();
        @Override public synchronized void send(String line) { sent.add(line); }
    }

    @Test public void connectionFormsValidateBeforeCallingTheBackend() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<ConnectionScreen.Request> requests = new ArrayList<>();
            ConnectionScreen screen = new ConnectionScreen("", "", requests::add, () -> {});
            screen.join.doClick(); assertTrue(requests.isEmpty());
            screen.name.setText("Harshan"); screen.join.doClick(); assertTrue(requests.isEmpty());
            screen.address.setText("192.168.1.20"); screen.join.doClick();
            assertEquals(new ConnectionScreen.Request(false, "Harshan", "192.168.1.20"),
                    requests.get(0));
            screen.host.doClick(); assertEquals("127.0.0.1", requests.get(1).address());
            assertTrue(requests.get(1).host());
            screen.busy(true); assertFalse(screen.host.isEnabled());
            screen.error("Host unreachable"); assertTrue(screen.join.isEnabled());
            assertEquals("Host unreachable", screen.status.getText());
        });
    }

    @Test public void readyButtonReflectsOnlyThePlayersAuthoritativeSeat() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            int[] calls = {0};
            LobbyScreen screen = new LobbyScreen(() -> calls[0]++, () -> {});
            screen.update(LobbyState.parse("LOBBY LOBBY CONNECTED CONNECTED A B"), 0);
            assertTrue(screen.ready.isEnabled()); screen.ready.doClick();
            assertEquals(1, calls[0]); assertFalse(screen.ready.isEnabled());
            screen.update(LobbyState.parse("LOBBY LOBBY READY CONNECTED A B"), 0);
            assertFalse(screen.ready.isEnabled());
            screen.update(LobbyState.parse("LOBBY PAUSED CONNECTED AWAY A B"), 0);
            assertFalse(screen.ready.isEnabled());
        });
    }

    @Test public void endingRequestsOneServerRestartAndReenablesForTheNextOutcome() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            int[] calls = {0};
            EndScreen screen = new EndScreen(() -> calls[0]++, () -> {}, () -> {});
            screen.outcome(RoundOutcome.WIN);
            screen.again.doClick(); screen.again.doClick(); assertEquals(1, calls[0]);
            screen.outcome(RoundOutcome.LOSE);
            assertTrue(screen.again.isEnabled());
        });
    }

    @Test public void backendPhaseEventsGateEInputAndResumeIt() throws Exception {
        RecordingClient client = new RecordingClient();
        GamePanel[] game = new GamePanel[1];
        SwingUtilities.invokeAndWait(() -> game[0] = new GamePanel("A", client));
        pressE(game[0]); assertFalse(client.sent.contains("INTERACT"));
        client.session().handle("START"); flush();
        pressE(game[0]); assertTrue(client.sent.contains("INTERACT"));
        client.sent.clear(); client.session().handle("PAUSE 30"); flush();
        pressE(game[0]); assertFalse(client.sent.contains("INTERACT"));
        client.session().handle("RESUME"); flush();
        pressE(game[0]); assertTrue(client.sent.contains("INTERACT"));
        SwingUtilities.invokeAndWait(game[0]::stop);
    }

    @Test public void freshRoundClearsVictoryAndAcceptsLowMotionRevisions() throws Exception {
        RecordingClient client = new RecordingClient();
        GamePanel[] game = new GamePanel[1];
        SwingUtilities.invokeAndWait(() -> game[0] = new GamePanel("A", client));
        game[0].receive("WELCOME 1 0");
        game[0].receive("VIEW 2 3 ...../...../...../...../.....");
        game[0].receive("MOTION 1 2 3 340 0 DOWN 99 SNAP"); flush();
        game[0].receive("WIN old Victory"); client.session().handle("ROUND_END WIN"); flush();
        client.session().handle("RESTART LOBBY");
        game[0].receive("WELCOME 1 0");
        game[0].receive("VIEW 2 3 ...../...../...../...../.....");
        game[0].receive("MOTION 1 2 3 -340 0 DOWN 1 SNAP"); flush();
        SwingUtilities.invokeAndWait(() -> {
            MazePanel actual = find(game[0], MazePanel.class);
            MazePanel expected = new MazePanel(); expected.setTeam(0);
            expected.setView(2, 3, "...../...../...../...../.....");
            expected.setMotion(true, 1, 2, 3, -340, 0, PlayerFacing.DOWN, 1, "SNAP");
            assertArrayEquals(pixels(expected), pixels(actual));
            game[0].stop();
        });
    }

    @Test public void restoreDoesNotDuplicateRetainedHintNotifications() throws Exception {
        RecordingClient client = new RecordingClient();
        GamePanel[] game = new GamePanel[1];
        SwingUtilities.invokeAndWait(() -> game[0] = new GamePanel("A", client));
        game[0].receive("HINT At Choice 1, go LEFT."); flush();
        client.session().handle("RESTORE_BEGIN");
        game[0].receive("HINT At Choice 1, go LEFT.");
        client.session().handle("RESTORE_END"); flush();
        SwingUtilities.invokeAndWait(() -> {
            NotificationPanel notices = find(game[0], NotificationPanel.class);
            JTextArea text = find(notices, JTextArea.class);
            assertEquals("[hint] At Choice 1, go LEFT.\n", text.getText());
            game[0].stop();
        });
    }

    @Test public void newRoundsAllowTheSameKeyNumberToSparkleAgain() {
        KeyCollectionEffect effect = new KeyCollectionEffect();
        assertTrue(effect.start(1, 3, 3, 100));
        assertFalse(effect.start(1, 3, 3, 200));
        effect.reset(); assertTrue(effect.start(1, 3, 3, 300));
    }

    @Test public void outcomeTextFitsAtTheMinimumWindowSize() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            EndScreen screen = new EndScreen(() -> {}, () -> {}, () -> {});
            for (RoundOutcome outcome : RoundOutcome.values()) {
                screen.outcome(outcome);
                screen.setSize(944, 680);
                layoutTree(screen);
                checkLabels(screen);
            }
        });
    }

    private static void layoutTree(Container parent) {
        parent.doLayout();
        for (Component child : parent.getComponents()) {
            if (child instanceof Container container) layoutTree(container);
        }
    }

    private static void checkLabels(Container parent) {
        // Hidden loss/replay controls are intentionally absent from the cinematic victory page.
        if (!parent.isVisible()) return;
        for (Component child : parent.getComponents()) {
            if (!child.isVisible()) continue;
            if (child instanceof JLabel label) {
                Insets insets = label.getInsets();
                int available = label.getWidth() - insets.left - insets.right;
                assertTrue("Clipped label: " + label.getText(),
                        label.getFontMetrics(label.getFont()).stringWidth(label.getText()) <= available);
            }
            if (child instanceof Container container) checkLabels(container);
        }
    }

    static void flush() throws Exception { SwingUtilities.invokeAndWait(() -> {}); }

    static void pressE(GamePanel game) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            MazePanel maze = find(game, MazePanel.class);
            KeyEvent event = new KeyEvent(maze, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_E, 'e');
            for (var listener : maze.getKeyListeners()) listener.keyPressed(event);
        });
    }

    static <T> T find(Component component, Class<T> type) {
        if (type.isInstance(component)) return type.cast(component);
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                T result = find(child, type);
                if (result != null) return result;
            }
        }
        return null;
    }

    private static int[] pixels(MazePanel panel) {
        panel.setSize(400, 400);
        BufferedImage image = new BufferedImage(400, 400, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics(); panel.paint(graphics); graphics.dispose();
        return image.getRGB(0, 0, 400, 400, null, 0, 400);
    }
}
