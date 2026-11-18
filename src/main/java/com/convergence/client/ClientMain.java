package com.convergence.client;

import com.convergence.client.networking.SavedJoin;
import com.convergence.client.ui.MenuAssets;
import com.convergence.client.ui.MenuWindow;
import javax.swing.SwingUtilities;

/** Starts the menu; optional arguments prefill the Join address and player name. */
public class ClientMain {
    public static void main(String[] args) {
        String host = args.length > 0 ? args[0] : SavedJoin.hostOr("127.0.0.1");
        String name = args.length > 1 ? args[1] : SavedJoin.nameOr("Player");

        // Decode large artwork before Swing starts painting or processing player input.

        Thread preload = new Thread(() -> {
            MenuAssets.GARDEN.getWidth();
            SwingUtilities.invokeLater(() -> new MenuWindow(host, name));
        }, "menu-artwork");
        preload.start();
    }
}
