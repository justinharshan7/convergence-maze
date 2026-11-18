package com.convergence.client.networking;

import java.util.prefs.Preferences;

/** Remembers the last joined host and seat across app restarts on this computer. */
public final class SavedJoin {
    private static final Preferences PREFS = Preferences.userNodeForPackage(SavedJoin.class);
    private static final String HOST = "lastJoinHost";
    private static final String NAME = "lastJoinName";
    private static final String TOKEN = "lastJoinToken";

    private SavedJoin() { }

    public static String hostOr(String fallback) {
        String value = PREFS.get(HOST, "");
        return value.isBlank() ? fallback : value;
    }

    public static String nameOr(String fallback) {
        String value = PREFS.get(NAME, "");
        return value.isBlank() ? fallback : value;
    }

    public static String tokenFor(String host, String name) {
        if (host == null || name == null
                || !host.strip().equalsIgnoreCase(PREFS.get(HOST, ""))
                || !name.strip().equals(PREFS.get(NAME, ""))) return null;
        String token = PREFS.get(TOKEN, "");
        return token.matches("[0-9a-f]{32}") ? token : null;
    }

    public static void remember(String host, String name, String token) {
        if (host == null || host.isBlank() || name == null || name.isBlank()
                || token == null || !token.matches("[0-9a-f]{32}")) return;
        PREFS.put(HOST, host.strip());
        PREFS.put(NAME, name.strip());
        PREFS.put(TOKEN, token);
    }
}
