package com.convergence.net.server;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Test double for GameServerPort: records what the network layer asked the game server to do. */
class FakeServerPort implements GameServerPort {

    final List<String> broadcasts = new CopyOnWriteArrayList<>();
    final List<String> direct = new CopyOnWriteArrayList<>();
    volatile int roundsBegun;

    @Override public void broadcast(String line) { broadcasts.add(line); }

    @Override public void sendTo(int playerId, String line) { direct.add(playerId + ":" + line); }

    @Override public void beginRound() { roundsBegun++; }

    String lastBroadcast() {
        return broadcasts.isEmpty() ? "" : broadcasts.get(broadcasts.size() - 1);
    }
}
