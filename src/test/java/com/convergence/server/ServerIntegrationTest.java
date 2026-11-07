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

    @Test public void countdownWaitsForBothPlayersBroadcastsAndLosesAtZero() throws Exception {
        Client a = connect(); a.send("JOIN A"); a.until("HIDE_PLAYERS");
        a.socket.setSoTimeout(1200);
        try { fail("Timer started with one player: " + a.read()); }
        catch (SocketTimeoutException expected) { }
        finally { a.socket.setSoTimeout(3000); }
        Client b = connect(); b.send("JOIN B");
        b.until("HIDE_PLAYERS"); a.until("HIDE_PLAYERS");
        assertEquals("TIME 1199", a.until("TIME "));
        assertEquals("TIME 1199", b.until("TIME "));
        a.send("JOIN Duplicate");
        assertEquals("TIME 1198", a.until("TIME "));
        assertEquals("TIME 1198", b.until("TIME "));
        move(a, b, "DOWN"); move(a, b, "DOWN");
        int previousSeconds = 1198;
        for (int trap = 0; trap < 20; trap++) {
            for (int step = 0; step < 3; step++) move(a, b, "RIGHT");
            a.send("MOVE RIGHT");
            int remaining;
            do {
                remaining = Integer.parseInt(a.until("TIME ").substring(5));
            } while (remaining > Math.max(0, previousSeconds - 60));
            assertTrue("Countdown plus 60-second trap penalty", remaining >= Math.max(0, previousSeconds - 65));
            String update = "TIME " + remaining;
            assertEquals(update, b.until(update));
            previousSeconds = remaining;
            if (trap == 19) {
                assertEquals(0, remaining);
                assertEquals("LOSE", a.until("LOSE"));
                assertEquals("LOSE", b.until("LOSE"));
            }
            a.until("HIDE_PLAYERS"); b.until("HIDE_PLAYERS");
        }
        a.send("MOVE DOWN"); a.send("INTERACT");
        // No further countdown, reward, movement or repeated loss after expiry.
        a.socket.setSoTimeout(1200);
        try { fail("Unexpected message after loss: " + a.read()); }
        catch (SocketTimeoutException expected) { }
        b.expectSilence();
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
        a.penalizedTime();
        assertEquals("TRAP 1", a.until("TRAP "));
        assertTrue(a.until("VIEW ").startsWith("VIEW 4 3 "));
        a.until("HIDE_PLAYERS");
        b.penalizedTime();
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

    @Test public void bothRoutesSolvePrivateStableQuestionsWithFreeRetriesAndIndependentGates() throws Exception {
        Client a = connect(); a.send("JOIN A"); a.until("HIDE_PLAYERS");
        Client b = connect(); b.send("JOIN B"); b.until("HIDE_PLAYERS"); a.until("HIDE_PLAYERS");
        java.util.Set<String> prompts = new java.util.HashSet<>();
        var maze = com.convergence.game.Maze.load();
        for (int team = 0; team < 2; team++) {
            Client me = team == 0 ? a : b, other = team == 0 ? b : a;
            int[] position = maze.spawn(team);
            for (int n = 1; n <= 3; n++) {
                var key = maze.object(team, 'K', n);
                walk(me, other, team, position, key.row(), key.col());
                me.send("INTERACT");
                String question = me.until("QUESTION ");
                String[] fields = question.split(" ", 4);
                assertEquals("KEY", fields[2]); assertTrue(prompts.add(fields[3]));
                other.expectSilence();
                other.send("ANSWER " + fields[1] + " wrong");
                assertTrue(other.until("INTERACTION ").contains(" STALE "));
                me.send("ANSWER forged wrong"); assertTrue(me.until("INTERACTION ").contains(" STALE "));
                for (int retry = 0; retry < 5; retry++) {
                    me.send("ANSWER " + fields[1] + " wrong");
                    assertTrue(me.until("INTERACTION ").contains(" RETRY "));
                }
                me.send("INTERACT"); assertEquals(question, me.until("QUESTION "));
                String correct = com.convergence.game.KeyProgressTest.solution(fields[3]);
                me.send("ANSWER " + fields[1] + " " + correct);
                assertTrue(me.until("INTERACTION ").contains(" COLLECTED "));
                assertEquals("KEY_FOUND " + team + " " + n, me.until("KEY_FOUND "));
                if (n == 3) assertEquals("GATE_OPEN " + team + " 1", me.until("GATE_OPEN "));
                assertEquals('.', me.until("VIEW ").split(" ", 4)[3].split("/")[2].charAt(2));
                me.send("ANSWER " + fields[1] + " " + correct);
                assertTrue(me.until("INTERACTION ").contains(" STALE "));
                me.expectSilence(); other.expectSilence();
            }
            var gate = maze.object(team, 'G', 1);
            walk(me, other, team, position, gate.row(), gate.col());
        }
        assertEquals(6, prompts.size());
        // Countdown continues during questions; the trap still deducts 60 seconds.
        walk(a, b, 0, new int[]{10,8}, 4, 6);
        a.send("MOVE RIGHT");
        a.penalizedTime();
        b.penalizedTime();
    }

    @Test public void socketMovementAndCancellationInvalidateIdsWithoutLeakingPrompts() throws Exception {
        Client a = connect(); a.send("JOIN A"); a.until("HIDE_PLAYERS");
        Client b = connect(); b.send("JOIN B"); b.until("HIDE_PLAYERS"); a.until("HIDE_PLAYERS");
        move(a,b,"DOWN"); a.send("INTERACT");
        String[] first = a.until("QUESTION ").split(" ",4);
        move(a,b,"UP");
        a.send("ANSWER " + first[1] + " " + com.convergence.game.KeyProgressTest.solution(first[3]));
        assertTrue(a.until("INTERACTION ").contains(" STALE "));
        move(a,b,"DOWN"); a.send("INTERACT");
        String[] second = a.until("QUESTION ").split(" ",4);
        assertNotEquals(first[1], second[1]); assertEquals(first[3], second[3]);
        a.send("CANCEL " + first[1]); assertTrue(a.until("INTERACTION ").contains(" STALE "));
        a.send("CANCEL " + second[1]); assertTrue(a.until("INTERACTION ").contains(" CANCELLED "));
        a.send("ANSWER " + second[1] + " " + com.convergence.game.KeyProgressTest.solution(second[3]));
        assertTrue(a.until("INTERACTION ").contains(" STALE "));
        a.expectSilence(); b.expectSilence();
    }

    private void walk(Client me, Client other, int team, int[] position, int row, int col) throws Exception {
        var maze = com.convergence.game.Maze.load();
        java.util.Map<String, String> parent = new java.util.HashMap<>();
        java.util.Map<String, String> direction = new java.util.HashMap<>();
        java.util.ArrayDeque<int[]> queue = new java.util.ArrayDeque<>();
        String start = position[0] + "," + position[1], target = row + "," + col;
        parent.put(start, ""); queue.add(position.clone());
        int[][] deltas = {{-1,0},{1,0},{0,-1},{0,1}};
        String[] names = {"UP","DOWN","LEFT","RIGHT"};
        while (!queue.isEmpty()) {
            int[] point = queue.remove(); String from = point[0] + "," + point[1];
            for (int i = 0; i < 4; i++) {
                int r = point[0] + deltas[i][0], c = point[1] + deltas[i][1];
                String next = r + "," + c;
                if (!maze.permits(team,r,c) || maze.tile(r,c) == 'T' || parent.containsKey(next)) continue;
                // This slice only traverses gate 1 after collecting all its keys.
                if (maze.tile(r,c) == 'G' && !next.equals(target) && !from.equals(start)) continue;
                parent.put(next, from); direction.put(next, names[i]); queue.add(new int[]{r,c});
            }
        }
        assertTrue("Reachable target " + target, parent.containsKey(target));
        java.util.List<String> path = new java.util.ArrayList<>();
        for (String cursor = target; !cursor.equals(start); cursor = parent.get(cursor)) path.add(direction.get(cursor));
        java.util.Collections.reverse(path);
        for (String step : path) move(me,other,step);
        position[0] = row; position[1] = col;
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
            try {
                String line;
                do { line = read(); } while (line.startsWith("TIME "));
                fail("Unexpected message: " + line);
            }
            catch (SocketTimeoutException expected) { /* absence of leaked route updates */ }
            finally { socket.setSoTimeout(3000); }
        }
        void penalizedTime() throws IOException {
            int seconds;
            do { seconds = Integer.parseInt(until("TIME ").substring(5)); } while (seconds > 1140);
            assertTrue("Trap penalty plus countdown", seconds > 1100);
        }
        public void close() throws IOException { socket.close(); }
    }
}
