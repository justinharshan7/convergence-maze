package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.net.NetTestClient;
import com.convergence.net.client.NetEventListener;
import com.convergence.net.client.connect.FixedIntervalRetry;
import com.convergence.net.common.RoundOutcome;
import com.convergence.net.server.NetworkCoordinator;
import com.convergence.net.server.host.HostedServer;
import org.junit.Test;
import javax.swing.SwingUtilities;
import java.util.concurrent.*;
import static org.junit.Assert.*;

/** Real sockets plus the real panel listeners: restore must repair missed lifecycle events. */
public class RecoveryLifecycleTest {
    @Test public void offlineClientMissingPlayAgainCanReadyAndInteractInTheNewRound() throws Exception {
        CountDownLatch recovering = new CountDownLatch(1), allowReconnect = new CountDownLatch(1);
        NetworkClient client = new NetworkClient(new FixedIntervalRetry(10000, 20), 10000);
        BlockingQueue<String> messages = new LinkedBlockingQueue<>();
        GamePanel[] game = new GamePanel[1];
        client.session().addListener(new NetEventListener() {
            @Override public void onRecovering(int attempt, int seconds) {
                recovering.countDown();
                try {
                    if (!allowReconnect.await(5, TimeUnit.SECONDS)) {
                        throw new AssertionError("Test did not release reconnect");
                    }
                } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }
        });
        try (HostedServer host = HostedServer.start(0, false,
                new NetworkCoordinator.Options(2, 30, 1000, 100, 0));
             NetTestClient partner = new NetTestClient(host.port())) {
            try {
                SwingUtilities.invokeAndWait(() -> game[0] = new GamePanel("A", client));
                client.connect("127.0.0.1", host.port(), line -> {
                    game[0].receive(line); messages.add(line);
                }, () -> {});
                client.send("JOIN A"); until(messages, "WELCOME 1 0");
                partner.send("JOIN B"); partner.until("SESSION ");
                until(messages, "LOBBY LOBBY CONNECTED CONNECTED");
                client.session().ready(); partner.send("READY");
                until(messages, "START"); partner.until("START");
                host.server().getTimer().subtract(1200);
                until(messages, "ROUND_END LOSE"); MenuUiTest.flush();
                host.server().closeConnection(1);
                assertTrue(recovering.await(5, TimeUnit.SECONDS));
                partner.until("LOBBY ENDED AWAY CONNECTED");
                partner.send("RETURN_LOBBY");
                partner.until("LOBBY LOBBY AWAY CONNECTED");
                allowReconnect.countDown();

                until(messages, "RESTART LOBBY");
                until(messages, "WELCOME 1 0");
                until(messages, "LOBBY LOBBY CONNECTED CONNECTED");
                MenuUiTest.flush();
                client.session().ready(); partner.send("READY");
                until(messages, "START"); partner.until("START"); MenuUiTest.flush();
                MenuUiTest.pressE(game[0]);
                assertTrue(until(messages, "INTERACTION ").contains(" EMPTY "));
                int seconds = host.server().getTimer().getSecondsLeft();
                assertTrue("fresh countdown is running", seconds <= 1200 && seconds > 1190);
            } finally {
                allowReconnect.countDown();
                client.close();
                if (game[0] != null) SwingUtilities.invokeAndWait(game[0]::stop);
            }
        }
    }

    @Test public void endedRecoveryReplaysEachAuthoritativeOutcomeBeforeLobbyEnded() throws Exception {
        for (RoundOutcome outcome : RoundOutcome.values()) {
            try (HostedServer host = HostedServer.start(0, false,
                    new NetworkCoordinator.Options(2, 30, 1000, 100, 0));
                 NetTestClient a = new NetTestClient(host.port());
                 NetTestClient b = new NetTestClient(host.port())) {
                a.send("JOIN A"); String token = a.until("SESSION ").substring(8);
                b.send("JOIN B"); b.until("SESSION ");
                a.send("READY"); b.send("READY"); a.until("START"); b.until("START");

                // Exercise the network facade's outcome contract independently of the game rules.

                host.server().net().roundEnded(outcome);
                a.until("ROUND_END " + outcome); b.until("ROUND_END " + outcome);
                a.close(); b.until("LOBBY ENDED AWAY CONNECTED");
                try (NetTestClient restored = new NetTestClient(host.port())) {
                    restored.send("RECONNECT " + token);
                    restored.until("RESTORE_END");
                    restored.until("ROUND_END " + outcome);
                    restored.until("LOBBY ENDED");
                    assertTrue(restored.seen().indexOf("RESTORE_END")
                            < restored.seen().indexOf("ROUND_END " + outcome));
                    assertFalse(restored.seen().contains("RESTART LOBBY"));
                }
            }
        }
    }

    private static String until(BlockingQueue<String> messages, String... prefixes) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
        while (System.nanoTime() < deadline) {
            String line = messages.poll(100, TimeUnit.MILLISECONDS);
            if (line != null) for (String prefix : prefixes) if (line.startsWith(prefix)) return line;
        }
        throw new AssertionError("Timed out waiting for " + java.util.Arrays.toString(prefixes));
    }
}
