package com.convergence.client;

import com.convergence.common.Protocol;
import com.convergence.net.client.ClientSession;
import com.convergence.net.client.connect.FixedIntervalRetry;
import com.convergence.net.client.connect.RetryPolicy;
import com.convergence.net.client.connect.SocketConnector;
import com.convergence.net.common.NetConfig;
import com.convergence.net.common.NetError;
import com.convergence.net.common.NetMessage;
import com.convergence.net.common.NetProtocol;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.function.Consumer;

/**
 * OWNER: Server part (Rathishan M.). Client-side connection + listener thread.
 *
 * - connect(): 5 s connect timeout; failures throw ConnectionException with a NetError.
 * - Every received line goes to ClientSession first (PING -> PONG, SESSION token, restore
 *   SYNCED, lobby/pause/round events); game lines are passed on to onMessage as before.
 * - Silence for longer than the heartbeat timeout, or a socket error, starts automatic
 *   reconnection with RECONNECT &lt;token&gt; (every 2 s for up to 30 s). onDisconnect runs only
 *   when the connection is finally lost.
 */
public class NetworkClient {

    private static volatile Consumer<ClientSession> sessionObserver = session -> { };

    /** Development/UI seam: called with the ClientSession of every NetworkClient created later. */
    public static void observeSessions(Consumer<ClientSession> observer) {
        sessionObserver = observer == null ? session -> { } : observer;
    }

    private final ClientSession session = new ClientSession();
    private final RetryPolicy retry;
    private final int readTimeoutMillis;
    private volatile Socket socket;
    private volatile PrintWriter out;
    private volatile boolean closing;
    private volatile String host;
    private volatile int port = Protocol.PORT;

    public NetworkClient() { this(FixedIntervalRetry.standard(), NetConfig.HEARTBEAT_TIMEOUT_MS); }

    /** Custom retry rule and read timeout (tests use short values). */
    public NetworkClient(RetryPolicy retry, int readTimeoutMillis) {
        this.retry = retry;
        this.readTimeoutMillis = readTimeoutMillis;
        session.setSender(this::send);
        sessionObserver.accept(session);
    }

    /** Lobby/round events, ready(), returnToLobby() and the reconnection token. */
    public ClientSession session() { return session; }

    public void connect(String host, Consumer<String> onMessage) throws IOException {
        connect(host, onMessage, () -> {});
    }

    public void connect(String host, Consumer<String> onMessage, Runnable onDisconnect)
            throws IOException {
        connect(host, Protocol.PORT, onMessage, onDisconnect);
    }

    /** Connects (or throws ConnectionException) and starts the listener thread. */
    public void connect(String host, int port, Consumer<String> onMessage, Runnable onDisconnect)
            throws IOException {
        this.host = host;
        this.port = port;
        closing = false;
        Socket first = SocketConnector.open(host, port, NetConfig.CONNECT_TIMEOUT_MS);
        BufferedReader in = attach(first);
        Thread t = new Thread(() -> listen(in, onMessage, onDisconnect), "network-listener");
        t.setDaemon(true);
        t.start();
    }

    public void send(String msg) {
        PrintWriter writer = out;
        if (writer != null) writer.println(msg);
    }

    /** Leaves on purpose: no reconnection, no onDisconnect callback. */
    public void close() {
        closing = true;
        closeSocket();
    }

    // ======================= Listener thread =======================

    private BufferedReader attach(Socket s) throws IOException {
        s.setSoTimeout(readTimeoutMillis);
        out = new PrintWriter(s.getOutputStream(), true);
        socket = s;
        return new BufferedReader(new InputStreamReader(s.getInputStream()));
    }

    private void listen(BufferedReader in, Consumer<String> onMessage, Runnable onDisconnect) {
        BufferedReader reader = in;
        while (reader != null) {
            try {
                String line;
                while ((line = reader.readLine()) != null) deliver(line, onMessage);
            } catch (IOException e) {
                // read timeout (missed heartbeats) or socket failure
            }
            if (closing) return;
            System.out.println("Disconnected from server");
            reader = reconnect(onMessage);
        }
        onDisconnect.run();
    }

    private void deliver(String line, Consumer<String> onMessage) {
        try {
            if (!session.handle(line)) onMessage.accept(line);
        } catch (RuntimeException e) {
            System.out.println("Could not handle server message '" + line + "': " + e);
        }
    }

    /** Returns the new reader, or null when the connection cannot be recovered. */
    private BufferedReader reconnect(Consumer<String> onMessage) {
        closeSocket();
        String token = session.token();
        if (token == null || session.rejected()) {
            if (!session.rejected()) session.failed(NetError.CONNECTION_LOST);
            return null;
        }
        long droppedAt = System.currentTimeMillis();
        for (int attempt = 1; !closing; attempt++) {
            long elapsed = System.currentTimeMillis() - droppedAt;
            if (!retry.canRetry(attempt, elapsed)) break;
            try {
                Thread.sleep(retry.delayMillis(attempt));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
            if (closing) return null;
            session.recovering(attempt, retry.secondsLeft(System.currentTimeMillis() - droppedAt));
            Socket candidate = null;
            try {
                candidate = SocketConnector.open(host, port, NetConfig.CONNECT_TIMEOUT_MS);
                candidate.setSoTimeout(NetConfig.CONNECT_TIMEOUT_MS);
                PrintWriter writer = new PrintWriter(candidate.getOutputStream(), true);
                BufferedReader reader = new BufferedReader(new InputStreamReader(candidate.getInputStream()));
                writer.println(NetProtocol.RECONNECT + " " + token);
                String first = reader.readLine();
                NetMessage reply = NetMessage.parse(first);
                if (first == null || reply.command().equals(NetProtocol.RECONNECT_FAILED)) {
                    candidate.close();
                    if (first != null && !reply.arg(0).equals(NetProtocol.REASON_BUSY)) {
                        session.failed(NetError.RECONNECT_REJECTED);
                        return null;
                    }
                    continue;   // old connection not dropped on the server yet: retry
                }
                candidate.setSoTimeout(readTimeoutMillis);
                out = writer;
                socket = candidate;
                deliver(first, onMessage);   // SESSION <token>
                session.reconnected();
                return reader;
            } catch (IOException e) {
                if (candidate != null) {
                    try { candidate.close(); } catch (IOException ignored) { }
                }
            }
        }
        if (!closing) session.failed(NetError.CONNECTION_LOST);
        return null;
    }

    private void closeSocket() {
        Socket s = socket;
        out = null;
        if (s != null) {
            try { s.close(); } catch (IOException ignored) { }
        }
    }
}
