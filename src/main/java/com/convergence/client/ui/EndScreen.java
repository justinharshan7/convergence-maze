package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.net.common.RoundOutcome;
import javax.swing.*;
import java.awt.*;

/** Shared outcome page; Play Again asks the server for a fresh lobby, never a local reset. */
public final class EndScreen extends MenuScene {
    private final JLabel heading = label("CONGRATULATIONS!", 36, true);
    private final JLabel message = label("Together, you opened the gate.", 21, false);
    private final JLabel detail = label("Your adventure begins!", 18, false);
    final JButton again;
    private boolean won;
    private final int[] avatars = {0, 1};
    private CinematicArtwork wonders;
    private Component headingArea, footerArea;
    private final Insets normalInsets = new Insets(24, 28, 24, 28);
    void avatar(int route, int avatar) {
        if (route < 0 || route > 1 || avatar < 0 || avatar > 2) return;
        avatars[route] = avatar;
        if (wonders != null) wonders.artwork(MenuAssets.ending(avatars[0], avatars[1]));
        repaint();
    }

    EndScreen(Runnable restart, Runnable mainMenu, Runnable viewGame) {
        setLayout(new BorderLayout(0, 18));
        setBorder(BorderFactory.createEmptyBorder(24, 28, 24, 28));
        JPanel card = card("Convergence Maze");
        card.setPreferredSize(new Dimension(760, 260));
        card.add(heading); gap(card, 20);
        card.add(message); gap(card, 12); card.add(detail); gap(card, 28);
        again = button("PLAY AGAIN", () -> { againState(); restart.run(); });
        JPanel actions = new JPanel(new GridLayout(1, 3, 12, 0));
        actions.setOpaque(false);
        actions.add(again);
        actions.add(button("MAIN MENU", mainMenu));
        actions.add(button("VIEW GAME / CHAT", viewGame));
        JPanel footer = new JPanel(new BorderLayout(0, 10));
        footer.setOpaque(false);
        footer.add(actions, BorderLayout.CENTER);
        footer.add(label("Play again returns both players to the lobby.", 15, false),
                BorderLayout.SOUTH);
        JPanel headingPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        headingArea = headingPanel; footerArea = footer;
        headingPanel.setOpaque(false);
        headingPanel.add(card);
        add(headingArea, BorderLayout.NORTH);
        add(footer, BorderLayout.SOUTH);
        wonders = new CinematicArtwork(MenuAssets.VICTORY, "Back to Main Menu",
                .818, .018, .173, .066, mainMenu);
        wonders.setVisible(false);
        add(wonders, BorderLayout.CENTER);
    }

    private void againState() { again.setEnabled(false); }

    void outcome(RoundOutcome outcome) {
        boolean win = outcome == RoundOutcome.WIN;
        won = win;
        headingArea.setVisible(!win); footerArea.setVisible(!win); wonders.setVisible(win);
        wonders.artwork(MenuAssets.ending(avatars[0], avatars[1]));
        setBorder(win ? BorderFactory.createEmptyBorder() : BorderFactory.createEmptyBorder(
                normalInsets.top, normalInsets.left, normalInsets.bottom, normalInsets.right));
        victoryBackdrop(win);
        heading.setText(win ? "CONGRATULATIONS!" : "THE ADVENTURE PAUSES");
        message.setText(win ? "The gate to a world of wonders is open."
                : outcome == RoundOutcome.LOSE ? "Time ran out. You win or lose together."
                : "Your partner could not reconnect in time.");
        detail.setText(win ? "Elixir complete · 3/3 · Your adventure begins!"
                : "Return to the lobby to prepare another round.");
        again.setEnabled(true);

        // Outcome text changes length; discard BoxLayout's old label-width measurements.

        heading.getParent().invalidate();
        revalidate();
        repaint();
    }
}
