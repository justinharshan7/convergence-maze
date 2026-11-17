package com.convergence.net.common;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

/** Optional same-network lookup for the joining laptop; the game still uses TCP port 5000. */
public final class LanDiscovery {
    private static final int PORT = 5001;
    private static final String PROBE = "CONVERGENCE_MAZE_FIND_V1";
    private static final String REPLY = "CONVERGENCE_MAZE_HOST_V1";

    private LanDiscovery() { }

    /** A host replies to local broadcasts while its normal game socket is open. */
    public static final class Responder implements AutoCloseable {
        private final DatagramSocket socket;
        private final Thread worker;

        private Responder(DatagramSocket socket) {
            this.socket = socket;
            worker = new Thread(this::run, "lan-host-discovery");
            worker.setDaemon(true);
            worker.start();
        }

        private void run() {
            byte[] data = new byte[128];
            while (!socket.isClosed()) {
                DatagramPacket packet = new DatagramPacket(data, data.length);
                try {
                    socket.receive(packet);
                    String message = new String(packet.getData(), packet.getOffset(),
                            packet.getLength(), StandardCharsets.US_ASCII);
                    if (!PROBE.equals(message)) continue;
                    byte[] answer = REPLY.getBytes(StandardCharsets.US_ASCII);
                    socket.send(new DatagramPacket(answer, answer.length,
                            packet.getAddress(), packet.getPort()));
                } catch (IOException error) {
                    if (!socket.isClosed()) System.out.println("Host discovery stopped: " + error.getMessage());
                    return;
                }
            }
        }

        @Override public void close() { socket.close(); }
    }

    /** Discovery is optional: a blocked UDP port never prevents the TCP game server starting. */
    public static Responder startResponder() {
        try {
            DatagramSocket socket = new DatagramSocket(null);
            socket.setReuseAddress(true);
            socket.bind(new InetSocketAddress(PORT));
            return new Responder(socket);
        } catch (IOException error) {
            System.out.println("Host discovery unavailable; players can still enter the IP manually.");
            return null;
        }
    }

    /** Returns a responding host IPv4 address, or null after the search window. */
    public static String findHost(int timeoutMillis) throws IOException {
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setBroadcast(true);
            byte[] probe = PROBE.getBytes(StandardCharsets.US_ASCII);
            send(socket, probe, InetAddress.getByName("255.255.255.255"));
            try {
                for (NetworkInterface adapter : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                    if (!adapter.isUp() || adapter.isLoopback()) continue;
                    for (InterfaceAddress address : adapter.getInterfaceAddresses()) {
                        if (address.getBroadcast() != null) send(socket, probe, address.getBroadcast());
                    }
                }
            } catch (SocketException error) {
                // The global broadcast above is enough on some networks.
            }
            long deadline = System.nanoTime() + timeoutMillis * 1_000_000L;
            byte[] data = new byte[128];
            while (System.nanoTime() < deadline) {
                long remaining = (deadline - System.nanoTime()) / 1_000_000L;
                socket.setSoTimeout((int) Math.max(1, Math.min(remaining, 500)));
                DatagramPacket packet = new DatagramPacket(data, data.length);
                try {
                    socket.receive(packet);
                    String message = new String(packet.getData(), packet.getOffset(),
                            packet.getLength(), StandardCharsets.US_ASCII);
                    if (REPLY.equals(message) && packet.getAddress().getAddress().length == 4)
                        return packet.getAddress().getHostAddress();
                } catch (SocketTimeoutException ignored) { }
            }
            return null;
        }
    }

    private static void send(DatagramSocket socket, byte[] data, InetAddress destination) {
        try { socket.send(new DatagramPacket(data, data.length, destination, PORT)); }
        catch (IOException ignored) { /* Other adapters may still work. */ }
    }
}
