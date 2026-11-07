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

    @Test public void unknownDuplicateAndInvalidOptionsFailRatherThanEnableSilently() {
        for (String[] args : new String[][]{{"--dev"}, {"--dev-shortcuts=true"},
                {"--dev-shortcuts", "--dev-shortcuts"}, {"0", "5000"}, {"65536"}, {"-1"}}) {
            try { ServerOptions.parse(args); fail("Accepted invalid launch arguments"); }
            catch (IllegalArgumentException expected) { assertNotNull(expected.getMessage()); }
        }
    }
}
