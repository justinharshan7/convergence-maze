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
import java.util.Set;
import java.util.concurrent.*;
import static org.junit.Assert.*;

/** Real subprocess/server/sockets: no development port is claimed and no pre-existing service is killed. */
public class ServerIntegrationTest {
    private Process server;
    private int port;
    private boolean devShortcuts;
    private String startupWarning;
    private final List<Client> clients = new ArrayList<>();

    @Before public void startServer() throws Exception {
        startServer(false);
    }

    private void startServer(boolean devShortcuts) throws Exception {
        this.devShortcuts = devShortcuts;
        startupWarning = null;
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        String classes = Path.of(GameServer.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
        // Heartbeat timeouts are covered by com.convergence.net tests; these clients may pause reading.
        List<String> command = new ArrayList<>(List.of(
                java, "-cp", classes, GameServer.class.getName(), "0", "--heartbeat-timeout=0"));
        if (devShortcuts) command.add("--dev-shortcuts");
        server = new ProcessBuilder(command)
                .redirectErrorStream(true).start();
        ExecutorService reader = Executors.newSingleThreadExecutor();
        try {
            port = reader.submit(() -> {
                BufferedReader log = server.inputReader(StandardCharsets.UTF_8);
                String line;
                while ((line = log.readLine()) != null) {
                    if (line.startsWith("WARNING: TEST MODE")) startupWarning = line;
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

    /** Gameplay starts only after both players are Ready: wait for START before playing. */
    private static void started(Client... players) throws IOException {
        for (Client player : players) player.awaitStart();
    }

    @Test public void countdownWaitsForBothPlayersBroadcastsAndLosesAtZero() throws Exception {
        Client a = connect(); a.send("JOIN A"); a.until("HIDE_PLAYERS");
        a.socket.setSoTimeout(1200);
        try { fail("Timer started with one player: " + a.read()); }
        catch (SocketTimeoutException expected) { }
        finally { a.socket.setSoTimeout(3000); }
        Client b = connect(); b.send("JOIN B");
        b.until("HIDE_PLAYERS"); a.until("HIDE_PLAYERS"); started(a, b);
        assertEquals("TIME 1199", a.until("TIME "));
        assertEquals("TIME 1199", b.until("TIME "));
        a.send("JOIN Duplicate");
        assertEquals("TIME 1198", a.until("TIME "));
        assertEquals("TIME 1198", b.until("TIME "));
        move(a, b, "DOWN"); move(a, b, "DOWN");
        completeCheckpoint(a, b, 1);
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
        a.until("HIDE_PLAYERS"); b.until("HIDE_PLAYERS"); started(a, b);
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
        b.until("HIDE_PLAYERS"); a.until("HIDE_PLAYERS"); started(a, b);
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
        assertTrue(b.until("VIEW ").startsWith("VIEW 5 43 "));
        b.until("HIDE_PLAYERS"); a.until("HIDE_PLAYERS");
        b.expectSilence();
    }

    private String move(Client mover, Client other, String direction) throws Exception {
        var checkpoint = com.convergence.game.Maze.load().choiceAt(mover.row, mover.col);
        if (checkpoint != null) completeCheckpoint(mover, other, checkpoint.number());
        mover.send("MOVE " + direction);
        String view = mover.until("VIEW ");
        mover.until("HIDE_PLAYERS"); other.until("HIDE_PLAYERS");
        return view;
    }

    // Cooperate over ordinary sockets; the partner need not be at the matching checkpoint yet.

    private void completeCheckpoint(Client me, Client other, int number) throws Exception {
        if (!me.submitted.contains(number)) submitClue(me, number, true);
        if (other.submitted.contains(number)) return;
        for (int key = 1; key <= (number - 1) * 3; key++) collectKey(other, me, key);
        var clue = com.convergence.game.Maze.load().object(other.route, '?', number);
        int[] position = {other.row, other.col};
        walk(other, me, other.route, position, clue.row(), clue.col(), other.openedGates);
        submitClue(other, number, true);
    }

    private void submitClue(Client client, int number, boolean correct) throws Exception {
        client.send("INTERACT");
        String[] q = client.until("QUESTION ").split(" ", 4);
        assertEquals("CLUE", q[2]);
        client.send("ANSWER " + q[1] + " " + (correct
                ? correctAnswer(q[3]) : "wrong"));
        assertEquals("INTERACTION " + q[1] + " CLUE_SUBMITTED "
                + "Clue submitted. A direction has been sent to your partner.",
                client.until("INTERACTION "));
        client.until("VIEW ");
        assertTrue(client.submitted.contains(number));
    }

    private void collectKey(Client me, Client other, int number) throws Exception {
        if (me.collected.contains(number)) return;
        var key = com.convergence.game.Maze.load().object(me.route, 'K', number);
        walk(me, other, me.route, new int[]{me.row, me.col}, key.row(), key.col(), me.openedGates);
        me.send("INTERACT");
        String[] q = me.until("QUESTION ").split(" ", 4);
        me.send("ANSWER " + q[1] + " "
                + correctAnswer(q[3]));
        assertTrue(me.until("INTERACTION ").contains(" COLLECTED "));
        me.until("KEY_FOUND ");
        me.until("VIEW ");
        if (number % 3 == 0) openGate(me, other, number / 3);
    }

    private void openGate(Client me, Client other, int number) throws Exception {
        var gate = com.convergence.game.Maze.load().object(me.route, 'G', number);
        int offset = (number == 2 ? 1 : -1) * (me.route == 0 ? 1 : -1);
        walk(me, other, me.route, new int[]{me.row, me.col},
                gate.row(), gate.col() + offset, number - 1);
        me.send("INTERACT");
        String[] offer = me.until("QUESTION ").split(" ", 4);
        assertEquals("GATE", offer[2]);
        other.send("ANSWER " + offer[1] + " PLACE_KEYS");
        assertTrue(other.until("INTERACTION ").contains(" STALE "));
        me.send("ANSWER " + offer[1] + " PLACE_KEYS");
        assertTrue(me.until("INTERACTION ").contains(" GATE_OPENED "));
        assertEquals("GATE_OPEN " + me.route + " " + number, me.until("GATE_OPEN "));
        me.until("VIEW ");
    }

    private String correctAnswer(String prompt) throws Exception {
        return devShortcuts ? "qqq" : com.convergence.game.KeyProgressTest.solution(prompt);
    }

    @Test public void bothRoutesSolvePrivateStableQuestionsWithFreeRetriesAndIndependentGates() throws Exception {
        Client a = connect(); a.send("JOIN A"); a.until("HIDE_PLAYERS");
        Client b = connect(); b.send("JOIN B"); b.until("HIDE_PLAYERS"); a.until("HIDE_PLAYERS"); started(a, b);
        java.util.Set<String> prompts = new java.util.HashSet<>();
        var maze = com.convergence.game.Maze.load();
        int[][] positions = {maze.spawn(0), maze.spawn(1)};
        for (int team = 0; team < 2; team++) {
            Client me = team == 0 ? a : b, other = team == 0 ? b : a;
            int[] position = positions[team];
            for (int n = 1; n <= 9; n++) {
                if (me.collected.contains(n)) continue;
                int openedGates = (n - 1) / 3;
                if (n % 3 == 0) {
                    var closedGate = maze.object(team, 'G', n / 3);
                    int offset = (closedGate.number() == 2 ? 1 : -1) * (team == 0 ? 1 : -1);
                    String before = walk(me, other, team, position, closedGate.row(),
                            closedGate.col() + offset, openedGates);
                    assertEquals((char) ('a' + closedGate.number() - 1),
                            before.split(" ", 4)[3].split("/")[2].charAt(offset < 0 ? 3 : 1));
                    me.send("MOVE " + (offset < 0 ? "RIGHT" : "LEFT"));
                    me.expectSilence(); other.expectSilence();
                }
                var key = maze.object(team, 'K', n);
                walk(me, other, team, position, key.row(), key.col(), openedGates);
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
                assertFloorView(me.until("VIEW "));
                me.send("ANSWER " + fields[1] + " " + correct);
                assertTrue(me.until("INTERACTION ").contains(" STALE "));
                me.expectSilence(); other.expectSilence();
                if (n % 3 == 0) {
                    openGate(me, other, n / 3);
                    var gate = maze.object(team, 'G', n / 3);
                    String gateView = walk(me, other, team, position, gate.row(), gate.col(), n / 3);
                    assertEquals((char) ('j' + n / 3 - 1),
                            gateView.split(" ", 4)[3].split("/")[2].charAt(2));
                }
            }
        }
        prompts.addAll(a.keyPrompts.values()); prompts.addAll(b.keyPrompts.values());
        assertEquals(18, prompts.size());

        // All collections and retries leave 1200 seconds; only the trap takes one minute.

        walk(a, b, 0, positions[0], 4, 6, 3);
        a.send("MOVE RIGHT");
        a.penalizedTime();
        b.penalizedTime();
    }

    private void assertFloorView(String message) {
        String[] rows = message.split(" ", 4)[3].split("/");
        assertEquals(5, rows.length);
        for (String row : rows) assertEquals(5, row.length());
        assertEquals('.', rows[2].charAt(2));
    }

    private record FinalFrame(String session, String question, int progress, int letters,
                              String prompt) {
        String token() { return session + ":" + question; }
    }

    private FinalFrame finalFrame(Client client, int progress) throws Exception {
        String[] jar = client.until("FINAL_PROGRESS ").split(" ");
        assertEquals(progress, Integer.parseInt(jar[2])); assertEquals("3", jar[3]);
        String[] question = client.until("FINAL_PUZZLE ").split(" ", 7);
        assertEquals(jar[1], question[1]);
        assertEquals(progress, Integer.parseInt(question[3])); assertEquals("3", question[4]);
        assertEquals(com.convergence.game.FinalPuzzleTest.solution(question[6]).replace(" ", "").length(),
                Integer.parseInt(question[5]));
        return new FinalFrame(question[1], question[2], progress,
                Integer.parseInt(question[5]), question[6]);
    }

    // Reach the finale through real movement and ordinary key answers, without test commands.

    private int[] finishRoute(Client me, Client other, int team) throws Exception {
        var maze = com.convergence.game.Maze.load();
        int[] position = maze.spawn(team);
        for (int number = 1; number <= 9; number++) {
            if (me.collected.contains(number)) continue;
            var key = maze.object(team, 'K', number);
            walk(me, other, team, position, key.row(), key.col(), (number - 1) / 3);
            me.send("INTERACT");
            String[] q = me.until("QUESTION ").split(" ", 4);
            me.send("ANSWER " + q[1] + " "
                    + correctAnswer(q[3]));
            assertTrue(me.until("INTERACTION ").contains(" COLLECTED "));
            me.until("KEY_FOUND ");
            me.until("VIEW ");
            if (number % 3 == 0) openGate(me, other, number / 3);
        }
        walk(me, other, team, position, 6, team == 0 ? 23 : 24, 3);
        return position;
    }

    private void chatBarrier(Client a, Client b) throws Exception {
        a.send("CHAT barrier");
        a.until("CHAT "); b.until("CHAT ");
    }

    @Test public void sharedFinaleRetriesReopensAndWinsExactlyOnceWithConcurrentFinalAnswers()
            throws Exception {
        Client a = connect(); a.send("JOIN A"); a.until("HIDE_PLAYERS");
        Client b = connect(); b.send("JOIN B"); b.until("HIDE_PLAYERS"); a.until("HIDE_PLAYERS"); started(a, b);
        int[] aPosition = finishRoute(a, b, 0);
        a.send("INTERACT");
        String blocked = a.until("INTERACTION ");
        assertTrue(blocked.contains(" NOT_READY "));
        assertFalse(blocked.contains("other route"));
        b.expectSilence();
        int[] bPosition = finishRoute(b, a, 1);
        chatBarrier(a, b);
        Client observer = connect();
        a.send("INTERACT");
        FinalFrame first = finalFrame(a, 0);
        assertEquals(first, finalFrame(b, 0));
        observer.expectSilence(); observer.close();
        Set<String> prompts = new java.util.HashSet<>(); prompts.add(first.prompt());
        a.send("REQUEST_HINT " + first.token());
        assertTrue(a.until("QUESTION_HINT ").startsWith("QUESTION_HINT " + first.token() + " "));
        b.expectSilence();
        for (int i = 0; i < 10; i++) {
            a.send("ANSWER " + first.token() + " wrong");
            assertTrue(a.read().contains(" RETRY "));
        }
        b.expectSilence();
        a.send("CANCEL " + first.token());
        assertTrue(a.until("INTERACTION ").contains(" CANCELLED "));
        b.expectSilence();
        a.send("INTERACT");
        assertEquals(first, finalFrame(a, 0)); assertEquals(first, finalFrame(b, 0));
        b.send("ANSWER " + first.token() + " "
                + com.convergence.game.FinalPuzzleTest.solution(first.prompt()));
        FinalFrame second = finalFrame(a, 1);
        assertEquals(second, finalFrame(b, 1));
        assertTrue(prompts.add(second.prompt()));
        a.send("ANSWER " + first.token() + " wrong");
        assertTrue(a.until("INTERACTION ").contains(" STALE "));

        // Leaving the centre rejects answers but preserves progress; traps alone deduct time.

        walk(a, b, 0, aPosition, 4, 6, 3);
        a.send("ANSWER " + second.token() + " wrong");
        assertTrue(a.until("INTERACTION ").contains(" NOT_READY "));
        a.send("MOVE RIGHT"); a.until("VIEW ");
        a.penalizedTime();
        a.until("TRAP "); a.until("VIEW "); a.until("HIDE_PLAYERS");
        b.penalizedTime(); b.until("HIDE_PLAYERS");
        aPosition[0] = 4; aPosition[1] = 3;
        walk(a, b, 0, aPosition, 6, 23, 3);
        chatBarrier(a, b);
        a.send("INTERACT");
        assertEquals(second, finalFrame(a, 1)); assertEquals(second, finalFrame(b, 1));
        a.send("ANSWER " + second.token() + " "
                + com.convergence.game.FinalPuzzleTest.solution(second.prompt()).toUpperCase());
        FinalFrame third = finalFrame(a, 2);
        assertEquals(third, finalFrame(b, 2)); assertTrue(prompts.add(third.prompt()));
        Client finalObserver = connect();
        String correct = com.convergence.game.FinalPuzzleTest.solution(third.prompt());
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<?> one = pool.submit(() -> {
                try { start.await(); a.send("ANSWER " + third.token() + " " + correct); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            });
            Future<?> two = pool.submit(() -> {
                try { start.await(); b.send("ANSWER " + third.token() + " " + correct); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            });
            start.countDown(); one.get(5, TimeUnit.SECONDS); two.get(5, TimeUnit.SECONDS);
        } finally { pool.shutdownNow(); }
        Set<String> statuses = Set.of(finalVictory(a, third.session()), finalVictory(b, third.session()));
        assertEquals(Set.of("FINAL_COMPLETE", "FINISHED"), statuses);
        a.expectSilence(); b.expectSilence();
        walk(a,b,0,aPosition,5,23,3);
        assertTrue(a.until("FINAL_EXIT ").endsWith(" 1"));
        assertTrue(b.until("FINAL_EXIT ").endsWith(" 1"));
        walk(b,a,1,bPosition,5,23,3);
        for(Client player:List.of(a,b)) assertEquals("WIN "+third.session()+" "
                +com.convergence.game.FinalPuzzle.VICTORY_MESSAGE,player.until("WIN "));
        finalObserver.expectSilence(); finalObserver.close();
        a.send("MOVE LEFT"); b.send("MOVE RIGHT");
        a.expectSilence(); b.expectSilence();
        a.send("ANSWER " + third.token() + " " + correct);
        assertTrue(a.until("INTERACTION ").contains(" FINISHED "));
        a.send("CHAT adventure begins");
        assertEquals("CHAT A : adventure begins", a.until("CHAT "));
        assertEquals("CHAT A : adventure begins", b.until("CHAT "));
        assertEquals(3, prompts.size());
        // After WIN there must be no further clock ticks or timeout notification.
        for (Client client : List.of(a, b)) {
            client.captureTime = true;
            client.socket.setSoTimeout(1200);
            try { fail("Message after victory: " + client.readRaw()); }
            catch (SocketTimeoutException expected) { }
            finally { client.captureTime = false; client.socket.setSoTimeout(3000); }
        }
    }

    private String finalVictory(Client client, String session) throws Exception {
        String status = null;
        boolean progress = false, victory = false;
        for (int i = 0; i < 20 && (status == null || !progress || !victory); i++) {
            String message = client.read();
            if (message.startsWith("INTERACTION ")) status = message.split(" ", 4)[2];
            if (message.startsWith("FINAL_PROGRESS ")) {
                assertEquals("FINAL_PROGRESS " + session + " 3 3", message); progress = true;
            }
            if (message.startsWith("FINAL_EXIT ")) {
                assertFalse(victory);
                assertEquals("FINAL_EXIT " + session + " 0",message);
                victory=true;
            }
        }
        assertTrue(progress && victory); assertNotNull(status);
        return status;
    }

    @Test public void correctCluesReachOnlyOtherPlayerForAllSixChoices() throws Exception {
        exerciseClues(true);
    }

    @Test public void wrongCluesReachOnlyOtherPlayerForAllSixChoicesWithoutTimePenalty()
            throws Exception {
        exerciseClues(false);
    }

    private void exerciseClues(boolean correct) throws Exception {
        Client a = connect(); a.send("JOIN A"); a.until("HIDE_PLAYERS");
        Client b = connect(); b.send("JOIN B"); b.until("HIDE_PLAYERS"); a.until("HIDE_PLAYERS"); started(a, b);
        var maze = com.convergence.game.Maze.load();
        Set<String> prompts = new java.util.HashSet<>();
        int[][] positions = {maze.spawn(0), maze.spawn(1)};
        for (int stage = 1; stage <= 3; stage++) {
            for (int team = 0; team < 2; team++) {
                Client me = team == 0 ? a : b, other = team == 0 ? b : a;
                var clue = maze.object(team, '?', stage);
                walk(me, other, team, positions[team], clue.row(), clue.col(), stage - 1);
                me.send("INTERACT");
                String[] q = me.until("QUESTION ").split(" ", 4);
                assertEquals("CLUE", q[2]);
                assertTrue(prompts.add(q[3]));
                other.expectSilence();
                other.send("ANSWER " + q[1] + " wrong");
                assertTrue(other.until("INTERACTION ").contains(" STALE "));
                me.send("ANSWER " + q[1] + " " + (correct
                        ? com.convergence.game.KeyProgressTest.solution(q[3]) : "wrong"));
                assertEquals("INTERACTION " + q[1] + " CLUE_SUBMITTED "
                        + "Clue submitted. A direction has been sent to your partner.",
                        me.until("INTERACTION "));
                assertFloorView(me.until("VIEW "));
                String direction = com.convergence.game.Clue.directionFor(1 - team, stage, correct);
                assertEquals("HINT At Choice " + stage + ", go " + direction + ".",
                        other.read());
                me.send("ANSWER " + q[1] + " wrong");
                assertTrue(me.until("INTERACTION ").contains(" STALE "));
                me.send("INTERACT");
                assertTrue(me.until("INTERACTION ").contains(" CONSUMED "));
                me.expectSilence(); other.expectSilence();
            }
            for (int team = 0; team < 2; team++) {
                Client me = team == 0 ? a : b, other = team == 0 ? b : a;

                // Open this stage through ordinary key answers before visiting the next clue.

                for (int keyNumber = stage * 3 - 2; keyNumber <= stage * 3; keyNumber++) {
                    var key = maze.object(team, 'K', keyNumber);
                    walk(me, other, team, positions[team], key.row(), key.col(), stage - 1);
                    me.send("INTERACT");
                    String[] keyQuestion = me.until("QUESTION ").split(" ", 4);
                    assertEquals("KEY", keyQuestion[2]);
                    assertTrue(prompts.add(keyQuestion[3]));
                    me.send("ANSWER " + keyQuestion[1] + " "
                            + com.convergence.game.KeyProgressTest.solution(keyQuestion[3]));
                    assertTrue(me.until("INTERACTION ").contains(" COLLECTED "));
                    me.until("KEY_FOUND ");
                    me.until("VIEW ");
                    if (keyNumber % 3 == 0) openGate(me, other, stage);
                }
            }
        }
        assertEquals(24, prompts.size());
        walk(a, b, 0, positions[0], 4, 6, 3);
        a.send("MOVE RIGHT");
        a.penalizedTime();
        b.penalizedTime();
    }

    // A player alone is held in the lobby: nothing can be moved or answered before START.
    // (The former "missing recipient" case cannot occur while playing: a drop pauses both players.)
    @Test public void soloPlayerIsHeldInLobbyAndCancelReopensSameClue()
            throws Exception {
        Client a = connect(); a.send("JOIN A"); a.until("HIDE_PLAYERS");
        a.send("MOVE DOWN");
        a.send("INTERACT");
        assertTrue(a.until("INTERACTION ").contains(" UNAVAILABLE "));
        Client b = connect(); b.send("JOIN B");
        b.until("HIDE_PLAYERS"); a.until("HIDE_PLAYERS"); started(a, b);
        for (int step = 0; step < 2; step++) {
            a.send("MOVE DOWN"); a.until("VIEW ");
            a.until("HIDE_PLAYERS"); b.until("HIDE_PLAYERS");
        }
        a.send("INTERACT");
        String[] first = a.until("QUESTION ").split(" ", 4);
        a.send("ANSWER " + first[1]);
        assertTrue(a.until("INTERACTION ").contains(" INVALID "));
        a.send("INTERACT");
        assertArrayEquals(first, a.until("QUESTION ").split(" ", 4));
        a.send("CANCEL " + first[1]);
        assertTrue(a.until("INTERACTION ").contains(" CANCELLED "));
        a.send("INTERACT");
        String[] reopened = a.until("QUESTION ").split(" ", 4);
        assertNotEquals(first[1], reopened[1]); assertEquals(first[3], reopened[3]);
        a.send("ANSWER " + first[1] + " wrong");
        assertTrue(a.until("INTERACTION ").contains(" STALE "));
        a.send("ANSWER " + reopened[1] + " wrong");
        assertTrue(a.until("INTERACTION ").contains(" CLUE_SUBMITTED "));
        assertFloorView(a.until("VIEW "));
        assertEquals("HINT At Choice 1, go LEFT.", b.until("HINT "));
        a.expectSilence(); b.expectSilence();
    }

    @Test public void checkpointStatusIsPrivatePersistentAndDoesNotFloodOrCancelQuestions()
            throws Exception {
        Client a = connect(); a.send("JOIN A"); a.until("HIDE_PLAYERS");
        Client b = connect(); b.send("JOIN B");
        b.until("HIDE_PLAYERS"); a.until("HIDE_PLAYERS"); started(a, b);
        for (int step = 0; step < 2; step++) {
            a.send("MOVE DOWN"); a.until("VIEW ");
            a.until("HIDE_PLAYERS"); b.until("HIDE_PLAYERS");
        }
        assertEquals("CHECKPOINT 1 0 0 0", a.untilRaw("CHECKPOINT "));
        b.expectRawSilence();
        a.send("INTERACT");
        String[] first = a.until("QUESTION ").split(" ", 4);
        for (int repeat = 0; repeat < 12; repeat++) a.send("MOVE DOWN");
        String waiting = a.readRaw();
        assertTrue(waiting.contains(" CHECKPOINT_WAIT "));
        assertTrue(waiting.contains("Press E to answer your clue"));
        assertTrue(waiting.contains("wait for your partner"));
        a.expectRawSilence(); b.expectRawSilence();
        a.send("INTERACT");
        assertArrayEquals(first, a.until("QUESTION ").split(" ", 4));
        a.send("ANSWER " + first[1]);
        assertTrue(a.readRaw().contains(" INVALID "));
        a.send("CANCEL " + first[1]);
        assertTrue(a.readRaw().contains(" CANCELLED "));
        a.send("ANSWER " + first[1] + " wrong");
        assertTrue(a.readRaw().contains(" STALE "));
        a.send("MOVE UP"); a.expectRawSilence();
        a.send("CHAT waiting at checkpoint");
        assertEquals("CHAT A : waiting at checkpoint", a.readRaw());
        assertEquals("CHAT A : waiting at checkpoint", b.readRaw());
        a.send("INTERACT");
        String[] reopened = a.until("QUESTION ").split(" ", 4);
        assertNotEquals(first[1], reopened[1]); assertEquals(first[3], reopened[3]);
        a.send("ANSWER " + reopened[1] + " "
                + com.convergence.game.KeyProgressTest.solution(reopened[3]));
        assertTrue(a.readRaw().contains(" CLUE_SUBMITTED "));
        assertFloorView(a.until("VIEW "));
        assertEquals("CHECKPOINT 1 1 0 0", a.untilRaw("CHECKPOINT "));
        assertEquals("HINT At Choice 1, go DOWN.", b.readRaw());
        a.send("MOVE DOWN");
        String waitingForPartner = a.readRaw();
        assertTrue(waitingForPartner.contains(" CHECKPOINT_WAIT "));
        assertTrue(waitingForPartner.contains("Your clue is submitted"));
        a.send("MOVE DOWN"); a.expectRawSilence(); b.expectRawSilence();

        // The early hint counts when B arrives, without requiring A to resubmit.

        for (int step = 0; step < 2; step++) {
            b.send("MOVE DOWN"); b.until("VIEW ");
            b.until("HIDE_PLAYERS"); a.until("HIDE_PLAYERS");
        }
        assertEquals("CHECKPOINT 1 0 1 0", b.untilRaw("CHECKPOINT "));
        a.expectRawSilence();
        b.send("INTERACT");
        String[] question = b.until("QUESTION ").split(" ", 4);
        b.send("ANSWER forged wrong");
        assertTrue(b.readRaw().contains(" STALE "));
        b.send("MOVE DOWN");
        String mustAnswer = b.readRaw();
        assertTrue(mustAnswer.contains(" CHECKPOINT_WAIT "));
        assertTrue(mustAnswer.contains("Your direction is ready"));
        b.send("MOVE DOWN"); b.expectRawSilence();
        b.send("ANSWER " + question[1] + " wrong");
        assertTrue(b.readRaw().contains(" CLUE_SUBMITTED "));
        assertFloorView(b.until("VIEW "));
        assertEquals("CHECKPOINT 1 1 1 1", b.untilRaw("CHECKPOINT "));
        assertEquals("HINT At Choice 1, go RIGHT.", a.readRaw());
        assertEquals("CHECKPOINT 1 1 1 1", a.readRaw());
        a.expectRawSilence(); b.expectRawSilence();
        for (Client me : List.of(a, b)) {
            Client other = me == a ? b : a;
            me.send("MOVE DOWN");
            assertTrue(me.until("VIEW ").startsWith("VIEW 5 "));
            me.until("HIDE_PLAYERS"); other.until("HIDE_PLAYERS");
            assertEquals("CHECKPOINT 0 0 0 1", me.untilRaw("CHECKPOINT "));
        }
        a.expectRawSilence(); b.expectRawSilence();
    }

    @Test public void socketMovementAndCancellationInvalidateIdsWithoutLeakingPrompts() throws Exception {
        Client a = connect(); a.send("JOIN A"); a.until("HIDE_PLAYERS");
        Client b = connect(); b.send("JOIN B"); b.until("HIDE_PLAYERS"); a.until("HIDE_PLAYERS"); started(a, b);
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

    @Test public void ordinaryServerDoesNotAcceptShortcutOrClientEnableCommands() throws Exception {
        assertNull(startupWarning);
        Client a = connect(); a.send("JOIN A"); a.until("HIDE_PLAYERS");
        Client b = connect(); b.send("JOIN B"); b.until("HIDE_PLAYERS"); a.until("HIDE_PLAYERS"); started(a, b);
        a.send("MOVE DOWN"); a.until("VIEW "); a.until("HIDE_PLAYERS");
        a.send("INTERACT");
        String[] q = a.until("QUESTION ").split(" ", 4);
        a.send("ANSWER " + q[1] + " qqq");
        assertTrue(a.read().contains(" RETRY "));
        a.send("--dev-shortcuts"); a.expectSilence();
        a.send("ANSWER " + q[1] + " qqq");
        assertTrue(a.read().contains(" RETRY "));
    }

    @Test public void explicitServerFlagUsesNormalTraversalAndCurrentQuestionVictoryFlow()
            throws Exception {
        stopServer(); startServer(true);
        assertNotNull(startupWarning);
        assertTrue(startupWarning.contains("--dev-shortcuts"));
        assertTrue(startupWarning.contains("assessed demo and submission"));
        Client a = connect(); a.send("JOIN A"); a.until("HIDE_PLAYERS");
        Client b = connect(); b.send("JOIN B"); b.until("HIDE_PLAYERS"); a.until("HIDE_PLAYERS"); started(a, b);
        finishRoute(a, b, 0); finishRoute(b, a, 1);
        chatBarrier(a, b);
        a.send("INTERACT");
        FinalFrame question = finalFrame(a, 0);
        assertEquals(question, finalFrame(b, 0));
        a.send("ANSWER " + question.token() + " QQQ");
        assertTrue(a.read().contains(" RETRY "));
        for (int progress = 0; progress < 3; progress++) {
            Client answerer = progress % 2 == 0 ? a : b;
            answerer.send("ANSWER forged:q999 qqq");
            assertTrue(answerer.read().contains(" STALE "));
            answerer.send("ANSWER " + question.token() + "   qqq  ");
            assertTrue(answerer.until("INTERACTION ")
                    .contains(progress == 2 ? " FINAL_COMPLETE " : " FINAL_ADVANCED "));
            if (progress < 2) {
                FinalFrame next = finalFrame(a, progress + 1);
                assertEquals(next, finalFrame(b, progress + 1));
                answerer.send("ANSWER " + question.token() + " qqq");
                assertTrue(answerer.read().contains(" STALE "));
                question = next;
            } else {
                for (Client client : List.of(a, b)) {
                    assertEquals("FINAL_PROGRESS " + question.session() + " 3 3",
                            client.until("FINAL_PROGRESS "));
                    assertEquals("FINAL_EXIT " + question.session() + " 0", client.until("FINAL_EXIT "));
                }
                walk(a,b,0,new int[]{a.row,a.col},5,23,3);
                a.until("FINAL_EXIT "); b.until("FINAL_EXIT ");
                walk(b,a,1,new int[]{b.row,b.col},5,23,3);
                for (Client client : List.of(a,b)) {
                    assertEquals("WIN " + question.session() + " "
                            + com.convergence.game.FinalPuzzle.VICTORY_MESSAGE, client.until("WIN "));
                    client.send("ANSWER " + question.token() + " qqq");
                    assertTrue(client.read().contains(" FINISHED "));
                    client.expectSilence();
                }
            }
        }
    }

    // Find a trap-free path using only gates already opened by this route.

    private String walk(Client me, Client other, int team, int[] position, int row, int col,
                        int openedGates) throws Exception {
        var maze = com.convergence.game.Maze.load();
        position[0] = me.row; position[1] = me.col;
        openedGates = Math.max(openedGates, me.openedGates);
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
                var finale = maze.object(com.convergence.game.Maze.SHARED, 'F', 0);
                if (!maze.permits(team,r,c) || maze.tile(r,c) == 'T' || parent.containsKey(next)
                        || com.convergence.common.FinaleLayout.jarCell(finale.row(), finale.col(), r, c)
                        || com.convergence.common.FinaleLayout.crossesFence(finale.row(),finale.col(),
                                point[1]+.5,point[0]+.5,c+.5,r+.5)) continue;
                var object = maze.objectAt(r, c);
                if (object != null && object.type() == 'G'
                        && object.number() > openedGates) continue;
                parent.put(next, from); direction.put(next, names[i]); queue.add(new int[]{r,c});
            }
        }
        assertTrue("Reachable target " + target, parent.containsKey(target));
        java.util.List<String> path = new java.util.ArrayList<>();
        for (String cursor = target; !cursor.equals(start); cursor = parent.get(cursor)) {
            path.add(direction.get(cursor));
        }
        java.util.Collections.reverse(path);
        String view = null;
        for (String step : path) view = move(me, other, step);
        position[0] = row; position[1] = col;
        return view;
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

    @Test public void optionalKeyHintsArePrivateStableAndRejectForgedAndMovedRequests() throws Exception {
        Client a = connect(); a.send("JOIN A"); a.until("HIDE_PLAYERS");
        Client b = connect(); b.send("JOIN B"); b.until("HIDE_PLAYERS"); a.until("HIDE_PLAYERS"); started(a, b);
        Client observer = connect();
        move(a, b, "DOWN");
        a.send("INTERACT");
        String[] question = a.until("QUESTION ").split(" ", 4);
        a.send("REQUEST_HINT " + question[1]);
        boolean numeric = com.convergence.game.KeyProgressTest.solution(question[3]).matches("[0-9]+");
        String prefix = numeric ? "INTERACTION " : "QUESTION_HINT ";
        String first = a.until(prefix);
        assertTrue(first.startsWith(prefix + question[1] + " "));
        if (numeric) assertTrue(first.contains(" UNAVAILABLE "));
        a.send("REQUEST_HINT " + question[1]);
        assertEquals(first, a.until(prefix));
        b.expectSilence(); observer.expectSilence();
        b.send("REQUEST_HINT " + question[1]);
        assertTrue(b.until("INTERACTION ").contains(" STALE "));
        observer.send("REQUEST_HINT " + question[1]);
        assertTrue(observer.until("INTERACTION ").contains(" STALE "));
        a.send("INTERACT");
        assertArrayEquals(question, a.until("QUESTION ").split(" ", 4));
        move(a, b, "UP");
        a.send("REQUEST_HINT " + question[1]);
        assertTrue(a.until("INTERACTION ").contains(" STALE "));
    }

    @Test public void freeStepsArePrivateSmallAndCannotSwitchBackToWholeTileMoves() throws Exception {
        Client a=connect();a.send("JOIN A");a.until("HIDE_PLAYERS");
        Client b=connect();b.send("JOIN B");b.until("HIDE_PLAYERS");a.until("HIDE_PLAYERS");started(a,b);
        Client observer=connect();
        a.send("STEP STOP");
        String initial=a.until("MOTION ");
        assertTrue(initial.startsWith("MOTION 1 2 3 0 0 DOWN "));
        assertTrue(initial.endsWith(" SNAP"));
        long previous=Long.parseLong(initial.split(" ")[7]);
        for(int i=1;i<=3;i++) {
            Thread.sleep(55);
            a.send("STEP DOWN");
            String[] motion=a.until("MOTION ").split(" ");
            assertEquals("2",motion[2]);assertEquals("3",motion[3]);
            assertEquals(i*com.convergence.common.GameConfig.WALK_STEP_UNITS,Integer.parseInt(motion[5]));
            assertTrue(Long.parseLong(motion[7])>previous);
            previous=Long.parseLong(motion[7]);
        }
        b.expectSilence();observer.expectSilence();
        a.send("MOVE DOWN");a.expectSilence();
        a.send("STEP STOP");assertTrue(a.until("MOTION ").endsWith(" HOLD"));
        a.send("CHAT free movement works");
        assertEquals("CHAT A : free movement works",a.until("CHAT "));
        assertEquals("CHAT A : free movement works",b.until("CHAT "));
    }

    @Test public void freeTrapEntryReturnsExactlyOnceWithASnapAndOnePenalty() throws Exception {
        Client a=connect();a.send("JOIN A");a.until("HIDE_PLAYERS");
        Client b=connect();b.send("JOIN B");b.until("HIDE_PLAYERS");a.until("HIDE_PLAYERS");started(a,b);
        move(a,b,"DOWN");move(a,b,"DOWN");completeCheckpoint(a,b,1);
        chatBarrier(a,b);
        a.send("STEP STOP");a.until("MOTION ");
        boolean trapped=false;
        for(int i=0;i<55 && !trapped;i++) {
            Thread.sleep(55);a.send("STEP RIGHT");
            boolean notification=false;
            String motion;
            for(;;) {
                String frame=a.read();
                if(frame.startsWith("TRAP ")) { assertFalse(notification);notification=true; }
                if(frame.startsWith("MOTION ")) { motion=frame;break; }
            }
            if(notification) {
                assertTrue(motion.startsWith("MOTION 1 4 3 0 0 RIGHT "));
                assertTrue(motion.endsWith(" SNAP"));trapped=true;
            }
        }
        assertTrue("Must reach and return from the trap",trapped);
        b.penalizedTime();
        a.send("STEP STOP");assertTrue(a.until("MOTION ").endsWith(" HOLD"));
    }

    @Test public void sharedCentrePublishesFractionalPositionsOnlyToAllocatedVisiblePlayers() throws Exception {
        Client a=connect();a.send("JOIN A");a.until("HIDE_PLAYERS");
        Client b=connect();b.send("JOIN B");b.until("HIDE_PLAYERS");a.until("HIDE_PLAYERS");started(a,b);
        finishRoute(a,b,0);finishRoute(b,a,1);chatBarrier(a,b);
        Client observer=connect();
        a.send("STEP STOP");a.until("MOTION 1 ");
        b.send("STEP STOP");b.until("MOTION 2 ");
        Thread.sleep(55);b.send("STEP LEFT");
        String own=b.until("MOTION 2 ");
        String partner=a.until("MOTION 2 ");
        assertEquals(own,partner);
        assertTrue(own.startsWith("MOTION 2 6 24 -"
                + com.convergence.common.GameConfig.WALK_STEP_UNITS + " 0 LEFT "));
        observer.expectSilence();
    }

    private static class Client implements AutoCloseable {
        final Socket socket;
        final BufferedReader in;
        final PrintWriter out;
        boolean captureTime;
        int route = -1, row, col, openedGates, questionClue;
        final Set<Integer> submitted = new java.util.HashSet<>();
        final Set<Integer> collected = new java.util.HashSet<>();
        final java.util.Map<Integer, String> keyPrompts = new java.util.HashMap<>();
        // Network-layer lines (com.convergence.net) are not part of these gameplay checks.
        static final Set<String> NETWORK_ONLY = Set.of("LOBBY", "SESSION", "ROUND_END", "PAUSE",
                "RESUME", "RESTART", "RESTORE_BEGIN", "RESTORE_END");
        final java.util.ArrayDeque<String> pending = new java.util.ArrayDeque<>();
        boolean started, waitingForStart;
        Client(int port) throws IOException {
            socket = new Socket();
            socket.connect(new InetSocketAddress("127.0.0.1",port),3000);
            socket.setSoTimeout(3000);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(),StandardCharsets.UTF_8));
            out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(),StandardCharsets.UTF_8),true);
        }
        // A joining test player presses Ready straight away, like a player in the lobby.
        void send(String text) {
            out.println(text);
            if (text.startsWith("JOIN ")) out.println("READY");
        }
        // Next gameplay line: answers PING, records START, skips network-layer lines.
        private String nextLine() throws IOException {
            while (true) {
                String text = in.readLine();
                if (text == null) throw new EOFException("Unexpected socket close");
                String command = text.split(" ", 2)[0];
                if (command.equals("PING")) { out.println("PONG " + text.split(" ")[1]); continue; }
                if (command.equals("START")) {
                    started = true;
                    if (waitingForStart) return null;
                    continue;
                }
                if (NETWORK_ONLY.contains(command)) continue;
                return text;
            }
        }
        void awaitStart() throws IOException {
            waitingForStart = true;
            try {
                while (!started) {
                    String text = nextLine();
                    if (text != null) pending.add(text);   // keep gameplay lines for later reads
                }
            } finally { waitingForStart = false; }
        }
        String read() throws IOException {
            String text;
            do { text = readRaw(); } while (text.startsWith("CHECKPOINT "));
            return text;
        }
        String readRaw() throws IOException {
            String text;
            do { text = pending.isEmpty() ? nextLine() : pending.poll(); }
            while (text.startsWith("TIME ") && !captureTime
                    || text.startsWith("QUESTION_HINT_AVAILABLE "));
            String[] p = text.split(" ", 4);
            if (p[0].equals("WELCOME")) route = Integer.parseInt(p[2]);
            if (p[0].equals("VIEW")) { row = Integer.parseInt(p[1]); col = Integer.parseInt(p[2]); }
            if (p[0].equals("KEY_FOUND")) collected.add(Integer.parseInt(p[2]));
            if (p[0].equals("GATE_OPEN")) openedGates = Math.max(openedGates, Integer.parseInt(p[2]));
            if (p[0].equals("QUESTION")) {
                var object = com.convergence.game.Maze.load().objectAt(row, col);
                if (p[2].equals("CLUE")) questionClue = object.number();
                if (p[2].equals("KEY")) keyPrompts.put(object.number(), p[3]);
            }
            if (p[0].equals("INTERACTION")
                    && p[2].equals("CLUE_SUBMITTED")) {
                submitted.add(questionClue);
            }
            return text;
        }
        String until(String prefix) throws IOException {
            captureTime = prefix.startsWith("TIME ");
            try {
                for (int n=0;n<100;n++) { String text=read(); if(text.startsWith(prefix)) return text; }
                throw new AssertionError("Did not receive " + prefix);
            } finally { captureTime = false; }
        }
        String untilRaw(String prefix) throws IOException {
            for (int n = 0; n < 30; n++) {
                String text = readRaw();
                if (text.startsWith(prefix)) return text;
            }
            throw new AssertionError("Did not receive " + prefix);
        }
        void expectRawSilence() throws IOException {
            socket.setSoTimeout(200);
            try { fail("Unexpected message: " + readRaw()); }
            catch (SocketTimeoutException expected) { /* no repeated checkpoint status or leaks */ }
            finally { socket.setSoTimeout(3000); }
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
