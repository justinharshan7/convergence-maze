package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.net.common.ConnectionException;
import com.convergence.net.common.NetError;
import com.convergence.net.server.host.HostedServer;
import org.junit.Test;
import javax.swing.SwingUtilities;
import static org.junit.Assert.*;

/** Regression for a rejection disappearing when a late connection worker finishes. */
public class ConnectionRetryTest {
    @Test public void lateCompletionPreservesFullGameErrorAndRetryClearsIt() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            ConnectionScreen screen = new ConnectionScreen("127.0.0.1", "A", request -> {}, () -> {});
            screen.busy(true);
            screen.error(NetError.GAME_FULL);
            String error = screen.status.getText();
            screen.busy(false);
            assertEquals(error, screen.status.getText());
            assertTrue(error.contains("Play Again"));
            assertTrue(screen.host.isEnabled()); assertTrue(screen.join.isEnabled());
            assertTrue(screen.status.getLineWrap()); assertTrue(screen.status.getWrapStyleWord());
            screen.busy(true);
            assertEquals("Connecting…", screen.status.getText());
            screen.busy(false);
            assertTrue(screen.status.getText().contains("Wi-Fi"));
            screen.error(NetError.PORT_IN_USE);
            screen.reset();
            assertTrue(screen.status.getText().contains("Wi-Fi"));
        });
    }

    @Test public void silenceAndRejectionCannotBeMistakenForAJoinedGame() throws Exception {
        ConnectionHandshake silent = new ConnectionHandshake();
        try { silent.await(20); fail("Silent peer was accepted"); }
        catch (ConnectionException e) { assertEquals(NetError.TIMEOUT, e.error()); }
        ConnectionHandshake full = new ConnectionHandshake();
        full.onConnectionError(NetError.GAME_FULL);
        try { full.await(100); fail("Rejected player was accepted"); }
        catch (ConnectionException e) { assertEquals(NetError.GAME_FULL, e.error()); }
    }

    @Test public void realFullServerRejectsJoinClearlyAndTheErrorSurvivesCompletion() throws Exception {
        try (HostedServer host = HostedServer.start(0, false)) {
            NetworkClient a = new NetworkClient(), b = new NetworkClient(), third = new NetworkClient();
            try {
                join(a, host.port(), "A"); join(b, host.port(), "B");
                ConnectionHandshake handshake = new ConnectionHandshake();
                third.session().addListener(handshake);
                third.connect("127.0.0.1", host.port(), line -> {}, () -> {});
                third.send("JOIN C");
                try { handshake.await(3000); fail("Full server accepted third player"); }
                catch (ConnectionException error) {
                    assertEquals(NetError.GAME_FULL, error.error());
                    SwingUtilities.invokeAndWait(() -> {
                        ConnectionScreen screen = new ConnectionScreen("127.0.0.1", "C", request -> {}, () -> {});
                        screen.error(error.error()); screen.busy(false);
                        assertTrue(screen.status.getText().contains("full"));
                    });
                }
            } finally { a.close(); b.close(); third.close(); }
        }
    }

    @Test public void aTimedOutHostedRoundCanBeClosedAndHostedAgainOnTheSamePort() throws Exception {
        HostedServer first = HostedServer.start(0, false);
        int port = first.port();
        NetworkClient a = new NetworkClient(), b = new NetworkClient();
        java.util.concurrent.CountDownLatch started = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch ended = new java.util.concurrent.CountDownLatch(1);
        a.session().addListener(new com.convergence.net.client.NetEventListener() {
            @Override public void onRoundStarted() { started.countDown(); }
            @Override public void onRoundEnded(com.convergence.net.common.RoundOutcome outcome) {
                ended.countDown();
            }
        });
        try {
            join(a, port, "A"); join(b, port, "B");
            a.session().ready(); b.session().ready();
            assertTrue(started.await(3, java.util.concurrent.TimeUnit.SECONDS));
            first.server().getTimer().subtract(1200);
            assertTrue(ended.await(3, java.util.concurrent.TimeUnit.SECONDS));
            a.close(); b.close();
            java.util.concurrent.CompletableFuture.runAsync(first::stop).get(3,
                    java.util.concurrent.TimeUnit.SECONDS);
            try (HostedServer next = HostedServer.start(port, false)) {
                NetworkClient fresh = new NetworkClient();
                try {
                    join(fresh, next.port(), "Fresh");
                    assertEquals(1200, next.server().getTimer().getSecondsLeft());
                    assertEquals("LOBBY", fresh.session().lobby().phase());
                } finally { fresh.close(); }
            }
        } finally { a.close(); b.close(); first.stop(); }
    }

    private static void join(NetworkClient client, int port, String name) throws Exception {
        ConnectionHandshake handshake = new ConnectionHandshake();
        client.session().addListener(handshake);
        try {
            client.connect("127.0.0.1", port, line -> {}, () -> {});
            client.send("JOIN " + name);
            handshake.await(3000);
        } finally { client.session().removeListener(handshake); }
    }
}
