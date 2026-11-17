package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.*;

/** Brief dust entrance over the decorative wall; no modal window or focus changes. */
final class WizardPortrait extends JComponent {
    enum Reaction { NEUTRAL, CORRECT, WRONG, SUBMITTED }
    private Reaction reaction = Reaction.NEUTRAL;
    private boolean gatekeeper;
    private boolean finale;
    private boolean victory;

    void victory(boolean value) { victory = value; repaint(); }

    void finale(boolean value) { finale = value; repaint(); }

    void gatekeeper(boolean value) { gatekeeper = value; repaint(); }
    private long appeared;

    void react(Reaction next) {
        reaction = next;
        repaint();
    }

    Reaction reaction() { return reaction; }

    private final Timer entrance = new Timer(40, event -> {
        repaint();
        if (System.nanoTime() - appeared > 1_100_000_000L) {
            ((Timer) event.getSource()).stop();
        }
    });

    WizardPortrait() {
        setOpaque(false);
        setFocusable(false);
        setName("The Riddle Keeper");
    }

    void appear() {
        appeared = System.nanoTime();
        if (isDisplayable()) entrance.start();
        repaint();
    }

    @Override public void removeNotify() {
        entrance.stop();
        super.removeNotify();
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            double elapsed = appeared == 0 ? 2 : (System.nanoTime() - appeared) / 1_000_000_000.0;
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            var image = gatekeeper ? GatekeeperAssets.PORTRAIT
                    : finale ? (victory ? WizardAssets.VICTORY : WizardAssets.FRONT)
                    : switch (reaction) {
                case CORRECT -> WizardAssets.PLEASED;
                case WRONG -> WizardAssets.STERN;
                default -> WizardAssets.PORTRAIT;
            };
            double scale = Math.min(getWidth() / (double) image.getWidth(),
                    getHeight() / (double) image.getHeight());
            int width = (int) (image.getWidth() * scale);
            int height = (int) (image.getHeight() * scale);
            int x = (getWidth() - width) / 2, y = getHeight() - height;
            g.setComposite(AlphaComposite.SrcOver.derive((float) Math.min(1, 0.35 + elapsed * 2)));
            g.drawImage(image, x, y, width, height, null);
            g.setComposite(AlphaComposite.SrcOver);
            String feedback = switch (reaction) {
                case CORRECT -> gatekeeper ? "Passage granted." : "Correct! Well done.";
                case WRONG -> "Wrong - try again.";
                case SUBMITTED -> "Clue submitted.";
                default -> "";
            };
            if (!feedback.isEmpty()) {
                g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
                int boxWidth = Math.min(getWidth() - 8, g.getFontMetrics().stringWidth(feedback) + 20);
                int bx = getWidth() - boxWidth - 4, by = Math.max(0, getHeight() - 60);
                g.setColor(new Color(8, 24, 25, 250));
                g.fillRoundRect(bx, by, boxWidth, 32, 10, 10);
                g.setColor(reaction == Reaction.WRONG ? new Color(255, 190, 170)
                        : new Color(255, 236, 176));
                g.drawRoundRect(bx, by, boxWidth, 32, 10, 10);
                g.drawString(feedback, bx + 10, by + 22);
            }

            // Dust stays local to the portrait base and fades after the entrance.

            if (elapsed < 1.1) {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                for (int i = 0; i < 28; i++) {
                    double t = i / 27.0;
                    int px = (int) (getWidth() * (0.08 + t * 0.84));
                    int py = (int) (getHeight() - 8 - Math.sin(t * Math.PI) * 22
                            - elapsed * (8 + i % 5 * 3));
                    g.setColor(new Color(226, 192, 116, (int) (150 * (1 - elapsed / 1.1))));
                    g.fillOval(px, py, 2 + i % 3, 2 + i % 3);
                }
            }
        } finally {
            g.dispose();
        }
    }
}
