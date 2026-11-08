package com.convergence.client;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;

/** OWNER: Harshan. Static sprites and soft ground shadows, independent of movement rules. */
final class PlayerSpriteRenderer {
    private static final Color SHADOW_CONTACT = new Color(22, 24, 26, 72);

    private PlayerSpriteRenderer() {}

    // Both routes share a foot baseline; slots separate two players occupying the same tile.

    static Rectangle2D bounds(int team, double x, double y, double size, int slot) {
        var sprite = PlayerAssets.forTeam(team);
        double scale = Math.min(size * 0.72 / sprite.height(),
                size * (slot == 0 ? 0.76 : 0.46) / sprite.width());
        double width = sprite.width() * scale, height = sprite.height() * scale;
        double centre = x + size * (0.5 + slot * 0.19);
        return new Rectangle2D.Double(centre - width / 2, y + size * 0.89 - height, width, height);
    }

    static void paint(Graphics2D graphics, int team, double x, double y, double size, int slot) {
        var sprite = PlayerAssets.forTeam(team);
        Rectangle2D target = bounds(team, x, y, size, slot);
        Graphics2D player = (Graphics2D) graphics.create();
        try {
            player.clip(new Rectangle2D.Double(x, y, size, size));
            player.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            paintGroundShadow(player, target);
            player.drawImage(sprite.image(), (int) Math.round(target.getX()),
                    (int) Math.round(target.getY()), (int) Math.round(target.getMaxX()),
                    (int) Math.round(target.getMaxY()), sprite.left(), sprite.top(),
                    sprite.left() + sprite.width(), sprite.top() + sprite.height(), null);
        } finally {
            player.dispose();
        }
    }

    // Anchor one flattened contact shadow to the feet, offset slightly away from upper-left light.

    static void paintGroundShadow(Graphics2D graphics, Rectangle2D target) {
        Graphics2D shadow = (Graphics2D) graphics.create();
        try {
            shadow.translate(target.getCenterX() + target.getWidth() * 0.035,
                    target.getMaxY() + target.getHeight() * 0.012);
            shadow.scale(1, 0.18);
            float radius = (float) (target.getWidth() * 0.52);
            shadow.setPaint(new RadialGradientPaint(0, 0, radius,
                    new float[]{0, 0.22f, 0.6f, 1}, new Color[]{SHADOW_CONTACT,
                    new Color(22, 24, 26, 52), new Color(22, 24, 26, 16),
                    new Color(22, 24, 26, 0)}));
            shadow.fill(new Ellipse2D.Double(-radius, -radius, radius * 2, radius * 2));
        } finally {
            shadow.dispose();
        }
    }
}
