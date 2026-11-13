package com.convergence.server;

import com.convergence.common.Protocol;
import com.convergence.net.common.NetConfig;

/**
 * OWNER: Networking. Server launch options; development flags are not gameplay configuration.
 * Usage: GameServer [port] [--dev-shortcuts] [--heartbeat-timeout=SECONDS] [--dev-finale-preview]
 * --heartbeat-timeout=0 keeps sending PING but never drops silent clients (debugging only).
 */
record ServerOptions(int port, boolean devShortcuts, int heartbeatTimeoutSeconds,
                     boolean devFinalePreview) {

    ServerOptions(int port, boolean devShortcuts, int heartbeatTimeoutSeconds) {
        this(port, devShortcuts, heartbeatTimeoutSeconds, false);
    }

    private static final String HEARTBEAT = "--heartbeat-timeout=";

    ServerOptions(int port, boolean devShortcuts) {
        this(port, devShortcuts, NetConfig.HEARTBEAT_TIMEOUT_MS / 1000);
    }

    // Preserve the optional port argument while requiring an explicit development flag.

    static ServerOptions parse(String[] args) {
        int port = Protocol.PORT;
        int heartbeat = NetConfig.HEARTBEAT_TIMEOUT_MS / 1000;
        boolean hasPort = false, devShortcuts = false, hasHeartbeat = false;
        boolean devFinalePreview = false;
        for (String arg : args) {
            if (arg.equals("--dev-shortcuts") && !devShortcuts) {
                devShortcuts = true;
            } else if (arg.equals("--dev-finale-preview") && !devFinalePreview) {
                devFinalePreview = true;
            } else if (arg.matches("[0-9]+") && !hasPort) {
                port = Integer.parseInt(arg);
                hasPort = true;
            } else if (arg.matches("--heartbeat-timeout=[0-9]{1,4}") && !hasHeartbeat) {
                heartbeat = Integer.parseInt(arg.substring(HEARTBEAT.length()));
                hasHeartbeat = true;
            } else {
                throw new IllegalArgumentException(
                        "Usage: GameServer [port] [--dev-shortcuts] [--heartbeat-timeout=SECONDS] [--dev-finale-preview]");
            }
        }
        if (port > 65535) throw new IllegalArgumentException("Port must be 0-65535");
        return new ServerOptions(port, devShortcuts, heartbeat, devFinalePreview);
    }
}
