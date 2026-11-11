package com.convergence.net.common.command;

import com.convergence.net.common.NetMessage;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CommandDispatcherTest {

    @Test public void runsTheHandlerRegisteredForTheCommand() {
        List<String> seen = new ArrayList<>();
        CommandDispatcher<String> dispatcher = new CommandDispatcher<String>()
                .on("READY", (who, m) -> seen.add(who + " ready"))
                .on("PONG", (who, m) -> seen.add(who + " pong " + m.arg(0)));

        assertTrue(dispatcher.dispatch("A", NetMessage.parse("READY")));
        assertTrue(dispatcher.dispatch("B", NetMessage.parse("PONG 42")));
        assertEquals(List.of("A ready", "B pong 42"), seen);
    }

    @Test public void unknownCommandsAreNotHandled() {
        CommandDispatcher<String> dispatcher = new CommandDispatcher<String>().on("READY", (who, m) -> { });
        assertFalse(dispatcher.dispatch("A", NetMessage.parse("MOVE UP")));
        assertFalse(dispatcher.dispatch("A", NetMessage.parse("")));
        assertTrue(dispatcher.knows("READY"));
        assertFalse(dispatcher.knows("MOVE"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsBlankCommandNames() {
        new CommandDispatcher<String>().on(" ", (who, m) -> { });
    }
}
