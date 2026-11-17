package com.convergence.net.client;

import com.convergence.client.networking.NetworkClient;
import com.convergence.net.NetTestClient;
import com.convergence.net.client.connect.FixedIntervalRetry;
import com.convergence.net.client.connect.SocketConnector;
import com.convergence.net.common.ConnectionException;
import com.convergence.net.common.LobbyState;
import com.convergence.net.common.NetError;
import com.convergence.net.server.NetworkCoordinator;
import com.convergence.net.server.host.HostedServer;
import org.junit.After;
import org.junit.Test;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** The production NetworkClient against the production GameServer over real sockets. */
public class ProductionClientTest {

    private HostedServer host;

    @After public void stop() {
        if (host != null) host.stop();
    }

    /** Records listener callbacks as short strings and lets a test wait for one. */
    private static final class Recorder implements NetEventListener {
        final List<String> events = new CopyOnWriteArrayList<>();

        void add(String event) {
            synchronized (this) { events.add(event); notifyAll(); }
        }

        synchronized void await(String event) throws InterruptedException {
            long end = System.currentTimeMillis() + 8000;
            while (!events.contains(event)) {
                long left = end - System.currentTimeMillis();
                if (left <= 0) fail("No '" + event + "' event. Got " + events);
                wait(left);
            }
        }

        @Override public void onConnected(int id, int team) { add("connected " + id + " " + team); }
        @Override public void onConnectionError(NetError e) { add("error " + e); }
        @Override public void onLobby(LobbyState s) { add("lobby " + s.phase()); }
        @Override public void onRoundStarted() { add("started"); }
        @Override public void onPaused(int s) { add("paused"); }
        @Override public void onRecovering(int attempt, int s) { add("recovering"); }
        @Override public void onReconnected() { add("reconnected"); }
        @Override public void onRestoreFinished() { add("restored"); }
        @Override public void onResumed() { add("resumed"); }
    }

    @Test public void dropIsRecoveredAutomaticallyAndTheGameResumes() throws Exception {
        host = HostedServer.start(0, false, new NetworkCoordinator.Options(2, 10, 1000, 100, 0));
        int port = host.port();
        NetworkClient client = new NetworkClient(new FixedIntervalRetry(8000, 100), 3000);
        Recorder recorder = new Recorder();
        client.session().addListener(recorder);
        BlockingQueue<String> gameLines = new LinkedBlockingQueue<>();
        AtomicInteger disconnects = new AtomicInteger();
        client.connect("127.0.0.1", port, gameLines::add, disconnects::incrementAndGet);
        client.send("JOIN Alice");
        recorder.await("connected 1 0");

        try (NetTestClient b = new NetTestClient(port)) {
            b.send("JOIN Bob");
            b.until("WELCOME 2 1");
            client.session().ready();
            b.send("READY");
            b.until("START");
            recorder.await("started");

            host.server().closeConnection(1);         // the network drops Alice's connection
            assertEquals("PAUSE 10", b.until("PAUSE "));
            assertEquals("RESUME", b.until("RESUME")); // reconnect + restore + automatic SYNCED
            recorder.await("reconnected");
            recorder.await("restored");
            recorder.await("resumed");
        } finally {
            client.close();
        }
        assertEquals("onDisconnect only runs when recovery fails", 0, disconnects.get());
        List<String> lines = List.copyOf(gameLines);
        assertEquals("WELCOME again inside the restore", 2,
                lines.stream().filter(l -> l.equals("WELCOME 1 0")).count());
        assertFalse("network-only lines never reach the game window", lines.stream().anyMatch(l ->
                l.startsWith("PING") || l.startsWith("SESSION") || l.startsWith("RESTORE_")));
    }

    @Test public void aThirdPlayerGetsGameFullAndDoesNotRetry() throws Exception {
        host = HostedServer.start(0, false);
        int port = host.port();
        try (NetTestClient a = new NetTestClient(port); NetTestClient b = new NetTestClient(port)) {
            a.send("JOIN A");
            a.until("WELCOME");
            b.send("JOIN B");
            b.until("WELCOME");
            NetworkClient third = new NetworkClient();
            Recorder recorder = new Recorder();
            third.session().addListener(recorder);
            CountDownLatch gone = new CountDownLatch(1);
            third.connect("127.0.0.1", port, line -> { }, gone::countDown);
            third.send("JOIN C");
            recorder.await("error " + NetError.GAME_FULL);
            assertTrue(gone.await(5, TimeUnit.SECONDS));
            assertFalse(recorder.events.contains("recovering"));
        }
    }

    @Test public void silentServerIsDetectedByTheClientReadTimeout() throws Exception {
        try (ServerSocket silent = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            Thread acceptor = new Thread(() -> {
                try (Socket ignored = silent.accept()) {
                    Thread.sleep(4000);                // accepts but never sends anything
                } catch (Exception e) {
                    // test finished
                }
            });
            acceptor.setDaemon(true);
            acceptor.start();
            NetworkClient client = new NetworkClient(new FixedIntervalRetry(500, 100), 400);
            Recorder recorder = new Recorder();
            client.session().addListener(recorder);
            CountDownLatch gone = new CountDownLatch(1);
            client.connect("127.0.0.1", silent.getLocalPort(), line -> { }, gone::countDown);
            assertTrue("missed heartbeats end the connection", gone.await(5, TimeUnit.SECONDS));
            recorder.await("error " + NetError.CONNECTION_LOST);
        }
    }

    @Test public void connectionFailuresHaveClearErrorTypes() throws Exception {
        int closedPort;
        try (ServerSocket probe = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            closedPort = probe.getLocalPort();
        }
        try {
            SocketConnector.open("127.0.0.1", closedPort, 2000);
            fail("connected to a closed port");
        } catch (ConnectionException e) {
            assertEquals(NetError.REFUSED, e.error());
        }
        try {
            SocketConnector.open("no-such-host.invalid", 5000, 2000);
            fail("resolved an invalid host");
        } catch (ConnectionException e) {
            assertEquals(NetError.UNKNOWN_HOST, e.error());
        }
        try {
            SocketConnector.open(" ", 5000, 2000);
            fail("accepted an empty address");
        } catch (ConnectionException e) {
            assertEquals(NetError.UNKNOWN_HOST, e.error());
        }
    }
}
