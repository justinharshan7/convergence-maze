package com.convergence.client;

import javax.swing.SwingUtilities;

/**
 * OWNER: Member 1. Start a player window.
 * Optional arguments: ClientMain <serverIp> <playerName>
 */
public class ClientMain {
    public static void main(String[] args) {
        String host = args.length > 0 ? args[0] : "localhost";
        String name = args.length > 1 ? args[1] : "Player";
        SwingUtilities.invokeLater(() -> {
            try {
                new GameWindow(host, name);
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }
}
