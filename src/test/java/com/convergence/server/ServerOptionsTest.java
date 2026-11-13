package com.convergence.server;

import com.convergence.common.Protocol;
import org.junit.Test;
import static org.junit.Assert.*;

public class ServerOptionsTest {
    @Test public void defaultsAreNormalAndFlagWorksWithEitherPortOrder() {
        assertEquals(new ServerOptions(Protocol.PORT, false), ServerOptions.parse(new String[]{}));
        assertEquals(new ServerOptions(0, false), ServerOptions.parse(new String[]{"0"}));
        assertEquals(new ServerOptions(Protocol.PORT, true),
                ServerOptions.parse(new String[]{"--dev-shortcuts"}));
        for (String[] args : new String[][]{{"0", "--dev-shortcuts"},
                {"--dev-shortcuts", "0"}}) {
            assertEquals(new ServerOptions(0, true), ServerOptions.parse(args));
        }
    }

    @Test public void heartbeatTimeoutDefaultsToTenSecondsAndCanBeChanged() {
        assertEquals(10, ServerOptions.parse(new String[]{}).heartbeatTimeoutSeconds());
        assertEquals(new ServerOptions(0, true, 0),
                ServerOptions.parse(new String[]{"0", "--heartbeat-timeout=0", "--dev-shortcuts"}));
    }

    @Test public void finalePreviewRequiresItsOwnExplicitFlag() {
        assertFalse(ServerOptions.parse(new String[]{}).devFinalePreview());
        assertFalse(ServerOptions.parse(new String[]{"--dev-shortcuts"}).devFinalePreview());
        assertTrue(ServerOptions.parse(new String[]{"--dev-finale-preview"}).devFinalePreview());
        ServerOptions both = ServerOptions.parse(new String[]{"--dev-finale-preview", "--dev-shortcuts"});
        assertTrue(both.devFinalePreview()); assertTrue(both.devShortcuts());
        try {
            ServerOptions.parse(new String[]{"--dev-finale-preview", "--dev-finale-preview"});
            fail("Accepted duplicate preview flag");
        } catch (IllegalArgumentException expected) { }
    }

    @Test public void unknownDuplicateAndInvalidOptionsFailRatherThanEnableSilently() {
        for (String[] args : new String[][]{{"--dev"}, {"--dev-shortcuts=true"},
                {"--dev-shortcuts", "--dev-shortcuts"}, {"0", "5000"}, {"65536"}, {"-1"},
                {"--heartbeat-timeout="}, {"--heartbeat-timeout=-5"},
                {"--heartbeat-timeout=5", "--heartbeat-timeout=6"}}) {
            try { ServerOptions.parse(args); fail("Accepted invalid launch arguments"); }
            catch (IllegalArgumentException expected) { assertNotNull(expected.getMessage()); }
        }
    }
}
