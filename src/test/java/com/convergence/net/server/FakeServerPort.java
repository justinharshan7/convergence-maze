package com.convergence.net.server;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Test double for GameServerPort: records what the network layer asked the game server to do. */
class FakeServerPort implements GameServerPort {

    final List<String> toPlayers = new CopyOnWriteArrayList<>();
    final List<String> direct = new CopyOnWriteArrayList<>();
    final List<String> calls = new CopyOnWriteArrayList<>();

    @Override public void sendToPlayers(String line) { toPlayers.add(line); }
    @Override public void sendTo(int playerId, String line) { direct.add(playerId + ":" + line); }
    @Override public void closeConnection(int playerId) { calls.add("close " + playerId); }
    @Override public void setPresence(int playerId, boolean connected) {
        calls.add("presence " + playerId + " " + connected);
    }
    @Override public void beginRound() { calls.add("begin"); }
    @Override public void pauseRound() { calls.add("pause"); }
    @Override public void resumeRound() { calls.add("resume"); }
    @Override public void resetRound() { calls.add("reset"); }
    @Override public void restorePlayer(int playerId) { calls.add("restore " + playerId); }

    String last() { return toPlayers.isEmpty() ? "" : toPlayers.get(toPlayers.size() - 1); }

    long count(String line) { return toPlayers.stream().filter(line::equals).count(); }
}
