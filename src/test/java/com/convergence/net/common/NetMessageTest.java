package com.convergence.net.common;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class NetMessageTest {

    @Test public void parsesCommandAndArguments() {
        NetMessage m = NetMessage.parse("  LOBBY  1 0 2 ");
        assertEquals("LOBBY", m.command());
        assertEquals(3, m.argCount());
        assertEquals("1", m.arg(0));
        assertEquals(2, m.argInt(2, -1));
        assertEquals("LOBBY 1 0 2", m.toString());
    }

    @Test public void missingOrBadArgumentsUseSafeDefaults() {
        NetMessage m = NetMessage.parse("LOBBY x");
        assertEquals(-1, m.argInt(0, -1));   // not a number
        assertEquals(-1, m.argInt(5, -1));   // missing
        assertEquals("", m.arg(5));
        assertEquals("", m.arg(-1));
    }

    @Test public void nullAndBlankLinesGiveAnEmptyCommand() {
        assertEquals("", NetMessage.parse(null).command());
        assertEquals("", NetMessage.parse("   ").command());
        assertEquals(0, NetMessage.parse("").argCount());
    }

    @Test public void formatBuildsOneLineEvenWithLineBreaks() {
        assertEquals("LOBBY 1 0 2", NetMessage.format("LOBBY", 1, 0, 2));
        assertEquals("READY", NetMessage.format("READY"));
        assertEquals("X a b", NetMessage.format("X", "a\nb"));
        assertEquals("X a b", NetMessage.format("X", "a\r\nb"));
    }
}
