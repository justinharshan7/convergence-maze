package com.convergence.client;

import javax.swing.*;
import java.awt.*;
import java.util.function.Consumer;

/** Collects connection details; the existing backend owns sockets and hosting. */
final class ConnectionScreen extends MenuScene {
    record Request(boolean host, String name, String address) {}
    final JTextField name = new JTextField("Player", 22);
    final JTextField address = new JTextField("127.0.0.1", 22);
    final JButton host;
    final JButton join;
    private static final String HELP = "Use the same Wi-Fi or hotspot on both laptops.";
    private boolean failed;
    final JTextArea status = new JTextArea(HELP, 3, 30);

    ConnectionScreen(String initialHost, String initialName, Consumer<Request> connect, Runnable back) {
        name.setText(initialName);
        address.setText(initialHost);
        JPanel card = card("Connect with your partner");
        card.add(label("HOST OR JOIN", 32, true));
        gap(card, 18);
        field(card, "Your name", name);
        field(card, "Host IP address (Join only)", address);
        host = button("HOST GAME", () -> submit(true, connect));
        join = button("JOIN GAME", () -> submit(false, connect));
        card.add(host); gap(card, 10); card.add(join); gap(card, 10);
        card.add(button("MAIN MENU", back)); gap(card, 18);
        status.setEditable(false);
        status.setFocusable(false);
        status.setOpaque(false);
        status.setLineWrap(true);
        status.setWrapStyleWord(true);
        status.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));
        status.setForeground(GameTheme.TEXT);
        status.setAlignmentX(CENTER_ALIGNMENT);
        status.setMaximumSize(new Dimension(480, 90));
        card.add(status);
        add(card);
    }

    private static void field(JPanel card, String title, JTextField field) {
        card.add(label(title, 17, false)); gap(card, 6);
        GameTheme.input(field);
        field.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 18));
        field.setMaximumSize(new Dimension(480, 38));
        field.setPreferredSize(new Dimension(480, 38));
        card.add(field); gap(card, 18);
    }

    private void submit(boolean hosting, Consumer<Request> connect) {
        String player = name.getText().strip();
        String ip = address.getText().strip();
        if (player.isEmpty() || player.length() > 24 || player.chars().anyMatch(Character::isISOControl)) {
            status.setText("Enter a name with 1–24 characters.");
            return;
        }
        if (!hosting && ip.isEmpty()) { status.setText("Enter the host's IP address."); return; }
        connect.accept(new Request(hosting, player, hosting ? "127.0.0.1" : ip));
    }

    void busy(boolean value) {
        host.setEnabled(!value); join.setEnabled(!value);
        name.setEnabled(!value); address.setEnabled(!value);
        if (value) failed = false;
        if (value || !failed) status.setText(value ? "Connecting…" : HELP);
    }

    void error(String message) {
        failed = true;
        busy(false);
        status.setText(message);
    }

    void reset() { failed = false; busy(false); }

    void error(com.convergence.net.common.NetError error) {
        String message = error.userMessage();
        if (error == com.convergence.net.common.NetError.GAME_FULL) {
            message = "The game is full. Use the same server address and name to reclaim your saved place. "
                    + "Use Play Again to replay. If this app was restarted, the host must restart the server.";
        }
        error(message);
    }
}
