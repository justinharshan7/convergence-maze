package com.convergence.server;

/**
 * OWNER: Server part (Rathishan M.).
 * The lobby is implemented in the networking package:
 *   com.convergence.net.server.round.LobbyManager   (Ready rules, both routes' seats)
 *   com.convergence.net.server.NetworkCoordinator   (LOBBY / START messages, round phases)
 * This class only points there, so there is one lobby implementation.
 */
public final class Lobby {
    private Lobby() { }
}
