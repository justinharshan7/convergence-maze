package com.convergence.common;

/** Cosmetic identity only: the route continues to control keys, visibility and movement. */
public record AvatarChoice(int playerId, int route, int avatar) {
    public static final int COUNT = 3;
    private static final String[] NAMES = {"Azure", "Crimson", "Amber"};

    public AvatarChoice {
        if (playerId < 1 || route < 0 || route > 1 || avatar < 0 || avatar >= COUNT) {
            throw new IllegalArgumentException("Invalid avatar identity");
        }
    }

    public static String name(int avatar) { return NAMES[avatar]; }
    public String line() { return Protocol.AVATAR + " " + playerId + " " + route + " " + avatar; }
    public static AvatarChoice parse(String line) {
        String[] fields = line.split(" ");
        if (fields.length != 4 || !fields[0].equals(Protocol.AVATAR)) {
            throw new IllegalArgumentException("Invalid avatar frame");
        }
        return new AvatarChoice(Integer.parseInt(fields[1]), Integer.parseInt(fields[2]),
                Integer.parseInt(fields[3]));
    }
}
