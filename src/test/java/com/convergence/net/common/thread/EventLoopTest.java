package com.convergence.net.common.thread;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class EventLoopTest {

    private EventLoop loop;

    @Before public void startLoop() {
        loop = new EventLoop("test-events");
        loop.start();
    }

    @After public void stopLoop() { loop.shutdown(); }

    @Test public void runsEventsInTheOrderTheyWereSubmitted() throws Exception {
        List<Integer> order = new CopyOnWriteArrayList<>();
        for (int i = 1; i <= 50; i++) {
            int n = i;
            loop.submit(() -> order.add(n));
        }
        assertTrue(loop.awaitIdle(2000));
        assertEquals(50, order.size());
        for (int i = 0; i < 50; i++) assertEquals(Integer.valueOf(i + 1), order.get(i));
    }

    @Test public void aFailingEventDoesNotStopTheLoop() throws Exception {
        List<String> seen = new CopyOnWriteArrayList<>();
        loop.submit(() -> { throw new IllegalStateException("broken event (expected in this test)"); });
        loop.submit(() -> seen.add("still running"));
        assertTrue(loop.awaitIdle(2000));
        assertEquals(List.of("still running"), seen);
        assertTrue(loop.isAlive());
    }

    @Test public void shutdownStopsTheThread() throws Exception {
        loop.shutdown();
        loop.join(2000);
        assertFalse(loop.isAlive());
        assertFalse(loop.isRunning());
        assertFalse(loop.awaitIdle(100));   // events after shutdown are ignored
    }
}
