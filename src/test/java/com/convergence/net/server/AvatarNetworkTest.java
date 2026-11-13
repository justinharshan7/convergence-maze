package com.convergence.net.server;

import com.convergence.net.NetTestClient;
import com.convergence.net.server.host.HostedServer;
import org.junit.Test;
import static org.junit.Assert.*;

/** Real production sockets: appearance stays session-owned, separate from route allocation. */
public class AvatarNetworkTest {
    @Test public void selectedAvatarsAreValidatedSharedRecoveredAndRetainedForPlayAgain() throws Exception {
        try (HostedServer host = HostedServer.start(0, false,
                new NetworkCoordinator.Options(2, 30, 1000, 100, 0));
             NetTestClient a = new NetTestClient(host.port());
             NetTestClient b = new NetTestClient(host.port())) {
            b.send("SELECT_AVATAR 2"); b.expectNone("AVATAR ", 100);
            a.send("JOIN Alice"); a.until("SESSION ");
            a.send("SELECT_AVATAR 2"); assertEquals("AVATAR 1 0 2", a.until("AVATAR 1 "));
            b.send("JOIN Bob"); String token = b.until("SESSION ").split(" ")[1];
            b.send("SELECT_AVATAR 0");
            assertEquals("AVATAR 2 1 0", b.until("AVATAR 2 1 0"));
            assertEquals("AVATAR 2 1 0", a.until("AVATAR 2 1 0"));
            for (String invalid : new String[]{"-1", "3", "bad"}) {
                a.send("SELECT_AVATAR " + invalid);
                assertTrue(a.until("INTERACTION ").contains(" INVALID "));
            }
            assertEquals(2, host.server().net().sessions().get(0).avatar());
            a.send("READY"); b.send("READY"); a.until("START"); b.until("START");
            a.send("SELECT_AVATAR 1");
            assertTrue(a.until("INTERACTION ").contains(" UNAVAILABLE "));
            b.close(); a.until("PAUSE ");
            try (NetTestClient recovered = new NetTestClient(host.port())) {
                recovered.send("RECONNECT " + token);
                assertEquals("AVATAR 1 0 2", recovered.until("AVATAR 1 "));
                assertEquals("AVATAR 2 1 0", recovered.until("AVATAR 2 "));
                recovered.until("RESTORE_END"); recovered.send("SYNCED"); a.until("RESUME");
                host.server().getTimer().subtract(1200); a.until("ROUND_END ");
                a.send("RETURN_LOBBY"); a.until("LOBBY LOBBY");
                assertEquals(2, host.server().net().sessions().get(0).avatar());
                assertEquals(0, host.server().net().sessions().get(1).avatar());
                a.send("SELECT_AVATAR 1");
                assertEquals("AVATAR 1 0 1", a.until("AVATAR 1 0 1"));
            }
        }
    }

    @Test public void duplicateSelectionIsRejectedAndAlternativeCanBeChosen() throws Exception {
        try (HostedServer host = HostedServer.start(0, false);
             NetTestClient a = new NetTestClient(host.port());
             NetTestClient b = new NetTestClient(host.port())) {
            a.send("JOIN A"); a.until("SESSION "); b.send("JOIN B"); b.until("SESSION ");
            a.send("SELECT_AVATAR 2"); a.until("AVATAR 1 0 2");
            b.send("SELECT_AVATAR 2"); b.until("INTERACTION - AVATAR_TAKEN ");
            assertNotEquals(host.server().net().sessions().get(0).avatar(),
                    host.server().net().sessions().get(1).avatar());
            b.send("SELECT_AVATAR 0"); b.until("AVATAR 2 1 0");
            a.send("READY"); b.send("READY"); a.until("START"); b.until("START");
            assertEquals(2, host.server().net().sessions().get(0).avatar());
            assertEquals(0, host.server().net().sessions().get(1).avatar());
        }
    }

    @Test public void lateJoiningDefaultCannotDuplicateAnEarlierChoice() throws Exception {
        try (HostedServer host = HostedServer.start(0, false);
             NetTestClient a = new NetTestClient(host.port());
             NetTestClient b = new NetTestClient(host.port())) {
            a.send("JOIN A"); a.until("SESSION ");
            a.send("SELECT_AVATAR 1"); a.until("AVATAR 1 0 1");
            b.send("JOIN B"); b.until("SESSION ");
            a.until("AVATAR 2 1 0");
            assertEquals(1, host.server().net().sessions().get(0).avatar());
            assertEquals(0, host.server().net().sessions().get(1).avatar());
        }
    }
}
