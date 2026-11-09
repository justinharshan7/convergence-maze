package com.convergence.net.server;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * The lobby over REAL TCP sockets, without touching the real GameServer.
 * MiniServer below is a tiny lecture-style server (accept loop + one thread per client) that
 * calls NetworkCoordinator exactly where the real ClientHandler hooks will go.
 */
public class LobbyOverSocketsTest {

    private MiniServer server;

    @Before public void startServer() throws IOException { server = new MiniServer(); }

    @After public void stopServer() throws IOException { server.close(); }

    @Test public void twoClientsGetStartOnlyAfterBothSendReady() throws Exception {
        try (TestClient a = new TestClient(server.port()); TestClient b = new TestClient(server.port())) {
            a.send("JOIN A");
            assertEquals("WELCOME 1", a.until("WELCOME"));
            assertEquals("LOBBY 1 0 2", a.until("LOBBY"));

            a.send("MOVE UP");
            assertEquals("BLOCKED", a.until("BLOCKED", "MOVED"));   // lobby: no gameplay yet

            b.send("JOIN B");
            assertEquals("LOBBY 2 0 2", b.until("LOBBY"));
            a.send("READY");
            assertEquals("LOBBY 2 1 2", b.until("LOBBY"));
            b.send("READY");
            assertEquals("START", a.until("START"));
            assertEquals("START", b.until("START"));
            assertEquals(1, server.roundsBegun.get());

            a.send("MOVE UP");
            assertEquals("MOVED", a.until("BLOCKED", "MOVED"));     // round running
        }
    }

    // ---------------------------------------------------------------- helpers

    /** Lecture-style server: ServerSocket + accept loop + one thread per client. */
    private static final class MiniServer implements GameServerPort, AutoCloseable {
        private final ServerSocket serverSocket = new ServerSocket(0, 10, InetAddress.getLoopbackAddress());
        private final List<PrintWriter> clients = new CopyOnWriteArrayList<>();
        private final AtomicInteger nextId = new AtomicInteger(1);
        private final AtomicInteger roundsBegun = new AtomicInteger();
        private final NetworkCoordinator net = NetworkCoordinator.start(this, 2);

        MiniServer() throws IOException {
            Thread acceptor = new Thread(() -> {
                try {
                    while (true) {
                        Socket client = serverSocket.accept();
                        Thread handler = new Thread(() -> serve(client));
                        handler.setDaemon(true);
                        handler.start();
                    }
                } catch (IOException closed) {
                    // close() ends the accept loop
                }
            });
            acceptor.setDaemon(true);
            acceptor.start();
        }

        int port() { return serverSocket.getLocalPort(); }

        private void serve(Socket client) {
            int playerId = -1;
            int generation = 0;
            try (Socket socket = client;
                 BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                 PrintWriter out = new PrintWriter(socket.getOutputStream(), true)) {
                String line;
                while ((line = in.readLine()) != null) {
                    if (net.onLine(playerId, line)) continue;            // hook 1: network commands
                    if (line.startsWith("JOIN ") && playerId < 0) {
                        playerId = nextId.getAndIncrement();
                        synchronized (out) { out.println("WELCOME " + playerId); }
                        clients.add(out);
                        generation = net.playerJoined(playerId, playerId - 1, line.substring(5)).generation();
                    } else if (line.startsWith("MOVE")) {                 // hook 2: gameplay gate
                        synchronized (out) { out.println(net.gameplayAllowed() ? "MOVED" : "BLOCKED"); }
                    }
                }
            } catch (IOException e) {
                // client went away
            } finally {
                net.playerDisconnected(playerId, generation);             // hook 3: disconnect
            }
        }

        @Override public void broadcast(String line) {
            for (PrintWriter out : clients) synchronized (out) { out.println(line); }
        }

        @Override public void sendTo(int playerId, String line) { }

        @Override public void beginRound() { roundsBegun.incrementAndGet(); }

        @Override public void close() throws IOException {
            net.shutdown();
            serverSocket.close();
        }
    }

    /** Lecture-style client: Socket + PrintWriter + BufferedReader, with a read timeout. */
    private static final class TestClient implements AutoCloseable {
        private final Socket socket;
        private final PrintWriter out;
        private final BufferedReader in;

        TestClient(int port) throws IOException {
            socket = new Socket(InetAddress.getLoopbackAddress(), port);
            socket.setSoTimeout(3000);
            out = new PrintWriter(socket.getOutputStream(), true);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        }

        void send(String line) { out.println(line); }

        /** Reads lines until one starts with any of the prefixes; skips everything else. */
        String until(String... prefixes) throws IOException {
            try {
                String line;
                while ((line = in.readLine()) != null) {
                    for (String prefix : prefixes) if (line.startsWith(prefix)) return line;
                }
            } catch (SocketTimeoutException e) {
                throw new AssertionError("Timed out waiting for " + String.join("/", prefixes));
            }
            throw new AssertionError("Connection closed while waiting for " + String.join("/", prefixes));
        }

        @Override public void close() throws IOException { socket.close(); }
    }
}
