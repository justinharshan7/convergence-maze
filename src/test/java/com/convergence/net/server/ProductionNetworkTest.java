package com.convergence.net.server;

import com.convergence.net.NetTestClient;
import com.convergence.net.common.ConnectionException;
import com.convergence.net.common.NetError;
import com.convergence.net.server.host.HostedServer;
import org.junit.After;
import org.junit.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * End-to-end tests against the PRODUCTION GameServer + ClientHandler over real TCP sockets
 * (hosted in-process on a free port with short timings): Ready gate, gameplay permissions,
 * pause, token reconnection with restore, recovery expiry, explicit return to lobby and heartbeat.
 */
public class ProductionNetworkTest {

    private HostedServer host;

    private int start(int windowSeconds, long heartbeatTimeoutMillis) throws IOException {
        host = HostedServer.start(0, false,
                new NetworkCoordinator.Options(2, windowSeconds, 1000, 100, heartbeatTimeoutMillis));
        return host.port();
    }

    @After public void stop() {
        if (host != null) host.stop();
    }

    /** Joins A and B, switches both to free movement, presses Ready and waits for START. */
    private NetTestClient[] startedPair(int port) throws Exception {
        NetTestClient a = new NetTestClient(port);
        a.send("JOIN Alice");
        a.until("WELCOME 1 0");
        NetTestClient b = new NetTestClient(port);
        b.send("JOIN Bob");
        b.until("WELCOME 2 1");
        a.send("STEP STOP");
        a.until("MOTION ");
        b.send("STEP STOP");
        b.until("MOTION ");
        a.send("READY");
        b.send("READY");
        assertEquals("START", a.until("START"));
        assertEquals("START", b.until("START"));
        return new NetTestClient[]{a, b};
    }

    private static String tokenOf(NetTestClient client) {
        for (String line : client.seen()) if (line.startsWith("SESSION ")) return line.substring(8);
        throw new AssertionError("no SESSION line");
    }

    @Test public void lobbyBlocksGameplayAndTimerUntilBothPlayersAreReady() throws Exception {
        int port = start(10, 0);
        try (NetTestClient a = new NetTestClient(port); NetTestClient b = new NetTestClient(port)) {
            a.send("JOIN Alice Smith");
            assertEquals("WELCOME 1 0", a.until("WELCOME "));
            assertEquals("TIME 1200", a.until("TIME "));
            assertTrue(a.until("SESSION ").matches("SESSION [0-9a-f]{32}"));
            assertEquals("LOBBY LOBBY CONNECTED EMPTY Alice_Smith -", a.until("LOBBY "));

            // STOP only selects free movement and is allowed; a real step is refused with HOLD.
            a.send("STEP STOP");
            assertTrue(a.until("MOTION ").endsWith(" SNAP"));
            a.send("STEP DOWN");
            assertTrue(a.until("MOTION ").startsWith("MOTION 1 2 3 0 0 DOWN "));
            assertTrue(a.seen().get(a.seen().size() - 1).endsWith(" HOLD"));
            a.send("INTERACT");
            assertEquals("INTERACTION - UNAVAILABLE The round has not started. Both players must press Ready.",
                    a.until("INTERACTION "));
            a.send("ANSWER q7 hello");
            assertTrue(a.until("INTERACTION ").startsWith("INTERACTION q7 UNAVAILABLE "));
            a.send("REQUEST_HINT q7");
            assertTrue(a.until("INTERACTION ").startsWith("INTERACTION q7 UNAVAILABLE "));
            a.send("MOVE DOWN");
            a.expectNone("VIEW ", 300);
            a.expectNone("TIME ", 1300);            // the shared timer has not started

            b.send("JOIN Bob");
            assertEquals("WELCOME 2 1", b.until("WELCOME "));
            assertEquals("LOBBY LOBBY CONNECTED CONNECTED Alice_Smith Bob", b.until("LOBBY "));
            a.send("READY");
            assertEquals("LOBBY LOBBY READY CONNECTED Alice_Smith Bob", b.until("LOBBY "));
            a.send("READY");                        // duplicate: no START, no change
            b.expectNone("START", 400);

            b.send("READY");
            assertEquals("START", a.until("START"));
            assertEquals("START", b.until("START"));
            assertEquals("LOBBY PLAYING CONNECTED CONNECTED Alice_Smith Bob", a.until("LOBBY "));
            assertEquals("TIME 1199", a.until("TIME "));
            Thread.sleep(60);
            a.send("STEP DOWN");
            String step = a.until("MOTION ");
            assertTrue(step, step.startsWith("MOTION 1 2 3 0 120 DOWN ") && step.endsWith(" STEP"));
        }
    }

    @Test public void dropPausesBothAndTokenReconnectRestoresAuthoritativeState() throws Exception {
        int port = start(10, 0);
        NetTestClient[] pair = startedPair(port);
        NetTestClient a = pair[0], b = pair[1];
        String token = tokenOf(a);
        String last = null;
        for (int i = 0; i < 3; i++) {
            Thread.sleep(60);
            a.send("STEP DOWN");
            last = a.until("MOTION ");
        }
        String[] before = last.split(" ");
        a.until("TIME ");
        a.close();                                   // abrupt network drop

        assertEquals("PAUSE 10", b.until("PAUSE "));
        assertEquals("LOBBY PAUSED AWAY CONNECTED Alice Bob", b.until("LOBBY "));
        Thread.sleep(60);
        b.send("STEP DOWN");
        assertTrue(b.until("MOTION ").endsWith(" HOLD"));
        b.send("INTERACT");
        assertEquals("INTERACTION - UNAVAILABLE The game is paused while your partner reconnects.",
                b.until("INTERACTION "));
        b.expectNone("TIME ", 1200);                 // the shared timer is frozen

        try (NetTestClient a2 = new NetTestClient(port)) {
            a2.send("RECONNECT " + token);
            assertEquals("SESSION " + token, a2.until("SESSION "));
            int begin = a2.seen().size();
            a2.until("RESTORE_BEGIN");
            assertEquals("WELCOME 1 0", a2.until("WELCOME "));
            assertTrue(a2.until("VIEW ").startsWith("VIEW " + before[2] + " " + before[3] + " "));
            String[] restored = a2.until("MOTION ").split(" ");
            for (int i = 1; i <= 6; i++) assertEquals("motion field " + i, before[i], restored[i]);
            assertEquals("SNAP", restored[8]);
            int seconds = Integer.parseInt(a2.until("TIME ").substring(5));
            assertTrue(seconds < 1200 && seconds > 1180);
            a2.until("RESTORE_END");
            // Route privacy: nothing about the partner outside the shared centre.
            List<String> batch = a2.seen().subList(begin, a2.seen().size());
            assertFalse(batch.stream().anyMatch(l -> l.startsWith("POS ") || l.startsWith("MOTION 2 ")));

            b.expectNone("RESUME", 300);             // not before the client confirms SYNCED
            a2.send("SYNCED");
            assertEquals("RESUME", b.until("RESUME"));
            assertEquals("RESUME", a2.until("RESUME"));
            int after = Integer.parseInt(b.until("TIME ").substring(5));
            assertTrue("timer continues from the frozen value", after <= seconds && after >= seconds - 2);
            Thread.sleep(60);
            a2.send("STEP DOWN");
            assertTrue(a2.until("MOTION ").endsWith(" STEP"));
        }
        assertFalse(b.seen().stream().anyMatch(l -> l.startsWith("MOTION 1 ") || l.startsWith("POS 1 ")));
        b.close();
    }

    @Test public void unknownTokensAndStaleConnectionsAreRejected() throws Exception {
        int port = start(10, 0);
        NetTestClient[] pair = startedPair(port);
        try (NetTestClient forged = new NetTestClient(port); NetTestClient twin = new NetTestClient(port)) {
            forged.send("RECONNECT 0123456789abcdef0123456789abcdef");
            assertEquals("RECONNECT_FAILED UNKNOWN", forged.until("RECONNECT_FAILED"));
            assertTrue(forged.closedWithin(1000));
            twin.send("RECONNECT " + tokenOf(pair[0]));   // A is still connected
            assertEquals("RECONNECT_FAILED BUSY", twin.until("RECONNECT_FAILED"));
            assertTrue(twin.closedWithin(1000));
        }
        pair[1].expectNone("PAUSE", 300);                // nothing happened to the real players
        pair[0].close();
        pair[1].close();
    }

    @Test public void expiredRecoveryEndsRoundAndOnlyAnExplicitReturnStartsAFreshLobby() throws Exception {
        int port = start(2, 0);
        NetTestClient[] pair = startedPair(port);
        NetTestClient a = pair[0], b = pair[1];
        String bToken = tokenOf(b);
        b.close();
        assertEquals("PAUSE 2", a.until("PAUSE "));
        assertEquals("ROUND_END RECOVERY_FAILED", a.until("ROUND_END "));
        assertEquals("LOBBY ENDED CONNECTED AWAY Alice Bob", a.until("LOBBY "));
        Thread.sleep(60);
        a.send("STEP DOWN");
        a.expectNone("MOTION ", 300);                  // ended: silent, as after LOSE
        a.expectNone("RESTART", 800);                  // never returns to the lobby on its own

        a.send("RETURN_LOBBY");
        assertEquals("RESTART LOBBY", a.until("RESTART"));
        assertEquals("WELCOME 1 0", a.until("WELCOME "));
        assertEquals("TIME 1200", a.until("TIME "));
        assertEquals("LOBBY LOBBY CONNECTED AWAY Alice Bob", a.until("LOBBY LOBBY"));
        a.send("READY");
        assertEquals("LOBBY LOBBY READY AWAY Alice Bob", a.until("LOBBY "));
        a.expectNone("START", 300);

        try (NetTestClient b2 = new NetTestClient(port)) {      // late return still works in the lobby
            b2.send("RECONNECT " + bToken);
            b2.until("RESTORE_END");
            assertEquals("LOBBY LOBBY READY CONNECTED Alice Bob", a.until("LOBBY "));
            b2.send("READY");
            assertEquals("START", a.until("START"));
            assertEquals("START", b2.until("START"));
        }
        a.close();
    }

    @Test public void heartbeatPingsAndDropsAClientThatStopsReplying() throws Exception {
        int port = start(10, 600);
        NetTestClient[] pair = startedPair(port);
        NetTestClient a = pair[0], b = pair[1];
        b.autoPong(false);
        boolean bClosed = false;
        long end = System.currentTimeMillis() + 5000;
        while (!bClosed && System.currentTimeMillis() < end) {
            a.expectNone("NOTHING", 100);            // A keeps reading, so it keeps answering PING
            bClosed = b.closedWithin(50);
        }
        assertTrue("silent client is disconnected", bClosed);
        assertEquals("PAUSE 10", seenOrUntil(a, "PAUSE "));
        assertEquals("a replying client stays connected", "LOBBY PAUSED CONNECTED AWAY Alice Bob",
                seenOrUntil(a, "LOBBY PAUSED"));
        assertTrue("latency is measured", a.seen().stream()
                .anyMatch(l -> l.startsWith("PING ") && !l.endsWith(" -1")));
        a.close();
    }

    private static String seenOrUntil(NetTestClient client, String prefix) throws IOException {
        for (String line : client.seen()) if (line.startsWith(prefix)) return line;
        return client.until(prefix);
    }

    @Test public void hostingOnABusyPortGivesAClearError() throws Exception {
        int port = start(10, 0);
        assertNotNull(host.lanAddress());
        try {
            HostedServer second = HostedServer.start(port, false);
            second.stop();
            fail("second server bound a busy port");
        } catch (ConnectionException e) {
            assertEquals(NetError.PORT_IN_USE, e.error());
        }
    }
}
