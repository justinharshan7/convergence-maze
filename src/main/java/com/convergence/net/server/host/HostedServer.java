package com.convergence.net.server.host;

import com.convergence.net.common.LanAddress;
import com.convergence.net.common.NetConfig;
import com.convergence.net.server.NetworkCoordinator;
import com.convergence.server.GameServer;

import java.io.IOException;

/**
 * OWNER: Rathishan M. (networking).
 * Host Game backend: runs the game server INSIDE the host's program on a background thread.
 *
 *   HostedServer host = HostedServer.start();      // throws ConnectionException(PORT_IN_USE)
 *   String ip = host.lanAddress();                  // show this to the joining player
 *   ... connect the host's own player to "127.0.0.1" with NetworkClient ...
 *   host.stop();                                    // back to the main menu
 */
public final class HostedServer implements AutoCloseable {

    private final GameServer server;
    private final Thread thread;

    private HostedServer(GameServer server) {
        this.server = server;
        this.thread = new Thread(() -> {
            try {
                server.serve();
            } catch (IOException e) {
                System.out.println("Hosted server stopped: " + e.getMessage());
            }
        }, "hosted-server");
        this.thread.setDaemon(true);
    }

    /** Hosts on the standard game port 5000. */
    public static HostedServer start() throws IOException {
        return start(NetConfig.GAME_PORT, false);
    }

    /**
     * Binds the port first (a busy port fails here with a clear error), then serves on a
     * background thread. Port 0 picks a free port (tests).
     */
    public static HostedServer start(int port, boolean devShortcuts) throws IOException {
        return start(port, devShortcuts, NetworkCoordinator.Options.defaults());
    }

    /** Same, with custom network timings (tests use short windows). */
    public static HostedServer start(int port, boolean devShortcuts, NetworkCoordinator.Options options)
            throws IOException {
        GameServer server = new GameServer(port, devShortcuts, options);
        try {
            server.bind();
        } catch (IOException e) {
            server.stop();
            throw e;
        }
        HostedServer hosted = new HostedServer(server);
        hosted.thread.start();
        return hosted;
    }

    /** The port players connect to. */
    public int port() { return server.port(); }

    /** This computer's LAN IPv4 address for the joining player (127.0.0.1 without a network). */
    public String lanAddress() { return LanAddress.primary(); }

    /** The running server (for tests and diagnostics). */
    public GameServer server() { return server; }

    /** Stops the server and disconnects everyone. */
    public void stop() {
        server.stop();
        try {
            thread.join(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void close() { stop(); }
}
