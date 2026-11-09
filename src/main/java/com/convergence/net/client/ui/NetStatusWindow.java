package com.convergence.net.client.ui;

import com.convergence.net.client.NetEventListener;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;

/**
 * OWNER: Rathishan M. (networking).
 * Small window for the network status: lobby counts and the Ready button.
 * An OBSERVER of ClientSession. It lives in net/ so Harshan's game window is unchanged;
 * later he can move this into his LobbyScreen if he wants.
 */
public final class NetStatusWindow extends JFrame implements NetEventListener {

    private static final long serialVersionUID = 1L;

    private final JLabel status = new JLabel("Connecting...");
    private final JButton readyButton = new JButton("Ready");
    private boolean pressed;   // changed only on the Swing thread

    /** onReady runs when the player presses Ready, e.g. clientSession::sendReady. */
    public NetStatusWindow(String playerName, Runnable onReady) {
        super("Network - " + playerName);
        readyButton.addActionListener(e -> {
            pressed = true;
            readyButton.setEnabled(false);
            status.setText("You are ready. Waiting for your partner...");
            onReady.run();
        });

        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        content.add(status, BorderLayout.CENTER);
        content.add(readyButton, BorderLayout.EAST);
        setContentPane(content);
        setDefaultCloseOperation(HIDE_ON_CLOSE);
        pack();
        setSize(Math.max(getWidth(), 420), getHeight());
    }

    @Override
    public void onLobby(int connected, int ready, int required) {
        SwingUtilities.invokeLater(() -> {
            status.setText(describeLobby(connected, ready, required));
            readyButton.setEnabled(!pressed);
        });
    }

    @Override
    public void onStart() {
        SwingUtilities.invokeLater(() -> {
            pressed = false;   // the next round needs a new Ready
            readyButton.setEnabled(false);
            status.setText("Game started. Good luck!");
        });
    }

    /** Status text for a LOBBY message (static so it can be tested without a screen). */
    public static String describeLobby(int connected, int ready, int required) {
        return "Lobby: " + connected + "/" + required + " connected, "
                + ready + "/" + required + " ready.";
    }
}
