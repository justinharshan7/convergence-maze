package com.convergence.net.common.thread;

/**
 * OWNER: Rathishan M. (networking).
 * Base class for every network thread (same idea as the lecture's "extends Thread" + run()).
 * TEMPLATE METHOD pattern: run() owns the loop and the safe stop; a subclass only fills in
 * setUp(), loopOnce() and tearDown(). Unlike the lecture's while(true), this loop can be stopped.
 */
public abstract class StoppableThread extends Thread {

    private volatile boolean running = true;

    protected StoppableThread(String name) {
        super(name);
        setDaemon(true);   // never keeps the program alive on its own
    }

    @Override
    public final void run() {
        try {
            setUp();
            while (running && !isInterrupted()) {
                loopOnce();
            }
        } catch (InterruptedException e) {
            // shutdown() interrupted a sleep or a wait: a normal stop
        } catch (Exception e) {
            if (running) onError(e);
        } finally {
            running = false;
            tearDown();
        }
    }

    /** Runs once before the loop, e.g. open a socket. */
    protected void setUp() throws Exception { }

    /** One pass of the loop, e.g. read one message. */
    protected abstract void loopOnce() throws Exception;

    /** Runs once after the loop, e.g. close a socket. */
    protected void tearDown() { }

    protected void onError(Exception e) {
        System.out.println(getName() + " stopped: " + e);
    }

    /** Called by shutdown(): close a socket here so a blocking accept()/receive() returns. */
    protected void unblock() { }

    /** Asks the thread to stop. Safe to call more than once. */
    public final void shutdown() {
        running = false;
        interrupt();
        unblock();
    }

    public final boolean isRunning() { return running; }
}
