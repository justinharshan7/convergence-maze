package com.convergence.client;

import com.convergence.common.Protocol;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.function.Consumer;

/**
 * OWNER: Server part (Member 2 or 3). Client-side connection + listener thread.
 * TODO: token reconnection and coordinated pause/recovery integration.
 */
public class NetworkClient {
    private PrintWriter out;

    public void connect(String host, Consumer<String> onMessage) throws IOException {
        connect(host, onMessage, () -> {});
    }

    // Report EOF/error once to the UI; this callback does not implement reconnection.

    public void connect(String host, Consumer<String> onMessage, Runnable onDisconnect)
            throws IOException {
        Socket socket = new Socket(host, Protocol.PORT);
        socket.setTcpNoDelay(true);
        out = new PrintWriter(socket.getOutputStream(), true);
        BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        Thread t = new Thread(() -> {
            try {
                String line;
                while ((line = in.readLine()) != null) {
                    onMessage.accept(line);
                }
            } catch (IOException e) {
                System.out.println("Disconnected from server");
            } finally {
                onDisconnect.run();
            }
        });
        t.setDaemon(true);
        t.start();
    }

    public void send(String msg) {
        if (out != null) out.println(msg);
    }
}
