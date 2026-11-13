package com.convergence.common;

/** Shared geometry for the visible finale seal, in map-tile coordinates. */
public final class FinaleCircle {
    public static final double CENTRE_X = .5;
    public static final double CENTRE_Y = .8;
    public static final double RADIUS_X = 1.25;
    public static final double RADIUS_Y = RADIUS_X * .65;

    private FinaleCircle() { }

    public static boolean contains(int row, int col, double worldX, double worldY) {
        double dx = (worldX - col - CENTRE_X) / RADIUS_X;
        double dy = (worldY - row - CENTRE_Y) / RADIUS_Y;
        return dx * dx + dy * dy <= 1.0 + 1e-9;
    }
}
