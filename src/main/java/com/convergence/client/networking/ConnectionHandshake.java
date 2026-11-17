package com.convergence.client.networking;

import com.convergence.net.client.NetEventListener;
import com.convergence.net.common.ConnectionException;
import com.convergence.net.common.LobbyState;
import com.convergence.net.common.NetError;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** TCP connection alone is insufficient: the server must accept the player into its lobby. */
public final class ConnectionHandshake implements NetEventListener {
    private final CompletableFuture<Void> accepted = new CompletableFuture<>();

    @Override public void onLobby(LobbyState state) { accepted.complete(null); }

    @Override public void onConnectionError(NetError error) {
        accepted.completeExceptionally(new ConnectionException(error, "joining game"));
    }

    // Called only on the background connection worker, never on Swing's event thread.

    public void await(long timeoutMillis) throws IOException {
        try {
            accepted.get(timeoutMillis, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            throw new ConnectionException(NetError.TIMEOUT, "waiting for the game lobby", e);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof IOException error) throw error;
            throw new IOException("Could not join the game", e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Connection attempt cancelled", e);
        }
    }
}
