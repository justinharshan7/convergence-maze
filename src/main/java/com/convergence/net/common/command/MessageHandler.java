package com.convergence.net.common.command;

import com.convergence.net.common.NetMessage;

/**
 * OWNER: Rathishan M. (networking).
 * COMMAND pattern: one handler object per protocol command.
 * C is the context the handler needs, for example the player who sent the line.
 */
@FunctionalInterface
public interface MessageHandler<C> {
    void handle(C context, NetMessage message);
}
