package com.convergence.net.common.command;

import com.convergence.net.common.NetMessage;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * OWNER: Rathishan M. (networking).
 * COMMAND pattern: maps a command name (READY, ...) to its handler instead of a long switch.
 * Thread-safe, because every client thread may dispatch at the same time.
 */
public final class CommandDispatcher<C> {

    private final Map<String, MessageHandler<C>> handlers = new ConcurrentHashMap<>();

    /** Registers the handler for one command. Returns this, so calls can be chained. */
    public CommandDispatcher<C> on(String command, MessageHandler<C> handler) {
        if (command == null || command.isBlank() || handler == null) {
            throw new IllegalArgumentException("A command needs a name and a handler");
        }
        handlers.put(command, handler);
        return this;
    }

    public boolean knows(String command) { return handlers.containsKey(command); }

    /** Runs the handler for this message. Returns false if no handler is registered for it. */
    public boolean dispatch(C context, NetMessage message) {
        MessageHandler<C> handler = handlers.get(message.command());
        if (handler == null) return false;
        handler.handle(context, message);
        return true;
    }
}
