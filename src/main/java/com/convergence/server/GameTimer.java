package com.convergence.server;

import com.convergence.common.GameConfig;

/**
 * OWNER: Features part (Member 2 or 3). The shared game timer (runs on the server).
 * Already working: seconds left and subtract (a trap takes 1 minute).
 * TODO: a thread that counts down every second, broadcasts TIME <secondsLeft> to all players,
 *   and tells the game when time is up (LOSE + restart with the same map and new questions).
 */
public class GameTimer {
    private int secondsLeft = GameConfig.GAME_SECONDS;

    public synchronized int getSecondsLeft() { return secondsLeft; }

    public synchronized void subtract(int seconds) {
        secondsLeft = Math.max(0, secondsLeft - seconds);
    }

    public synchronized void reset() { secondsLeft = GameConfig.GAME_SECONDS; }
}
