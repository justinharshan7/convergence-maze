package com.convergence.game;

/**
 * OWNER: Member 1.
 * Clue n helps choice n on the other route. One submitted answer sends
 * a correct or incorrect path hint to that route's player. Neither player receives
 * answer correctness; the submitter receives the same neutral acknowledgement.
 */
public class Clue {

    // Directions describe the first step from the recipient's choice, in screen coordinates.

    public static String directionFor(int recipientRoute, int choice, boolean correct) {
        if (recipientRoute < 0 || recipientRoute > 1 || choice < 1 || choice > 3) {
            throw new IllegalArgumentException("Unknown route or choice");
        }
        String direction = correct
                ? new String[]{"DOWN", "DOWN", "RIGHT"}[choice - 1]
                : new String[]{"RIGHT", "LEFT", "DOWN"}[choice - 1];
        if (recipientRoute == 1) {
            if (direction.equals("LEFT")) return "RIGHT";
            if (direction.equals("RIGHT")) return "LEFT";
        }
        return direction;
    }
}
