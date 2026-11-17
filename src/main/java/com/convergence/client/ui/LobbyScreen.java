package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.net.common.LobbyState;
import javax.swing.*;
import java.awt.*;

/** Shows the server's lobby seats; Ready never starts a client-owned countdown. */
public final class LobbyScreen extends MenuScene {
    private final JLabel routeA = label("Route A · waiting", 22, false);
    private final JLabel routeB = label("Route B · waiting", 22, false);
    private final JLabel detail = label("Waiting for the server…", 16, false);
    private final JTextField hostAddress = new JTextField();
    final JButton ready;
    private final int[] avatars = {0, 1};
    private LobbyState current;
    private int ownRoute;
    private boolean updatingAvatar;
    private String avatarWarning;
    private final JComboBox<String> avatarPicker = new JComboBox<>(
            new String[]{"Azure", "Crimson", "Amber"});

    void avatarNotice(String text) { avatarWarning = text; detail.setText(text); }


    void avatar(int route, int avatar) {
        if (route == ownRoute && avatars[route] != avatar) avatarWarning = null;
        avatars[route] = avatar;
        if (current != null) update(current, ownRoute);
    }

    LobbyScreen(Runnable onReady, Runnable back) { this(onReady, back, avatar -> { }); }

    LobbyScreen(Runnable onReady, Runnable back, java.util.function.IntConsumer onAvatar) {
        JPanel card = card("Your shared adventure");
        card.add(label("THE LOBBY", 34, true)); gap(card, 24);
        card.add(routeA); gap(card, 16); card.add(routeB); gap(card, 22);
        hostAddress.setEditable(false);
        hostAddress.setHorizontalAlignment(JTextField.CENTER);
        GameTheme.input(hostAddress);
        hostAddress.setMaximumSize(new Dimension(460, 34));
        hostAddress.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 17));
        card.add(hostAddress); gap(card, 18);
        card.add(label("Your avatar (reserved choices are unavailable)", 15, false));
        avatarPicker.setMaximumSize(new Dimension(460, 36));
        avatarPicker.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 17));
        avatarPicker.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value,
                    int index, boolean selected, boolean focused) {
                super.getListCellRendererComponent(list, value, index, selected, focused);
                int choice = index < 0 ? avatarPicker.getSelectedIndex() : index;
                boolean taken = current != null && ownRoute >= 0
                        && current.seat(1 - ownRoute) != LobbyState.Seat.EMPTY
                        && avatars[1 - ownRoute] == choice;
                setText(value + (taken ? " (partner's avatar)" : ""));
                setEnabled(!taken);
                return this;
            }
        });
        avatarPicker.addActionListener(event -> {
            if (updatingAvatar || current == null || ownRoute < 0) return;
            int choice = avatarPicker.getSelectedIndex();
            int other = 1 - ownRoute;
            if (current.seat(other) != LobbyState.Seat.EMPTY && avatars[other] == choice) {
                avatarNotice("That avatar belongs to your partner. Choose another.");
                updatingAvatar = true; avatarPicker.setSelectedIndex(avatars[ownRoute]);
                updatingAvatar = false;
            } else onAvatar.accept(choice);
        });
        card.add(avatarPicker); gap(card, 16);
        ready = button("READY", () -> { readyState(); onReady.run(); });
        ready.setEnabled(false);
        card.add(ready); gap(card, 12);
        card.add(button("MAIN MENU", back)); gap(card, 18);
        card.add(detail);
        add(card);
    }

    private void readyState() { ready.setEnabled(false); detail.setText("Waiting for your partner…"); }

    void connection(String text) { hostAddress.setText(text); }

    void update(LobbyState state, int ownTeam) {
        current = state; ownRoute = ownTeam;
        routeA.setText(seat(state, 0)); routeB.setText(seat(state, 1));
        boolean lobby = state.phase().equals("LOBBY");
        boolean mayReady = ownTeam >= 0 && state.seat(ownTeam) == LobbyState.Seat.CONNECTED;
        ready.setEnabled(lobby && mayReady);
        updatingAvatar = true;
        if (ownTeam >= 0) avatarPicker.setSelectedIndex(avatars[ownTeam]);
        avatarPicker.setEnabled(lobby && mayReady);
        updatingAvatar = false;
        ready.setText(ownTeam >= 0 && state.seat(ownTeam) == LobbyState.Seat.READY ? "READY ✓" : "READY");
        detail.setText(lobby && avatarWarning != null ? avatarWarning
                : lobby ? "Both players must be connected and Ready." : state.phase());
    }

    private String seat(LobbyState state, int route) {
        String name = state.name(route).replace('_', ' ');
        return "Route " + (route == 0 ? "A" : "B") + " · "
                + (name.equals("-") ? "Waiting for a player" : name) + " · " + state.seat(route)
                + (name.equals("-") ? "" : " · " + com.convergence.common.AvatarChoice.name(avatars[route]));
    }
}
