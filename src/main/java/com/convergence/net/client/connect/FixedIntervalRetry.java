package com.convergence.net.client.connect;

import com.convergence.net.common.NetConfig;

/**
 * OWNER: Rathishan M. (networking).
 * Retry every {@code intervalMillis} until {@code windowMillis} have passed since the drop.
 * The default matches the server's one-minute recovery window, retrying every 2 seconds.
 */
public final class FixedIntervalRetry implements RetryPolicy {

    private final long windowMillis;
    private final long intervalMillis;

    public FixedIntervalRetry(long windowMillis, long intervalMillis) {
        if (windowMillis < 1 || intervalMillis < 1) throw new IllegalArgumentException("positive values");
        this.windowMillis = windowMillis;
        this.intervalMillis = intervalMillis;
    }

    public static FixedIntervalRetry standard() {
        return new FixedIntervalRetry(NetConfig.RECONNECT_WINDOW_SECONDS * 1000L, NetConfig.RECONNECT_RETRY_MS);
    }

    @Override public boolean canRetry(int attempt, long elapsedMillis) {
        return attempt >= 1 && elapsedMillis < windowMillis;
    }

    @Override public long delayMillis(int attempt) { return attempt <= 1 ? 0 : intervalMillis; }

    @Override public int secondsLeft(long elapsedMillis) {
        return (int) Math.max(0, (windowMillis - elapsedMillis + 999) / 1000);
    }
}
