package com.convergence.net.client.ui;

import com.convergence.net.client.ClientSession;
import com.convergence.net.client.NetEventListener;
import com.convergence.net.common.LobbyState;
import com.convergence.net.common.NetError;
import com.convergence.net.common.RoundOutcome;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;

/**
 * OWNER: Rathishan M. (networking). DEVELOPER TOOL, not the final lobby screen (Harshan owns that).
 * Shows both routes' seats, the round phase, ping and pause countdown, with Ready and
 * Return-to-lobby buttons. It is an OBSERVER of ClientSession and only calls its public API,
 * so it also documents how the real lobby screen can use the network layer.
 */
public final class NetStatusWindow extends JFrame implements NetEventListener {

    private static final long serialVersionUID = 1L;

    private final transient ClientSession session;
    private final JLabel phase = new JLabel("Connecting...");
    private final JLabel routeA = new JLabel("Route A: -");
    private final JLabel routeB = new JLabel("Route B: -");
    private final JLabel status = new JLabel(" ");
    private final JLabel ping = new JLabel("Ping: -");
    private final JButton readyButton = new JButton("Ready");
    private final JButton lobbyButton = new JButton("Return to lobby");
    private volatile int myRoute = -1;

    public NetStatusWindow(String title, ClientSession session) {
        super("Network - " + title);
        this.session = session;
        readyButton.setEnabled(false);
        lobbyButton.setEnabled(false);
        readyButton.addActionListener(e -> {
            readyButton.setEnabled(false);
            session.ready();
        });
        lobbyButton.addActionListener(e -> {
            lobbyButton.setEnabled(false);
            session.returnToLobby();
        });

        JPanel info = new JPanel(new GridLayout(0, 1, 2, 2));
        info.add(phase);
        info.add(routeA);
        info.add(routeB);
        info.add(status);
        info.add(ping);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(lobbyButton);
        buttons.add(readyButton);
        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        content.add(info, BorderLayout.CENTER);
        content.add(buttons, BorderLayout.SOUTH);
        setContentPane(content);
        setDefaultCloseOperation(HIDE_ON_CLOSE);
        pack();
        setSize(Math.max(getWidth(), 380), getHeight());
        session.addListener(this);
    }

    @Override public void onLobby(LobbyState state) {
        SwingUtilities.invokeLater(() -> {
            phase.setText("Phase: " + state.phase());
            routeA.setText(describeSeat(state, 0));
            routeB.setText(describeSeat(state, 1));
            readyButton.setEnabled(canPressReady(state, myRoute));
            lobbyButton.setEnabled(state.phase().equals("ENDED"));
        });
    }

    @Override public void onConnected(int playerId, int team) {
        myRoute = team;
        show("Connected as route " + (team == 0 ? "A" : "B") + ".");
    }

    /** Ready is possible in the lobby while my own seat is CONNECTED (not yet READY). */
    public static boolean canPressReady(LobbyState state, int myRoute) {
        return state.phase().equals("LOBBY") && myRoute >= 0
                && state.seat(myRoute) == LobbyState.Seat.CONNECTED;
    }

    @Override public void onRoundStarted() { show("Round started."); }
    @Override public void onPaused(int secondsLeft) { show("Paused: waiting for partner (" + secondsLeft + " s)."); }
    @Override public void onRecovering(int attempt, int secondsLeft) {
        show("Connection lost. Reconnecting (attempt " + attempt + ", " + secondsLeft + " s left)...");
    }
    @Override public void onReconnected() { show("Reconnected. Restoring the game..."); }
    @Override public void onResumed() { show("Both players are back. Game resumed."); }
    @Override public void onRoundEnded(RoundOutcome outcome) { show("Round ended: " + outcome + "."); }
    @Override public void onReturnedToLobby() { show("Back in the lobby. Press Ready for a new round."); }
    @Override public void onConnectionError(NetError error) { show(error.userMessage()); }
    @Override public void onLatency(long millis) {
        SwingUtilities.invokeLater(() -> ping.setText("Ping: " + millis + " ms"));
    }

    private void show(String text) { SwingUtilities.invokeLater(() -> status.setText(text)); }

    /** Seat text such as "Route A: Harshan - READY" (static so it is testable without a screen). */
    public static String describeSeat(LobbyState state, int route) {
        String name = state.name(route).replace('_', ' ');
        return "Route " + (route == 0 ? "A" : "B") + ": "
                + (state.seat(route) == LobbyState.Seat.EMPTY ? "(empty)" : name + " - " + state.seat(route));
    }
}
