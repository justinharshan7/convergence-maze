package com.convergence.net.client.connect;

import com.convergence.net.common.ConnectionException;
import com.convergence.net.common.NetError;

import java.io.IOException;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.NoRouteToHostException;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;

/**
 * OWNER: Rathishan M. (networking).
 * Opens a TCP socket with a connect timeout (the lecture's new Socket(ip, port) can hang on a
 * wrong IP) and turns every failure into a ConnectionException with a clear NetError.
 */
public final class SocketConnector {

    private SocketConnector() { }

    public static Socket open(String host, int port, int timeoutMillis) throws ConnectionException {
        if (host == null || host.isBlank()) {
            throw new ConnectionException(NetError.UNKNOWN_HOST, "empty address");
        }
        String where = host.strip() + ":" + port;
        InetSocketAddress address = new InetSocketAddress(host.strip(), port);
        if (address.isUnresolved()) throw new ConnectionException(NetError.UNKNOWN_HOST, where);
        Socket socket = new Socket();
        try {
            socket.connect(address, timeoutMillis);
            socket.setTcpNoDelay(true);
            return socket;
        } catch (SocketTimeoutException e) {
            closeQuietly(socket);
            throw new ConnectionException(NetError.TIMEOUT, where, e);
        } catch (ConnectException e) {
            closeQuietly(socket);
            String text = String.valueOf(e.getMessage()).toLowerCase();
            NetError error = text.contains("timed out") ? NetError.TIMEOUT : NetError.REFUSED;
            throw new ConnectionException(error, where, e);
        } catch (UnknownHostException e) {
            closeQuietly(socket);
            throw new ConnectionException(NetError.UNKNOWN_HOST, where, e);
        } catch (NoRouteToHostException e) {
            closeQuietly(socket);
            throw new ConnectionException(NetError.TIMEOUT, where, e);
        } catch (IOException e) {
            closeQuietly(socket);
            throw new ConnectionException(NetError.NETWORK, where + ": " + e.getMessage(), e);
        }
    }

    private static void closeQuietly(Socket socket) {
        try { socket.close(); } catch (IOException ignored) { }
    }
}
