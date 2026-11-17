package com.convergence.client.ui;

import com.convergence.client.networking.*;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;

/** OWNER: Harshan. Static sprites and soft ground shadows, independent of movement rules. */
final class PlayerSpriteRenderer {
    private static final double HEIGHT_RATIO = 0.64;
    private static final Color SHADOW_CONTACT = new Color(5, 8, 10, 145);

    private PlayerSpriteRenderer() {}

    // Both routes share a foot baseline; slots separate two players occupying the same tile.

    static Rectangle2D bounds(int team, double x, double y, double size, int slot) {
        return bounds(PlayerAssets.forTeam(team), x, y, size, slot);
    }

    private static Rectangle2D bounds(PlayerAssets.Sprite sprite, double x, double y,
                                      double size, int slot) {
        double scale = Math.min(size * HEIGHT_RATIO / sprite.height(),
                size * (slot == 0 ? 0.76 : 0.46) / sprite.width());
        double width = sprite.width() * scale, height = sprite.height() * scale;
        double centre = x + size * (0.5 + slot * 0.19);
        return new Rectangle2D.Double(centre - width / 2, y + size * 0.89 - height, width, height);
    }

    static void paint(Graphics2D graphics, int team, double x, double y, double size, int slot) {
        paint(graphics, team, x, y, size, slot, PlayerFacing.DOWN);
    }

    static void paint(Graphics2D graphics, int team, double x, double y, double size,
                      int slot, PlayerFacing facing) {
        paint(graphics, team, x, y, size, slot, facing, -1);
    }

    // A negative frame selects the retained idle direction after walking ends.

    static void paint(Graphics2D graphics, int team, double x, double y, double size,
                      int slot, PlayerFacing facing, int frame) {
        var sprite = frame < 0 ? PlayerAssets.forAvatar(team, facing)
                : PlayerWalkAssets.forAvatar(team, facing, frame);
        Rectangle2D target = bounds(sprite, x, y, size, slot);
        Graphics2D player = (Graphics2D) graphics.create();
        try {
            player.clip(new Rectangle2D.Double(x, y, size, size));
            player.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            CharacterLighting.paintCastShadow(player, target);
            paintGroundShadow(player, target);
            player.drawImage(sprite.image(), (int) Math.round(target.getX()),
                    (int) Math.round(target.getY()), (int) Math.round(target.getMaxX()),
                    (int) Math.round(target.getMaxY()), sprite.left(), sprite.top(),
                    sprite.left() + sprite.width(), sprite.top() + sprite.height(), null);
        } finally {
            player.dispose();
        }
    }

    // Free positions represent the feet, not the centre of a decorative tile.

    static void paintFree(Graphics2D graphics, int team, double footX, double footY,
                          double size, PlayerFacing facing, int frame) {
        paint(graphics, team, footX - size * 0.5, footY - size * 0.89,
                size, 0, facing, frame);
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
                    new Color(5, 8, 10, 105), new Color(5, 8, 10, 35),
                    new Color(5, 8, 10, 0)}));
            shadow.fill(new Ellipse2D.Double(-radius, -radius, radius * 2, radius * 2));
        } finally {
            shadow.dispose();
        }
    }
}
