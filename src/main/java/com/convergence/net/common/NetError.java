package com.convergence.net.common;

/**
 * OWNER: Rathishan M. (networking).
 * Every connection problem the UI may need to show, each with a ready-to-display text.
 */
public enum NetError {
    REFUSED("Connection refused. Is the host's game running?"),
    TIMEOUT("No answer from the host. Check the IP address, the Wi-Fi and the host's firewall."),
    UNKNOWN_HOST("Unknown host address. Check the IP address."),
    PORT_IN_USE("The game port is already in use on this computer. Close the other game or server first."),
    GAME_FULL("The game is full (two players already joined)."),
    CONNECTION_LOST("The connection to the host was lost."),
    RECONNECT_REJECTED("The host did not accept the reconnection."),
    NETWORK("A network error occurred.");

    private final String userMessage;

    NetError(String userMessage) { this.userMessage = userMessage; }

    /** Short sentence that can be shown to the player as it is. */
    public String userMessage() { return userMessage; }
}
