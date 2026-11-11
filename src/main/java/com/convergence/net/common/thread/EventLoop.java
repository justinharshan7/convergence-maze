package com.convergence.net.common.thread;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * OWNER: Rathishan M. (networking).
 * PRODUCER-CONSUMER: many client threads put events in a queue; this ONE thread runs them
 * in order. Because only this thread changes the lobby/round state, the network layer holds
 * no lock while it calls the game server, so it cannot deadlock with the timer thread.
 */
public final class EventLoop extends StoppableThread {

    private final BlockingQueue<Runnable> queue = new LinkedBlockingQueue<>();

    public EventLoop(String name) {
        super(name);
    }

    /** Adds an event to the queue (called from any thread). Ignored after shutdown. */
    public void submit(Runnable event) {
        if (event == null) throw new IllegalArgumentException("event");
        if (isRunning()) queue.add(event);
    }

    @Override
    protected void loopOnce() throws InterruptedException {
        Runnable event = queue.take();   // waits until an event arrives
        try {
            event.run();
        } catch (RuntimeException e) {
            // One broken event must not stop the whole network layer.
            System.out.println(getName() + " event failed: " + e);
        }
    }

    /** For tests: waits until every event submitted before this call has run. */
    public boolean awaitIdle(long timeoutMillis) throws InterruptedException {
        CountDownLatch done = new CountDownLatch(1);
        submit(done::countDown);
        return done.await(timeoutMillis, TimeUnit.MILLISECONDS);
    }
}
