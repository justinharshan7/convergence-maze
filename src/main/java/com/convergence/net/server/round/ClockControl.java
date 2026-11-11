package com.convergence.net.server.round;

import com.convergence.common.GameConfig;
import com.convergence.server.GameTimer;

import java.util.function.Supplier;

/**
 * OWNER: Rathishan M. (networking).
 * Pause / resume / fresh-round control of the shared clock WITHOUT editing GameTimer
 * (Anusikan's file, which has start, stop, reset and subtract but no pause).
 *
 *   pause():  remember the seconds left, stop the current timer.
 *   resume(): make a new timer, subtract the time already used, start it.
 *   reset():  GameTimer.reset() on the current timer (the agreed reset interface).
 *
 * If GameTimer later gains pause()/resume(), only this class changes.
 */
public final class ClockControl implements AutoCloseable {

    private final Supplier<GameTimer> newTimer;
    private GameTimer timer;
    private int pausedSeconds = -1;   // -1 = not paused

    public ClockControl(Supplier<GameTimer> newTimer) {
        this.newTimer = newTimer;
        this.timer = newTimer.get();
    }

    /** The timer in use now (it changes after resume()). */
    public synchronized GameTimer current() { return timer; }

    public synchronized void start() { timer.start(); }

    public synchronized boolean isPaused() { return pausedSeconds >= 0; }

    /** Freezes the clock. Nothing happens if it is already paused or finished. */
    public synchronized void pause() {
        if (pausedSeconds >= 0 || timer.isFinished()) return;
        pausedSeconds = timer.getSecondsLeft();
        timer.stop();
    }

    /** Continues from the frozen value with a new timer. */
    public synchronized void resume() {
        if (pausedSeconds < 0) return;
        int used = GameConfig.GAME_SECONDS - pausedSeconds;
        GameTimer old = timer;
        timer = newTimer.get();
        if (used > 0) timer.subtract(used);   // also publishes TIME <pausedSeconds>
        timer.start();
        pausedSeconds = -1;
        old.close();
    }

    /** Victory: stop without publishing a timeout. */
    public synchronized void stop() { timer.stop(); }

    /** Fresh round: full time, not started (GameTimer.reset). */
    public synchronized void reset() {
        pausedSeconds = -1;
        timer.reset();
    }

    public synchronized int secondsLeft() {
        return pausedSeconds >= 0 ? pausedSeconds : timer.getSecondsLeft();
    }

    @Override
    public synchronized void close() { timer.close(); }
}
