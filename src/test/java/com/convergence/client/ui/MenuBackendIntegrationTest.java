package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.common.Protocol;
import com.convergence.net.server.host.HostedServer;
import org.junit.Test;
import javax.swing.SwingUtilities;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;

/** Exercises the real UI lifecycle listener against the production socket backend, without a display. */
public class MenuBackendIntegrationTest {
    @Test public void readyLossAndPlayAgainResetTheSameGamePanelForANewRound() throws Exception {
        HostedServer host = HostedServer.start(0, false);
        NetworkClient a = new NetworkClient(), b = new NetworkClient();
        BlockingQueue<String> messages = new LinkedBlockingQueue<>();
        GamePanel[] panel = new GamePanel[1];
        try {
            SwingUtilities.invokeAndWait(() -> panel[0] = new GamePanel("A", a));
            a.connect("127.0.0.1", host.port(), line -> {
                panel[0].receive(line); messages.add(line);
            }, () -> {});
            b.connect("127.0.0.1", host.port(), line -> {}, () -> {});
            a.send("JOIN A"); b.send("JOIN B");
            until(messages, "LOBBY LOBBY CONNECTED CONNECTED");
            a.session().ready(); b.session().ready(); until(messages, "START");
            MenuUiTest.flush();
            assertEquals("PLAYING", host.server().net().phase().name());
            host.server().getTimer().subtract(1200);
            until(messages, "ROUND_END LOSE"); MenuUiTest.flush();
            a.session().returnToLobby();
            until(messages, "RESTART LOBBY");
            until(messages, "LOBBY LOBBY CONNECTED CONNECTED"); MenuUiTest.flush();
            assertFalse(host.server().getState().isWon());
            assertEquals(1200, host.server().getTimer().getSecondsLeft());
            a.session().ready(); b.session().ready(); until(messages, "START"); MenuUiTest.flush();
            MenuUiTest.pressE(panel[0]);
            String response = until(messages, Protocol.INTERACTION + " ");
            assertFalse(response.contains("FINISHED"));
            assertEquals("PLAYING", host.server().net().phase().name());
        } finally {
            a.close(); b.close();
            if (panel[0] != null) SwingUtilities.invokeAndWait(panel[0]::stop);
            host.stop();
        }
    }

    private static String until(BlockingQueue<String> lines, String prefix) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
        while (System.nanoTime() < deadline) {
            String line = lines.poll(100, TimeUnit.MILLISECONDS);
            if (line != null && line.startsWith(prefix)) return line;
        }
        throw new AssertionError("Timed out waiting for " + prefix);
    }
}
