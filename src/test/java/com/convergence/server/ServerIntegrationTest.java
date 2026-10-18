package com.convergence.server;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import static org.junit.Assert.*;

/** Real subprocess/server/sockets: no development port is claimed and no pre-existing service is killed. */
public class ServerIntegrationTest {
    private Process server;
    private int port;
    private final List<Client> clients = new ArrayList<>();

    @Before public void startServer() throws Exception {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        String classes = Path.of(GameServer.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
        server = new ProcessBuilder(java, "-cp", classes, GameServer.class.getName(), "0")
                .redirectErrorStream(true).start();
        ExecutorService reader = Executors.newSingleThreadExecutor();
        try {
            port = reader.submit(() -> {
                BufferedReader log = server.inputReader(StandardCharsets.UTF_8);
                String line;
                while ((line = log.readLine()) != null) {
                    if (line.startsWith("Server listening on port ")) {
                        return Integer.parseInt(line.substring(line.lastIndexOf(' ') + 1));
                    }
                }
                throw new IOException("Server did not start");
            }).get(10, TimeUnit.SECONDS);
        } finally { reader.shutdownNow(); }
    }

    @After public void stopServer() throws Exception {
        for (Client client : clients) client.close();
        if (server != null) {
            server.destroy();
            if (!server.waitFor(5, TimeUnit.SECONDS)) {
                server.destroyForcibly(); server.waitFor(5, TimeUnit.SECONDS);
            }
        }
    }

    private Client connect() throws IOException {
        Client client = new Client(port); clients.add(client); return client;
    }

    @Test public void twoRoutesChatAndCapacityWorkThroughRealSockets() throws Exception {
        Client a = connect(); a.send("JOIN Harshan");
        assertEquals("WELCOME 1 0", a.until("WELCOME "));
        String initialView = a.until("VIEW ");
        assertTrue(initialView.startsWith("VIEW 2 3 "));
        String[] rows = initialView.split(" ", 4)[3].split("/");
        assertEquals(5, rows.length);
        for (String row : rows) assertEquals(5, row.length());
        assertEquals("TIME 1200", a.until("TIME "));
        a.until("HIDE_PLAYERS");
        // A repeated JOIN must not silently consume the second slot.
        a.send("JOIN Duplicate");
        Client b = connect(); b.send("JOIN Partner");
        assertEquals("WELCOME 2 1", b.until("WELCOME "));
        assertTrue(b.until("VIEW ").startsWith("VIEW 2 43 "));
        assertEquals("TIME 1200", b.until("TIME "));
        a.until("HIDE_PLAYERS"); b.until("HIDE_PLAYERS");
        Client third = connect(); third.send("JOIN Third");
        assertEquals("FULL", third.read());
        a.send("CHAT clue-one-go-down");
        assertEquals("CHAT Harshan : clue-one-go-down", a.until("CHAT "));
        assertEquals("CHAT Harshan : clue-one-go-down", b.until("CHAT "));
        a.send("MOVE DOWN");
        assertTrue(a.until("VIEW ").startsWith("VIEW 3 3 "));
        a.until("HIDE_PLAYERS"); b.until("HIDE_PLAYERS");
        // Private route positions must not be sent to the other player.
        b.expectSilence();
    }

    @Test public void realTrapReturnsOnlyAffectedPlayerAndSubtractsOneMinute() throws Exception {
        Client a = connect(); a.send("JOIN A"); a.until("HIDE_PLAYERS");
        Client b = connect(); b.send("JOIN B");
        b.until("HIDE_PLAYERS"); a.until("HIDE_PLAYERS");
        move(a,b,"DOWN"); move(a,b,"DOWN");
        for (int i=0;i<3;i++) move(a,b,"RIGHT");
        a.send("MOVE RIGHT");
        assertTrue(a.until("VIEW ").startsWith("VIEW 4 7 "));
        assertEquals("TIME 1140", a.until("TIME "));
        assertEquals("TRAP 1", a.until("TRAP "));
        assertTrue(a.until("VIEW ").startsWith("VIEW 4 3 "));
        a.until("HIDE_PLAYERS");
        assertEquals("TIME 1140", b.until("TIME "));
        b.until("HIDE_PLAYERS");
        b.send("MOVE DOWN");
        assertTrue(b.until("VIEW ").startsWith("VIEW 3 43 "));
        b.until("HIDE_PLAYERS"); a.until("HIDE_PLAYERS");
        b.expectSilence();
    }

    private void move(Client mover, Client other, String direction) throws Exception {
        mover.send("MOVE " + direction);
        mover.until("VIEW "); mover.until("HIDE_PLAYERS"); other.until("HIDE_PLAYERS");
    }

    @Test public void concurrentSocketJoinsNeverExceedCapacity() throws Exception {
        List<Client> contenders = new ArrayList<>();
        for (int i=0;i<8;i++) contenders.add(connect());
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<String>> results = new ArrayList<>();
            for (Client client : contenders) results.add(pool.submit(() -> {
                start.await(); client.send("JOIN concurrent"); return client.read();
            }));
            start.countDown();
            int full=0; java.util.Set<String> routes = new java.util.HashSet<>();
            for (Future<String> result : results) {
                String line=result.get(5,TimeUnit.SECONDS);
                if (line.equals("FULL")) full++;
                else { assertTrue(line.startsWith("WELCOME ")); routes.add(line.split(" ")[2]); }
            }
            assertEquals(6,full);
            assertEquals(java.util.Set.of("0","1"),routes);
        } finally { pool.shutdownNow(); }
    }

    private static class Client implements AutoCloseable {
        final Socket socket;
        final BufferedReader in;
        final PrintWriter out;
        Client(int port) throws IOException {
            socket = new Socket();
            socket.connect(new InetSocketAddress("127.0.0.1",port),3000);
            socket.setSoTimeout(3000);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(),StandardCharsets.UTF_8));
            out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(),StandardCharsets.UTF_8),true);
        }
        void send(String text) { out.println(text); }
        String read() throws IOException {
            String text=in.readLine();
            if (text==null) throw new EOFException("Unexpected socket close");
            return text;
        }
        String until(String prefix) throws IOException {
            for (int n=0;n<30;n++) { String text=read(); if(text.startsWith(prefix)) return text; }
            throw new AssertionError("Did not receive " + prefix);
        }
        void expectSilence() throws IOException {
            socket.setSoTimeout(200);
            try { fail("Unexpected message: " + read()); }
            catch (SocketTimeoutException expected) { /* absence of leaked route updates */ }
            finally { socket.setSoTimeout(3000); }
        }
        public void close() throws IOException { socket.close(); }
    }
}
