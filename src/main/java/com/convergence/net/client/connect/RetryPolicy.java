package com.convergence.net.client.connect;

/**
 * OWNER: Rathishan M. (networking).
 * STRATEGY pattern: decides whether and when to try reconnecting again.
 * NetworkClient uses it without knowing the exact rule.
 */
public interface RetryPolicy {

    /** May attempt number {@code attempt} (1, 2, ...) start, {@code elapsedMillis} after the drop? */
    boolean canRetry(int attempt, long elapsedMillis);

    /** How long to wait before attempt {@code attempt}. */
    long delayMillis(int attempt);

    /** Seconds left in the recovery window (for the UI), never negative. */
    int secondsLeft(long elapsedMillis);
}
