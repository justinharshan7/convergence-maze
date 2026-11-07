package com.convergence.server;

import com.convergence.common.GameConfig;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ScheduledFuture;
import java.util.function.IntConsumer;

/**
 * OWNER: Features part (Member 2 or 3). The shared game timer (runs on the server).
 * Counts down once per second after both players join; traps share the same clock.
 * Full round restart and question reassignment belong to the round lifecycle.
 */
public class GameTimer implements AutoCloseable {
    private int secondsLeft = GameConfig.GAME_SECONDS;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "game-countdown");
        thread.setDaemon(true);
        return thread;
    });
    private final IntConsumer onTime;
    private final Runnable onLoss;
    private boolean started;
    private boolean finished;
    private boolean stopped;
    private ScheduledFuture<?> task;

    public GameTimer() { this(seconds -> {}, () -> {}); }

    public GameTimer(IntConsumer onTime, Runnable onLoss) {
        this.onTime = onTime;
        this.onLoss = onLoss;
    }

    /** Idempotent: duplicate or concurrent joins cannot start a second countdown. */
    public synchronized void start() {
        if (started || finished || stopped || scheduler.isShutdown()) return;
        started = true;
        task = scheduler.scheduleAtFixedRate(this::tick, 1, 1, TimeUnit.SECONDS);
    }

    synchronized void tick() {
        if (started && !finished) subtract(1);
    }

    public synchronized boolean isFinished() { return finished; }

    public synchronized int getSecondsLeft() { return secondsLeft; }

    public synchronized void subtract(int seconds) {
        if (seconds < 0) throw new IllegalArgumentException("Negative penalty");
        if (finished || stopped || seconds == 0) return;
        secondsLeft = Math.max(0, secondsLeft - seconds);
        onTime.accept(secondsLeft);
        if (secondsLeft == 0) {
            finished = true;
            if (task != null) task.cancel(false);
            onLoss.run();
        }
    }

    /** Reset the clock without automatically starting another round. */
    public synchronized void reset() {
        if (task != null) task.cancel(false);
        started = false;
        stopped = false;
        finished = false;
        secondsLeft = GameConfig.GAME_SECONDS;
    }

    /** Stop after victory without publishing timeout or changing the remaining time. */
    public synchronized void stop() {
        stopped = true;
        started = false;
        if (task != null) task.cancel(false);
    }

    @Override public synchronized void close() { scheduler.shutdownNow(); }
}
