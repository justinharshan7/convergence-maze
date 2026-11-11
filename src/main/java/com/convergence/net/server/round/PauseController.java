package com.convergence.net.server.round;

/**
 * OWNER: Rathishan M. (networking).
 * Owns the one recovery countdown: start it when the round pauses, cancel it when the round
 * resumes or ends. At most one countdown runs at a time.
 */
public final class PauseController {

    private final int windowSeconds;
    private final long tickMillis;
    private ReconnectCountdown countdown;

    public PauseController(int windowSeconds, long tickMillis) {
        if (windowSeconds < 1) throw new IllegalArgumentException("windowSeconds must be at least 1");
        this.windowSeconds = windowSeconds;
        this.tickMillis = tickMillis;
    }

    public int windowSeconds() { return windowSeconds; }

    /** Starts the countdown unless one is already running. */
    public synchronized void begin(ReconnectCountdown.Listener listener) {
        if (countdown != null && countdown.isAlive()) return;
        countdown = new ReconnectCountdown(windowSeconds, tickMillis, listener);
        countdown.start();
    }

    /** Cancels the countdown if one is running. */
    public synchronized void cancel() {
        if (countdown != null) countdown.shutdown();
        countdown = null;
    }

    public synchronized boolean isActive() { return countdown != null && countdown.isRunning(); }
}
