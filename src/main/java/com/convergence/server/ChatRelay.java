package com.convergence.server;

import com.convergence.common.Protocol;
import com.convergence.game.Player;
import java.util.Objects;

/** Forwards one safe chat line using the connection's authoritative player identity. */
public class ChatRelay {
    private static final int MAX_MESSAGE_CHARACTERS = 200;
    private final GameServer server;

    public ChatRelay(GameServer server) {
        this.server = Objects.requireNonNull(server);
    }

    /** Broadcast to both players, including the sender. Text never supplies identity. */
    public void forward(int playerId, String message) {
        if (message == null) return;
        Player player = server.getState().getPlayer(playerId);
        if (player == null) return;
        String text = singleLine(message).strip();
        if (text.isBlank()) return;
        int count = text.codePointCount(0, text.length());
        if (count > MAX_MESSAGE_CHARACTERS)
            text = text.substring(0, text.offsetByCodePoints(0, MAX_MESSAGE_CHARACTERS));
        // Also sanitize names so the entire outgoing protocol message stays on one line.
        server.broadcast(Protocol.CHAT + " " + singleLine(player.name) + " : " + text);
    }

    private static String singleLine(String text) {
        return text.replaceAll("\\R", " ");
    }
}
