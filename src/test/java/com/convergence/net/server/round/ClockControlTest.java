package com.convergence.net.server.round;

import com.convergence.server.GameTimer;
import org.junit.Test;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

public class ClockControlTest {

    @Test public void pauseFreezesAndResumeContinuesFromTheSameSecond() {
        List<Integer> published = new CopyOnWriteArrayList<>();
        try (ClockControl clock = new ClockControl(() -> new GameTimer(published::add, () -> { }))) {
            clock.start();
            clock.current().subtract(100);                    // e.g. a trap penalty and ticks
            assertEquals(1100, clock.secondsLeft());

            clock.pause();
            assertTrue(clock.isPaused());
            clock.current().subtract(5);                      // a stopped timer ignores this
            clock.pause();                                    // pausing twice changes nothing
            assertEquals(1100, clock.secondsLeft());

            GameTimer before = clock.current();
            clock.resume();
            assertFalse(clock.isPaused());
            assertNotSame(before, clock.current());
            assertEquals(1100, clock.current().getSecondsLeft());
            assertEquals(Integer.valueOf(1100), published.get(published.size() - 1));
            clock.resume();                                   // not paused: nothing happens
            assertEquals(1100, clock.secondsLeft());
        }
    }

    @Test public void resetGivesFullTimeWithoutStarting() {
        try (ClockControl clock = new ClockControl(() -> new GameTimer(s -> { }, () -> { }))) {
            clock.start();
            clock.current().subtract(300);
            clock.pause();
            clock.reset();
            assertFalse(clock.isPaused());
            assertEquals(1200, clock.secondsLeft());
            assertFalse(clock.current().isFinished());
        }
    }
}
