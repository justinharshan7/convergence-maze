package com.convergence.net;

import java.io.BufferedReader;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.List;

/**
 * Test helper: a raw lecture-style socket client (Socket + PrintWriter + BufferedReader)
 * talking to the REAL GameServer. It answers PING with PONG unless told not to.
 */
public final class NetTestClient implements AutoCloseable {

    private final Socket socket;
    private final PrintWriter out;
    private final BufferedReader in;
    private volatile boolean autoPong = true;
    private final List<String> seen = new ArrayList<>();

    public NetTestClient(int port) throws IOException {
        socket = new Socket(InetAddress.getLoopbackAddress(), port);
        socket.setSoTimeout(4000);
        out = new PrintWriter(socket.getOutputStream(), true);
        in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
    }

    public void send(String line) { out.println(line); }

    public void autoPong(boolean on) { autoPong = on; }

    /** Every line received so far (including skipped ones). */
    public List<String> seen() { return seen; }

    private String next() throws IOException {
        String line = in.readLine();
        if (line == null) throw new EOFException("socket closed");
        seen.add(line);
        if (autoPong && line.startsWith("PING ")) send("PONG " + line.split(" ")[1]);
        return line;
    }

    /** Reads until a line starts with the prefix; other lines are skipped. */
    public String until(String prefix) throws IOException {
        try {
            for (int n = 0; n < 500; n++) {
                String line = next();
                if (line.startsWith(prefix)) return line;
            }
        } catch (SocketTimeoutException e) {
            throw new AssertionError("Timed out waiting for '" + prefix + "'. Seen: " + tail());
        }
        throw new AssertionError("Too many lines before '" + prefix + "'. Seen: " + tail());
    }

    /** Reads for {@code millis}; fails if any line starts with the prefix. */
    public void expectNone(String prefix, int millis) throws IOException {
        long end = System.currentTimeMillis() + millis;
        try {
            while (true) {
                int left = (int) (end - System.currentTimeMillis());
                if (left <= 0) return;
                socket.setSoTimeout(left);
                String line = next();
                if (line.startsWith(prefix)) throw new AssertionError("Unexpected '" + line + "'");
            }
        } catch (SocketTimeoutException expected) {
            // quiet period finished
        } finally {
            socket.setSoTimeout(4000);
        }
    }

    /** True if the server closed this connection within {@code millis}. */
    public boolean closedWithin(int millis) throws IOException {
        long end = System.currentTimeMillis() + millis;
        try {
            while (System.currentTimeMillis() < end) {
                socket.setSoTimeout((int) Math.max(1, end - System.currentTimeMillis()));
                if (in.readLine() == null) return true;
            }
        } catch (SocketTimeoutException e) {
            return false;
        } catch (IOException e) {
            return true;   // connection reset also means closed
        }
        return false;
    }

    private String tail() {
        int from = Math.max(0, seen.size() - 12);
        return seen.subList(from, seen.size()).toString();
    }

    @Override
    public void close() throws IOException { socket.close(); }
}
