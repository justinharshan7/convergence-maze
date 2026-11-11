package com.convergence.net.server.round;

import com.convergence.net.common.thread.StoppableThread;

/**
 * OWNER: Rathishan M. (networking).
 * Lecture-style timing thread: counts the recovery window down once per second
 * (window, window-1, ... 1) and then reports that it expired. shutdown() cancels it.
 */
public final class ReconnectCountdown extends StoppableThread {

    /** Receives the countdown (called on this thread). */
    public interface Listener {
        void onTick(int secondsLeft);
        void onExpired();
    }

    private final Listener listener;
    private final long tickMillis;
    private int secondsLeft;

    public ReconnectCountdown(int seconds, long tickMillis, Listener listener) {
        super("reconnect-countdown");
        if (seconds < 1) throw new IllegalArgumentException("seconds must be at least 1");
        this.secondsLeft = seconds;
        this.tickMillis = tickMillis;
        this.listener = listener;
    }

    @Override
    protected void loopOnce() throws InterruptedException {
        Thread.sleep(tickMillis);
        if (!isRunning()) return;
        secondsLeft--;
        if (secondsLeft > 0) {
            listener.onTick(secondsLeft);
        } else {
            listener.onExpired();
            shutdown();   // stop after reporting once
        }
    }
}
