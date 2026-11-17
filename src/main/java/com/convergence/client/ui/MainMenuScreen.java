package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.swing.*;
import java.awt.*;

/** Responsive three-card selection over the approved moonlit maze. */
final class MainMenuScreen extends MenuScene {
    final AvatarSelectionPanel avatars = new AvatarSelectionPanel();
    private final JLabel title = label("CHOOSE YOUR ADVENTURER", 42, true);
    private final JLabel subtitle = label("Different paths. One shared destiny.", 23, false);
    private final JButton continueButton, backButton, quitButton;
    int selectedAvatar() { return avatars.selectedAvatar(); }

    MainMenuScreen(Runnable play, Runnable quit) { this(play, quit, quit); }

    MainMenuScreen(Runnable play, Runnable quit, Runnable back) {
        setLayout(null);
        continueButton = button("CONTINUE", play);
        continueButton.setFont(new Font(Font.SERIF, Font.BOLD, 28));
        backButton = button("‹ Back", back); quitButton = button("Quit Game", quit);
        backButton.setFont(new Font(Font.SERIF, Font.BOLD, 17));
        quitButton.setFont(new Font(Font.SERIF, Font.BOLD, 16));
        add(title); add(subtitle); add(avatars); add(continueButton); add(backButton); add(quitButton);
    }

    @Override public void doLayout() {
        int w = getWidth(), h = getHeight();
        backButton.setBounds(20, 20, 115, 48);
        title.setBounds(145, (int)(h*.035), w-290, 54);
        int size = Math.min(46, Math.max(25, w/30));
        while (size > 20 && title.getFontMetrics(new Font(Font.SERIF,Font.BOLD,size))
                .stringWidth(title.getText()) > title.getWidth()) size--;
        title.setFont(new Font(Font.SERIF,Font.BOLD,size));
        subtitle.setBounds(100,(int)(h*.12),w-200,35);
        avatars.setBounds((int)(w*.13),(int)(h*.19),(int)(w*.74),(int)(h*.64));
        continueButton.setBounds((int)(w*.33),(int)(h*.865),(int)(w*.34),Math.max(50,(int)(h*.075)));
        quitButton.setBounds(w-145,h-60,125,42);
    }
}
