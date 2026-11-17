package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.swing.*;
import java.awt.*;

/** Shared moonlit background; text, selection and controls stay native and accessible. */
class MenuScene extends JPanel {
    private boolean victory;
    MenuScene() { super(new GridBagLayout()); setBackground(new Color(2, 18, 29)); }
    void victoryBackdrop(boolean value) { victory = value; repaint(); }

    @Override public void paint(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        super.paint(g); g.dispose();
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        // Fill menu windows while favoring the right edge so the moon remains in view.
        var image = victory ? MenuAssets.VICTORY : MenuAssets.GARDEN;
        double scale = Math.max(getWidth() / (double) image.getWidth(),
                getHeight() / (double) image.getHeight());
        int w = (int) Math.ceil(image.getWidth() * scale);
        int h = (int) Math.ceil(image.getHeight() * scale);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(image, (int)((getWidth() - w) * .85), (getHeight() - h) / 2, w, h, null);
        g.dispose();
    }

    static JPanel card(String title) {
        JPanel card = new JPanel() {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                MoonlitStyle.glass(g, getWidth(), getHeight(), false); g.dispose();
            }
        };
        card.setOpaque(false); card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createCompoundBorder(MoonlitStyle.cardBorder(title),
                BorderFactory.createEmptyBorder(12, 18, 12, 18)));
        return card;
    }

    static JLabel label(String text, int size, boolean gold) {
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setAlignmentX(CENTER_ALIGNMENT);
        label.setFont(new Font(Font.SERIF, Font.BOLD, size));
        label.setForeground(gold ? MoonlitStyle.GOLD : MoonlitStyle.IVORY);
        return label;
    }

    static JButton button(String text, Runnable action) {
        JButton button = new JButton(text); MoonlitStyle.button(button);
        button.setFont(new Font(Font.SERIF, Font.BOLD, 20));
        button.setAlignmentX(CENTER_ALIGNMENT);
        button.setPreferredSize(new Dimension(300, 54));
        button.setMaximumSize(new Dimension(440, 54));
        button.addActionListener(event -> action.run()); return button;
    }
    static void gap(JPanel panel, int height) { panel.add(Box.createVerticalStrut(height)); }
}
