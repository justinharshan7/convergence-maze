package com.convergence.server;

import com.convergence.common.Protocol;

/** OWNER: Networking. Server launch options; development flags are not gameplay configuration. */
record ServerOptions(int port, boolean devShortcuts) {

    // Preserve the optional port argument while requiring an explicit development flag.

    static ServerOptions parse(String[] args) {
        int port = Protocol.PORT;
        boolean hasPort = false, devShortcuts = false;
        for (String arg : args) {
            if (arg.equals("--dev-shortcuts") && !devShortcuts) {
                devShortcuts = true;
            } else if (arg.matches("[0-9]+") && !hasPort) {
                port = Integer.parseInt(arg);
                hasPort = true;
            } else {
                throw new IllegalArgumentException("Usage: GameServer [port] [--dev-shortcuts]");
            }
        }
        if (port > 65535) throw new IllegalArgumentException("Port must be 0-65535");
        return new ServerOptions(port, devShortcuts);
    }
}
