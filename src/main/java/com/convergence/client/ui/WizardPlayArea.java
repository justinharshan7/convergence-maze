package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.swing.JPanel;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.geom.Rectangle2D;

/** Uses the existing left wall margin when possible; narrow windows reserve a readable column. */
final class WizardPlayArea extends JPanel {
    private final MazePanel maze;
    private final QuestionPanel questions;
    private final InteractionPrompt hint = new InteractionPrompt();
    private boolean roundEnded;
    private int reservedWidth;

    WizardPlayArea(MazePanel maze, QuestionPanel questions) {
        super(null);
        this.maze = maze;
        this.questions = questions;
        GameTheme.surface(this);
        setPreferredSize(new Dimension(1100, 760));
        add(maze);
        add(questions);
        add(hint);
        setComponentZOrder(hint, 0);
        setComponentZOrder(questions, 1);
        questions.addComponentListener(new ComponentAdapter() {
            @Override public void componentShown(ComponentEvent event) { refreshPrompt(); }
            @Override public void componentHidden(ComponentEvent event) { refreshPrompt(); }
        });
    }

    void refreshPrompt() {
        hint.setAvailable(!roundEnded && !questions.isVisible() && (maze.keyPromptEligible()
                || maze.gatePromptEligible() || maze.finalPromptEligible() || maze.exitPromptEligible()));
        hint.finale(maze.finalPromptEligible());
        hint.exit(maze.exitPromptEligible(),maze.exitCount());
        hint.gate(maze.gatePromptEligible() && !maze.keyPromptEligible() && !maze.finalPromptEligible());
        revalidate();
        repaint();
    }

    void resetRound() { roundEnded = false; refreshPrompt(); }

    void endRound() {
        roundEnded = true;
        refreshPrompt();
    }

    // Transparent question controls overlap the maze wall; repaint all intersecting siblings.

    @Override public boolean isOptimizedDrawingEnabled() { return false; }

    @Override public void doLayout() {
        int width = getWidth(), height = getHeight();
        int naturalMargin = Math.max(0, (width - Math.min(width, height)) / 2);
        int column = Math.min(420, naturalMargin);
        reservedWidth = 0;
        if (questions.isVisible() && column < 240) {
            reservedWidth = Math.min(320, Math.max(0, width / 2));
            column = reservedWidth;
        }
        maze.setBounds(reservedWidth, 0, Math.max(0, width - reservedWidth), height);
        questions.setBounds(6, 0, Math.max(0, column - 12), height);
        int side = Math.min(maze.getWidth(), height);
        int squareX = maze.getX() + (maze.getWidth() - side) / 2;
        int squareY = (height - side) / 2;
        int hintWidth = Math.min(240, Math.max(0, side / 2 - side / 10 - 12));
        // Keep the centre lane clear for the player's face, even in a narrow window.

        if (maze.finalPromptEligible() || maze.exitPromptEligible()) {
            hintWidth = Math.min(280, Math.max(0, side - 24));
            hint.setBounds(squareX + (side - hintWidth) / 2,
                    squareY + Math.max(0, side - 90), hintWidth, 68);
        } else {
            hint.setBounds(squareX + side / 2 + side / 10,
                    squareY + (int) (side * 0.45), hintWidth, 68);
        }
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (reservedWidth > 0) {
            MasonryBackgroundPainter.paint((Graphics2D) graphics, reservedWidth, getHeight(),
                    new Rectangle2D.Double());
        }
    }
}
