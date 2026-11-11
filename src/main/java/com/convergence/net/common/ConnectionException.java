package com.convergence.net.common;

import java.io.IOException;

/**
 * OWNER: Rathishan M. (networking).
 * A connection problem with its NetError type, so the UI can show a clear message.
 * It is an IOException, so existing "catch (IOException e)" code keeps working.
 */
public final class ConnectionException extends IOException {

    private static final long serialVersionUID = 1L;

    private final NetError error;

    public ConnectionException(NetError error, String detail, Throwable cause) {
        super(detail == null ? error.userMessage() : error.userMessage() + " (" + detail + ")", cause);
        this.error = error;
    }

    public ConnectionException(NetError error, String detail) { this(error, detail, null); }

    public NetError error() { return error; }
}
