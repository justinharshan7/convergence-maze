package com.convergence.server;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;

public class GameTimerTest {
    @Test public void victoryPublicationStopsClockAndPreventsLaterTimeout() {
        List<String> messages = new ArrayList<>();
        GameServer server = new GameServer() {
            @Override public void broadcast(String message) { messages.add(message); }
        };
        try (GameTimer timer = server.getTimer()) {
            timer.start();
            timer.tick();
            server.publishFinal(new com.convergence.game.FinalPuzzle.Snapshot("test", "-", 3, 3, 0, ""));
            int remaining = timer.getSecondsLeft();
            messages.clear();
            timer.tick();
            timer.subtract(1200);
            timer.start();
            timer.tick();
            assertEquals(remaining, timer.getSecondsLeft());
            assertTrue(messages.isEmpty());
        }
    }
    @Test public void waitsForStartAndExpiresExactlyOnce() {
        List<Integer> times = new ArrayList<>();
        int[] losses = {0};
        try (GameTimer timer = new GameTimer(times::add, () -> losses[0]++)) {
            timer.tick();
            assertEquals(1200, timer.getSecondsLeft());
            assertTrue(times.isEmpty());
            timer.start();
            timer.start();
            for (int i = 0; i < 1200; i++) timer.tick();
            timer.tick();
            timer.subtract(60);
            timer.start();
            assertEquals(0, timer.getSecondsLeft());
            assertEquals(1200, times.size());
            assertEquals(Integer.valueOf(1199), times.get(0));
            assertEquals(Integer.valueOf(0), times.get(1199));
            assertEquals(1, losses[0]);
            assertTrue(timer.isFinished());
        }
    }

    @Test public void penaltiesAndTicksShareClockAndPenaltyCanEndRound() {
        List<Integer> times = new ArrayList<>();
        int[] losses = {0};
        try (GameTimer timer = new GameTimer(times::add, () -> losses[0]++)) {
            timer.start();
            timer.tick();
            timer.subtract(60);
            assertEquals(1139, timer.getSecondsLeft());
            timer.subtract(1200);
            assertEquals(List.of(1199, 1139, 0), times);
            assertEquals(1, losses[0]);
            timer.reset();
            timer.tick();
            assertEquals(1200, timer.getSecondsLeft());
            assertFalse(timer.isFinished());
        }
    }

    @Test public void schedulerActuallyTicksAfterStart() throws Exception {
        CountDownLatch tick = new CountDownLatch(1);
        try (GameTimer timer = new GameTimer(seconds -> tick.countDown(), () -> {})) {
            timer.start();
            assertTrue("Scheduled tick", tick.await(3, TimeUnit.SECONDS));
            assertTrue(timer.getSecondsLeft() < 1200);
        }
    }
}
