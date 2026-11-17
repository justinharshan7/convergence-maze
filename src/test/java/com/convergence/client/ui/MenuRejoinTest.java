package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.net.client.NetEventListener;
import com.convergence.net.common.RoundOutcome;
import com.convergence.net.server.NetworkCoordinator;
import com.convergence.net.server.host.HostedServer;
import org.junit.Test;
import javax.swing.SwingUtilities;
import java.util.concurrent.*;
import static org.junit.Assert.*;

/** Main-menu re-entry reclaims the existing authenticated seat, not a third JOIN. */
public class MenuRejoinTest {
    @Test public void memoryKeepsCredentialsOnlyForTheMatchingAddressAndPlayerName() {
        MenuSessionMemory memory = new MenuSessionMemory(); String token = "a".repeat(32);
        memory.remember(" 127.0.0.1 ", " Anu ", token);
        memory.remember("127.0.0.1", "Anu", null);
        assertEquals(token, memory.tokenFor("127.0.0.1", "Anu"));
        assertNull(memory.tokenFor("192.168.1.2", "Anu"));
        assertNull(memory.tokenFor("127.0.0.1", "Other"));
        assertNull(new MenuSessionMemory().tokenFor("127.0.0.1", "Anu"));
    }

    @Test public void rejoinAfterTimeoutRestoresTheSameSeatThenPlayAgainWorks() throws Exception {
        MenuSessionMemory memory = new MenuSessionMemory();
        NetworkClient a = new NetworkClient(), oldB = new NetworkClient(), returned = new NetworkClient();
        GamePanel[] game = new GamePanel[1];
        BlockingQueue<String> messages = new LinkedBlockingQueue<>();
        try (HostedServer host = host()) {
            try {
                join(a, host.port(), "A", null, line -> {});
                join(oldB, host.port(), "Anu", null, line -> {});
                String token = token(oldB); memory.remember("127.0.0.1", "Anu", token);
                oldB.send("SELECT_AVATAR 2");
                barrier(host);
                start(a, oldB, host);
                host.server().getTimer().subtract(1200); barrier(host);
                assertEquals(RoundOutcome.LOSE, host.server().net().lastOutcome());
                oldB.close(); awaitAway(host, 2);
                SwingUtilities.invokeAndWait(() -> game[0] = new GamePanel("Anu", returned));
                assertTrue(join(returned, host.port(), "Anu", memory.tokenFor("127.0.0.1", "Anu"), line -> {
                    game[0].receive(line); messages.add(line);
                }));
                MenuUiTest.flush();
                assertEquals("ENDED", returned.session().lobby().phase());
                assertEquals(token, token(returned));
                assertEquals(2, host.server().net().sessions().size());
                assertEquals(2, host.server().net().sessions().get(1).avatar());
                assertTrue(messages.stream().anyMatch("WELCOME 2 1"::equals));
                assertTrue(messages.stream().anyMatch("ROUND_END LOSE"::equals));
                assertFalse(messages.contains("FULL"));
                MenuWindow.restartFinishedRoundOnRejoin(true, returned);
                until(messages, "RESTART LOBBY"); until(messages, "LOBBY LOBBY"); MenuUiTest.flush();
                assertEquals("LOBBY", host.server().net().phase().name());
                var freshMaze = com.convergence.game.Maze.load();
                for (int id = 1; id <= 2; id++) {
                    var motion = host.server().getState().motionFor(id);
                    int[] spawn = freshMaze.spawn(id - 1);
                    assertEquals(spawn[0], motion.row());
                    assertEquals(spawn[1], motion.col());
                    assertEquals(0, motion.offsetX());
                    assertEquals(0, motion.offsetY());
                }
                a.session().ready(); returned.session().ready(); until(messages, "START"); MenuUiTest.flush();
                MenuUiTest.pressE(game[0]);
                assertTrue(until(messages, "INTERACTION ").contains(" EMPTY "));
            } finally {
                a.close(); oldB.close(); returned.close();
                if (game[0] != null) SwingUtilities.invokeAndWait(game[0]::stop);
            }
        }
    }

    @Test public void activeRoundRejoinRestoresMotionAndResumesTheNewGamePanel() throws Exception {
        NetworkClient a = new NetworkClient(), oldB = new NetworkClient(), returned = new NetworkClient();
        BlockingQueue<String> messages = new LinkedBlockingQueue<>();
        GamePanel[] game = new GamePanel[1];
        try (HostedServer host = host()) {
            try {
                join(a, host.port(), "A", null, line -> {});
                join(oldB, host.port(), "B", null, line -> {});
                String token = token(oldB); start(a, oldB, host);
                oldB.send("STEP STOP"); oldB.send("STEP DOWN");
                long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
                while (host.server().getState().motionFor(2).offsetY() == 0 && System.nanoTime() < end) {
                    Thread.sleep(10);
                }
                var before = host.server().getState().motionFor(2);
                assertTrue(before.offsetY() > 0);
                oldB.close(); awaitAway(host, 2); barrier(host);
                assertEquals("PAUSED", host.server().net().phase().name());
                SwingUtilities.invokeAndWait(() -> game[0] = new GamePanel("B", returned));
                assertTrue(join(returned, host.port(), "B", token, line -> {
                    game[0].receive(line); messages.add(line);
                }));
                until(messages, "RESUME"); MenuUiTest.flush();
                assertEquals(before.offsetY(), host.server().getState().motionFor(2).offsetY());
                assertEquals("PLAYING", host.server().net().phase().name());
                MenuWindow.restartFinishedRoundOnRejoin(true, returned);
                barrier(host);
                assertEquals("PLAYING", host.server().net().phase().name());
                MenuUiTest.pressE(game[0]);
                assertFalse(until(messages, "INTERACTION ").contains(" UNAVAILABLE "));
                assertFalse(messages.contains("RESTART LOBBY"));
            } finally {
                a.close(); oldB.close(); returned.close();
                if (game[0] != null) SwingUtilities.invokeAndWait(game[0]::stop);
            }
        }
    }

    @Test public void aRestartedServerFallsBackToFreshJoinInsteadOfUsingAnUnknownToken() throws Exception {
        HostedServer first = host(); int port = first.port();
        NetworkClient old = new NetworkClient(); String previousToken;
        try {
            join(old, port, "Anu", null, line -> {}); previousToken = token(old);
        } finally { old.close(); first.stop(); }
        try (HostedServer restarted = HostedServer.start(port, false)) {
            NetworkClient fresh = new NetworkClient();
            try {
                assertFalse(join(fresh, port, "Anu", previousToken, line -> {}));
                assertNotEquals(previousToken, token(fresh));
                assertEquals(1, restarted.server().net().sessions().size());
                assertEquals("LOBBY", fresh.session().lobby().phase());
            } finally { fresh.close(); }
        }
    }

    @Test public void quickRejoinWaitsForTheOldConnectionToDetach() throws Exception {
        try (HostedServer host = host()) {
            NetworkClient old = new NetworkClient(), returned = new NetworkClient();
            ScheduledExecutorService closer = Executors.newSingleThreadScheduledExecutor();
            try {
                join(old, host.port(), "Anu", null, line -> {}); String token = token(old);
                closer.schedule(old::close, 200, TimeUnit.MILLISECONDS);
                assertTrue(join(returned, host.port(), "Anu", token, line -> {}));
                assertEquals(token, token(returned));
                assertEquals(1, host.server().net().sessions().size());
            } finally { old.close(); returned.close(); closer.shutdownNow(); }
        }
    }

    @Test public void returningAfterRecoveryExpiryRestoresTheLossWithoutResumingPlay() throws Exception {
        NetworkClient a = new NetworkClient(), oldB = new NetworkClient(), returned = new NetworkClient();
        BlockingQueue<String> messages = new LinkedBlockingQueue<>();
        CountDownLatch ended = new CountDownLatch(1);
        a.session().addListener(new NetEventListener() {
            @Override public void onRoundEnded(RoundOutcome outcome) {
                if (outcome == RoundOutcome.RECOVERY_FAILED) ended.countDown();
            }
        });
        try (HostedServer host = HostedServer.start(0, false,
                new NetworkCoordinator.Options(2, 1, 50, 100, 0))) {
            try {
                join(a, host.port(), "A", null, line -> {});
                join(oldB, host.port(), "B", null, line -> {});
                String token = token(oldB); start(a, oldB, host);
                oldB.close();
                assertTrue(ended.await(3, TimeUnit.SECONDS));
                assertTrue(join(returned, host.port(), "B", token, messages::add));
                assertEquals("ENDED", returned.session().lobby().phase());
                assertTrue(messages.contains("ROUND_END RECOVERY_FAILED"));
                assertFalse(messages.contains("RESUME"));
                assertEquals(RoundOutcome.RECOVERY_FAILED, host.server().net().lastOutcome());
            } finally { a.close(); oldB.close(); returned.close(); }
        }
    }

    private static HostedServer host() throws Exception {
        return HostedServer.start(0, false, new NetworkCoordinator.Options(2, 30, 1000, 100, 0));
    }

    private static boolean join(NetworkClient client, int port, String name, String token,
                                java.util.function.Consumer<String> messages) throws Exception {
        ConnectionHandshake handshake = new ConnectionHandshake();
        client.session().addListener(handshake);
        try {
            boolean resumed = client.connectPlayer("127.0.0.1", port, name, token, messages, () -> {});
            handshake.await(3000); return resumed;
        } finally { client.session().removeListener(handshake); }
    }

    private static String token(NetworkClient client) throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (client.session().token() == null && System.nanoTime() < end) Thread.sleep(10);
        assertNotNull(client.session().token()); return client.session().token();
    }

    private static void start(NetworkClient a, NetworkClient b, HostedServer host) throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        a.session().addListener(new NetEventListener() {
            @Override public void onRoundStarted() { started.countDown(); }
        });
        a.session().ready(); b.session().ready(); assertTrue(started.await(3, TimeUnit.SECONDS));
        barrier(host);
    }

    private static void awaitAway(HostedServer host, int id) throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (host.server().net().sessions().get(id - 1).isConnected() && System.nanoTime() < end) Thread.sleep(10);
        assertFalse(host.server().net().sessions().get(id - 1).isConnected());
    }

    private static void barrier(HostedServer host) throws Exception {
        assertTrue(host.server().net().awaitIdle(3000));
    }

    private static String until(BlockingQueue<String> messages, String prefix) throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < end) {
            String message = messages.poll(100, TimeUnit.MILLISECONDS);
            if (message != null && message.startsWith(prefix)) return message;
        }
        throw new AssertionError("Missing " + prefix);
    }
}
