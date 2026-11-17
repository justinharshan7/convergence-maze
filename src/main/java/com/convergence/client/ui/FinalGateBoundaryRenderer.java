package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.game.TileType;
import java.awt.*;
import java.awt.geom.*;

/** Upright gate anchored at the north bank; uniform scale preserves the artwork's proportions. */
final class FinalGateBoundaryRenderer {
    private FinalGateBoundaryRenderer() { }

    static Rectangle2D frameBounds(int row, int col, int size) {
        double height = size * 1.5;
        double width = height * FinaleAssets.FRAME.getWidth() / FinaleAssets.FRAME.getHeight();
        double base = (row - 1.0) * size;
        return new Rectangle2D.Double((col + .5) * size - width / 2, base - height, width, height);
    }

    static void paint(Graphics2D graphics, char[][] view, int row, int col, int size, double opening) {
        int bank = row - 2;
        if (bank < 0 || bank >= view.length) return;
        Area blocked = new Area();
        for (int r = 0; r <= bank; r++) for (int c = 0; c < view[r].length; c++) {
            if (TileType.kind(view[r][c]) == TileType.WALL) {
                blocked.add(new Area(new Rectangle2D.Double(c * size, r * size, size, size)));
            }
        }
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.clip(blocked);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            Rectangle2D bounds = frameBounds(row, col, size);
            double x = bounds.getX(), y = bounds.getY(), width = bounds.getWidth(), height = bounds.getHeight();
            double base = bounds.getMaxY();
            var frame = FinaleAssets.FRAME;
            int sx1 = (int) (frame.getWidth() * .03), sy1 = (int) (frame.getHeight() * .32);
            int sx2 = (int) (frame.getWidth() * .24), sy2 = (int) (frame.getHeight() * .96);
            double wallHeight = height * .72;
            double wallWidth = wallHeight * (sx2 - sx1) / (sy2 - sy1);
            Area walls = new Area(blocked);
            walls.subtract(new Area(new Rectangle2D.Double(x + width * .32, y, width * .36, height)));
            Graphics2D wall = (Graphics2D) g.create();
            try {
                wall.clip(walls);
                int first = (int) Math.floor(-x / wallWidth) - 1;
                int last = (int) Math.ceil((view[0].length * size - x) / wallWidth) + 1;
                for (int i = first; i <= last; i++) {
                    double wx = x + i * wallWidth;
                    wall.drawImage(frame, (int) Math.floor(wx), (int) (base - wallHeight),
                            (int) Math.ceil(wx + wallWidth), (int) base, sx1, sy1, sx2, sy2, null);
                }
            } finally { wall.dispose(); }

            // Contact shading and the pillar base give the upright wall a grounded edge.

            g.setColor(new Color(0, 0, 0, 95));
            g.fill(new Rectangle2D.Double(0, base - size * .045, view[0].length * size, size * .045));
            g.drawImage(frame, (int) Math.round(x), (int) Math.round(y),
                    (int) Math.round(width), (int) Math.round(height), null);
            Graphics2D doors = (Graphics2D) g.create();
            try {
                doors.translate(x + width * .32, y + height * .17);
                doors.scale(width * .36 / 80, height * .79 / 80);
                for (int side : new int[]{-1, 1}) {
                    Graphics2D leaf = (Graphics2D) doors.create();
                    try {
                        double hinge = side < 0 ? 0 : 80;
                        double angle = Math.max(0, Math.min(1, opening)) * Math.toRadians(65);
                        double xx = Math.cos(angle), yx = -side * .30 * Math.sin(angle);
                        leaf.transform(new AffineTransform(xx, yx, 0, 1, hinge * (1 - xx), -hinge * yx));
                        leaf.clip(new Rectangle2D.Double(side < 0 ? 0 : 40, 0, 40, 80));
                        leaf.drawImage(FinaleAssets.DOORS, 0, 0, 80, 80, null);
                    } finally { leaf.dispose(); }
                }
            } finally { doors.dispose(); }
        } finally { g.dispose(); }
    }
}
