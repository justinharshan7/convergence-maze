package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.common.AvatarChoice;
import javax.swing.*;
import java.awt.*;

/** Front-facing cinematic portraits; server reservations still decide the lobby choice. */
final class AvatarSelectionPanel extends JPanel {
    private final JToggleButton[] choices = new JToggleButton[AvatarChoice.COUNT];
    private int avatar;

    AvatarSelectionPanel() {
        super(new BorderLayout()); setOpaque(false);
        JPanel gallery = new JPanel(new GridLayout(1, 3, 20, 0)); gallery.setOpaque(false);
        ButtonGroup group = new ButtonGroup();
        for (int n = 0; n < choices.length; n++) {
            final int index = n;
            JToggleButton button = new JToggleButton() {
                @Override protected void paintComponent(Graphics graphics) {
                    Graphics2D g = (Graphics2D) graphics.create();
                    try {
                        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                        MoonlitStyle.glass(g, getWidth(), getHeight(), isSelected());
                        var image = MenuAssets.PORTRAITS[index];
                        int footer = Math.max(56, (int) (getHeight() * .13));
                        double scale = Math.min((getWidth() - 34.0) / image.getWidth(),
                                (getHeight() - footer - 24.0) / image.getHeight());
                        int w = (int) Math.round(image.getWidth() * scale);
                        int h = (int) Math.round(image.getHeight() * scale);
                        int y = 16 + (getHeight() - footer - 24 - h) / 2;
                        g.drawImage(image, (getWidth() - w) / 2, y, w, h, null);
                        int line = getHeight() - footer;
                        g.setPaint(new GradientPaint(25, 0, new Color(245, 202, 112, 0),
                                getWidth() / 2f, 0, MoonlitStyle.GOLD, true));
                        g.drawLine(25, line, getWidth() - 26, line);
                        g.setColor(MoonlitStyle.GOLD);
                        g.drawPolygon(new int[]{getWidth()/2, getWidth()/2+5, getWidth()/2, getWidth()/2-5},
                                new int[]{line-5,line,line+5,line},4);
                        g.setFont(new Font(Font.SERIF, Font.BOLD, Math.min(34, Math.max(23, getWidth()/9))));
                        String name = AvatarChoice.name(index);
                        g.drawString(name, (getWidth() - g.getFontMetrics().stringWidth(name))/2,
                                line + (footer + g.getFontMetrics().getAscent())/2 - 4);
                        if (hasFocus()) {
                            g.setColor(MoonlitStyle.IVORY);
                            g.drawRoundRect(16,16,getWidth()-33,getHeight()-33,18,18);
                        }
                    } finally { g.dispose(); }
                }
            };
            button.setOpaque(false); button.setContentAreaFilled(false); button.setBorderPainted(false);
            button.setPreferredSize(new Dimension(250, 430));
            button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            button.setToolTipText("Select " + AvatarChoice.name(n));
            button.getAccessibleContext().setAccessibleName("Select " + AvatarChoice.name(n));
            button.addActionListener(event -> select(index));
            choices[n] = button; group.add(button); gallery.add(button);
        }
        add(gallery, BorderLayout.CENTER); select(0);
        for (int i=0; i<3; i++) {
            final int value=i;
            getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke((char)('1'+i)), "avatar"+i);
            getActionMap().put("avatar"+i, new AbstractAction() {
                @Override public void actionPerformed(java.awt.event.ActionEvent e) { select(value); }
            });
        }
    }

    void select(int value) {
        if (value < 0 || value >= choices.length) throw new IllegalArgumentException("Unknown avatar");
        avatar = value; choices[value].setSelected(true);
        getAccessibleContext().setAccessibleDescription("Selected: " + AvatarChoice.name(value)); repaint();
    }
    int selectedAvatar() { return avatar; }
}
