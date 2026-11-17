package com.convergence.client.networking;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Private reconnect credentials retained only by this open menu window, never on disk or in labels. */
public final class MenuSessionMemory {
    private record Seat(String address, String name) { }
    private final Map<Seat, String> tokens = new LinkedHashMap<>();

    public synchronized void remember(String address, String name, String token) {
        if (token == null || !token.matches("[0-9a-f]{32}")) return;
        tokens.put(seat(address, name), token);
        while (tokens.size() > 8) tokens.remove(tokens.keySet().iterator().next());
    }

    public synchronized String tokenFor(String address, String name) { return tokens.get(seat(address, name)); }

    private Seat seat(String address, String name) {
        return new Seat(address.strip().toLowerCase(Locale.ROOT), name.strip());
    }
}
