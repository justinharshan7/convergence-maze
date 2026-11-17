package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.common.Protocol;
import javax.swing.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/** Compatibility window for the developer lobby launcher; normal play uses MenuWindow. */
public class GameWindow extends JFrame {
    public GameWindow(String host, String name) {
        super("Convergence Maze - " + name);
        NetworkClient network = new NetworkClient();
        GamePanel game = new GamePanel(name, network);
        setContentPane(game);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(1320, 850);
        setMinimumSize(new java.awt.Dimension(900, 600));
        setLocationRelativeTo(null);
        game.setOnMainMenu(this::dispose);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent event) {
                game.stop();
                network.close();
            }
            @Override public void windowDeactivated(WindowEvent event) { game.stopInput(); }
        });
        setVisible(true);
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws Exception {
                network.connect(host, game::receive);
                network.send(Protocol.JOIN + " " + name);
                return null;
            }
            @Override protected void done() {
                try { get(); }
                catch (Exception error) {
                    JOptionPane.showMessageDialog(GameWindow.this, "Could not connect: "
                            + error.getCause().getMessage(), "Connection", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    static JSplitPane createSidebar(NotificationPanel notifications, ChatPanel chat) {
        return GamePanel.createSidebar(notifications, chat);
    }
}
