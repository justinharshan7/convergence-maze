package com.convergence.net.server.monitor;

import com.convergence.net.common.NetMessage;
import com.convergence.net.common.NetProtocol;
import com.convergence.net.common.thread.StoppableThread;
import com.convergence.net.server.GameServerPort;
import com.convergence.net.server.session.PlayerSession;
import com.convergence.net.server.session.SessionRegistry;

/**
 * OWNER: Rathishan M. (networking).
 * Heartbeat thread, independent of any UI. Every interval it sends each connected player
 * PING &lt;millis&gt; &lt;yourLatencyMs&gt;. Any line from a player (PONG or other) counts as
 * alive. A player silent for longer than the timeout has missed its replies: the connection
 * is closed, which runs the normal disconnect (pause + recovery) path.
 * A timeout of 0 keeps sending PING but never closes connections.
 */
public final class HeartbeatMonitor extends StoppableThread {

    private final SessionRegistry sessions;
    private final GameServerPort server;
    private final long intervalMillis;
    private final long timeoutMillis;

    public HeartbeatMonitor(SessionRegistry sessions, GameServerPort server,
                            long intervalMillis, long timeoutMillis) {
        super("heartbeat");
        if (intervalMillis < 1) throw new IllegalArgumentException("intervalMillis must be positive");
        this.sessions = sessions;
        this.server = server;
        this.intervalMillis = intervalMillis;
        this.timeoutMillis = Math.max(0, timeoutMillis);
    }

    @Override
    protected void loopOnce() throws InterruptedException {
        Thread.sleep(intervalMillis);
        long now = System.currentTimeMillis();
        for (PlayerSession session : sessions.all()) {
            if (!session.isConnected()) continue;
            if (timeoutMillis > 0 && now - session.lastSeenMillis() > timeoutMillis) {
                System.out.println("Heartbeat: no reply from " + session + "; closing its connection.");
                server.closeConnection(session.playerId());
            } else {
                server.sendTo(session.playerId(),
                        NetMessage.format(NetProtocol.PING, now, session.latencyMillis()));
            }
        }
    }
}
