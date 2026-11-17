package com.convergence.net.client.ui;

import com.convergence.client.ui.GameWindow;
import com.convergence.client.networking.NetworkClient;
import com.convergence.net.server.host.HostedServer;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

/**
 * OWNER: Rathishan M. (networking). DEVELOPER LAUNCHER until Harshan's Main Menu / Lobby exists.
 * Opens the normal GameWindow plus a NetStatusWindow (Ready button, seats, ping, pause).
 *
 *   Host:  DevLobbyLauncher --host <name>          starts the server here, joins 127.0.0.1
 *   Join:  DevLobbyLauncher <hostIp> <name>        joins a host on port 5000
 */
public final class DevLobbyLauncher {

    private DevLobbyLauncher() { }

    public static void main(String[] args) throws Exception {
        boolean host = args.length > 0 && args[0].equals("--host");
        String address = host ? "127.0.0.1" : (args.length > 0 ? args[0] : "127.0.0.1");
        String name = args.length > 1 ? args[1] : (host ? "Host" : "Player");

        if (host) {
            try {
                HostedServer server = HostedServer.start();
                System.out.println("Hosting. Other player joins with IP " + server.lanAddress());
                Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
            } catch (Exception e) {
                JOptionPane.showMessageDialog(null, e.getMessage(), "Cannot host", JOptionPane.ERROR_MESSAGE);
                return;
            }
        }

        // Attach a status window to the NetworkClient that GameWindow creates. GameWindow is built
        // on the Swing thread, so this runs there too, BEFORE it connects: no event is missed.
        NetworkClient.observeSessions(session -> {
            NetStatusWindow window = new NetStatusWindow(name, session);
            window.setLocation(40, 40);
            window.setVisible(true);
        });
        SwingUtilities.invokeLater(() -> {
            try {
                new GameWindow(address, name);
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }
}
