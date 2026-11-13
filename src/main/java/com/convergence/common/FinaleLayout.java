package com.convergence.common;

/** One authoritative location for the elixir pedestal, beyond the seal's eastern rim. */
public final class FinaleLayout {
    public static final int JAR_ROW_OFFSET = 1;
    public static final int JAR_COL_OFFSET = 2;
    public static final double JAR_X_SHIFT = -.25;
    public static final double JAR_SCALE = .70;

    public static final double EXIT_CENTRE_Y = -.7;
    public static final double EXIT_HALF_WIDTH = .8;
    public static final double EXIT_HALF_HEIGHT = .22;

    private FinaleLayout() { }

    public static boolean blocksFoot(int finalRow, int finalCol, double x, double y, double radius) {
        double left = finalCol + JAR_COL_OFFSET + JAR_X_SHIFT;
        double top = finalRow + JAR_ROW_OFFSET;
        double nearX = Math.max(left, Math.min(x, left + JAR_SCALE));
        double nearY = Math.max(top, Math.min(y, top + JAR_SCALE));
        double dx = x - nearX, dy = y - nearY;
        return dx * dx + dy * dy < radius * radius;
    }

    /** Broad arrival seal before the north gate; independent from the question circle. */
    public static boolean onExit(int row, int col, double x, double y) {
        return Math.abs(x - col - .5) <= EXIT_HALF_WIDTH
                && Math.abs(y - row - EXIT_CENTRE_Y) <= EXIT_HALF_HEIGHT;
    }

    /** Two symmetrical rail arcs, with generous equal east/west openings. */
    public static boolean blocksFence(int row, int col, double x, double y, double radius) {
        double dx = x - col - FinaleCircle.CENTRE_X;
        double dy = y - row - FinaleCircle.CENTRE_Y;
        if (Math.abs(dx) > 1.6 || Math.abs(dy) > 1.15) return false;
        // Sample the fixed rail curve in world space, including end posts.
        for (int side : new int[]{-1, 1}) for (int i=0;i<=72;i++) {
            double angle = Math.toRadians(39 + i * (102.0/72));
            double px = Math.cos(angle) * FinaleCircle.RADIUS_X;
            double py = side * Math.sin(angle) * FinaleCircle.RADIUS_Y;
            double distance = radius + .035;
            if ((dx-px)*(dx-px)+(dy-py)*(dy-py) < distance*distance) return true;
        }
        return false;
    }

    /** Legacy whole-tile moves must not jump across a fence between legal endpoints. */
    public static boolean crossesFence(int row, int col, double x1, double y1, double x2, double y2) {
        for (int i=0;i<=20;i++) {
            double t=i/20.0;
            if (blocksFence(row,col,x1+(x2-x1)*t,y1+(y2-y1)*t,.16)) return true;
        }
        return false;
    }

    public static boolean jarCell(int finalRow, int finalCol, int row, int col) {
        return row == finalRow + JAR_ROW_OFFSET && col == finalCol + JAR_COL_OFFSET;
    }
}
