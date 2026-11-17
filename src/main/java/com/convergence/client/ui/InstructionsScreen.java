package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.swing.*;
import java.awt.*;

/** Approved instruction card between avatar selection and the connection form. */
final class InstructionsScreen extends JPanel {
    final CinematicArtwork card;

    InstructionsScreen(Runnable continueToConnection, Runnable backToSelection) {
        super(new BorderLayout());
        card=new CinematicArtwork(MenuAssets.INSTRUCTIONS,"Understood",
                .36,.884,.28,.078,continueToConnection);
        card.getAccessibleContext().setAccessibleName("How to Play Convergence Maze");
        card.getAccessibleContext().setAccessibleDescription(
                "Move with WASD or arrow keys. Press E near keys to answer the wizard. "
                +"Use hints when available. Collect three keys and press E near each gate. "
                +"Complete clue exchanges before leaving clue areas. Use Team Chat to cooperate. "
                +"Stand together in the golden circle and answer three final questions. "
                +"Then stand together on the separate golden platform to open the final gate. "
                +"Finish before the shared timer runs out. Enter continues. Escape returns to avatar selection.");
        add(card,BorderLayout.CENTER);
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke("ESCAPE"),"back");
        getActionMap().put("back",new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent event) { backToSelection.run(); }
        });
    }
}
