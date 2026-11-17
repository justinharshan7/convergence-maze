package com.convergence.client.ui;

import com.convergence.client.networking.*;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

/** Whole-image fitting and real keyboard-accessible controls over approved screen artwork. */
final class CinematicArtwork extends JPanel {
    private static final java.util.Map<BufferedImage,BufferedImage> BACKDROPS =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private BufferedImage image;

    private static BufferedImage backdrop(BufferedImage source) {
        return BACKDROPS.computeIfAbsent(source, key -> {
            int w=64,h=Math.max(16,(int)Math.round(64.0*key.getHeight()/key.getWidth()));
            BufferedImage small=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
            Graphics2D g=small.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(key,0,0,w,h,null);g.dispose();
            float[] weights=new float[25];java.util.Arrays.fill(weights,1f/25);
            var blur=new java.awt.image.ConvolveOp(new java.awt.image.Kernel(5,5,weights),
                    java.awt.image.ConvolveOp.EDGE_NO_OP,null);
            for(int pass=0;pass<3;pass++) small=blur.filter(small,null);
            return small;
        });
    }
    final JButton action = new JButton();
    private final double left, top, width, height;

    CinematicArtwork(BufferedImage image, String label, double left, double top,
                     double width, double height, Runnable run) {
        this.image = image; this.left = left; this.top = top; this.width = width; this.height = height;
        setLayout(null); setBackground(new Color(2, 18, 29));
        // The approved image contains the button lettering. The live button adds input/focus only.
        action.setToolTipText(label); action.getAccessibleContext().setAccessibleName(label);
        action.setOpaque(false); action.setContentAreaFilled(false); action.setBorderPainted(false);
        action.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        action.addActionListener(event -> run.run());
        action.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override public void focusGained(java.awt.event.FocusEvent e) { repaint(); }
            @Override public void focusLost(java.awt.event.FocusEvent e) { repaint(); }
        });
        add(action);
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke("ENTER"), "continue");
        getActionMap().put("continue", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent event) { action.doClick(); }
        });
    }

    void artwork(BufferedImage next) { image = next; revalidate(); repaint(); }

    static Rectangle bounds(BufferedImage image, int width, int height) {
        double scale = Math.min(width / (double) image.getWidth(), height / (double) image.getHeight());
        int w = (int) Math.round(image.getWidth() * scale), h = (int) Math.round(image.getHeight() * scale);
        return new Rectangle((width - w) / 2, (height - h) / 2, w, h);
    }

    static void paint(Graphics graphics, BufferedImage image, int width, int height) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setColor(new Color(2, 18, 29)); g.fillRect(0, 0, width, height);
        Rectangle r = bounds(image, width, height);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        // A diffuse scenery backdrop fills spare space without reflected UI or stretched edge stripes.
        BufferedImage scenery=backdrop(image);
        double cover=Math.max(width/(double)scenery.getWidth(),height/(double)scenery.getHeight());
        int bw=(int)Math.ceil(scenery.getWidth()*cover),bh=(int)Math.ceil(scenery.getHeight()*cover);
        g.drawImage(scenery,(width-bw)/2,(height-bh)/2,bw,bh,null);
        g.drawImage(image,r.x,r.y,r.width,r.height,null);
        g.dispose();
    }

    @Override public void doLayout() {
        Rectangle r = bounds(image, getWidth(), getHeight());
        action.setBounds(r.x + (int) Math.round(r.width * left), r.y + (int) Math.round(r.height * top),
                (int) Math.round(r.width * width), (int) Math.round(r.height * height));
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics); paint(graphics, image, getWidth(), getHeight());
        if (action.hasFocus() || action.getModel().isRollover()) {
            graphics.setColor(MoonlitStyle.GOLD);
            Rectangle r = action.getBounds();
            graphics.drawRoundRect(r.x + 2, r.y + 2, r.width - 5, r.height - 5, 8, 8);
        }
    }
}
