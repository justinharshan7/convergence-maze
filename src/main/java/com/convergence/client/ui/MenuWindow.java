package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.common.Protocol;
import com.convergence.net.client.NetEventListener;
import com.convergence.net.common.*;
import com.convergence.net.server.host.HostedServer;
import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/** Owns screen navigation and connection lifetime; backend services own all round decisions. */
public final class MenuWindow extends JFrame {
    private final CardLayout layout = new CardLayout();
    private final JPanel pages = new JPanel(layout);
    private final MainMenuScreen main;
    private final ConnectionScreen connection;
    private final LobbyScreen lobby;
    private final EndScreen ending;
    private final MenuSessionMemory sessions = new MenuSessionMemory();
    private final SceneFade sceneFade = new SceneFade();
    private ConnectionScreen.Request activeRequest;
    private NetworkClient client;
    private HostedServer hosted;
    private GamePanel game;
    private int ownTeam = -1;
    private RoundOutcome lastOutcome;
    private boolean victoryShowing;
    private javax.swing.Timer victoryTimer;
    private volatile long epoch;
    private java.util.concurrent.CompletableFuture<Void> hostStopped =
            java.util.concurrent.CompletableFuture.completedFuture(null);

    public MenuWindow(String initialHost, String initialName) {
        super("Convergence Maze");
        connection = new ConnectionScreen(initialHost, initialName, this::connect, this::mainMenu);
        lobby = new LobbyScreen(() -> {
            if (client != null) client.session().ready();
        }, this::mainMenu, avatar -> {
            if (client != null) client.send(Protocol.SELECT_AVATAR + " " + avatar);
        });
        ending = new EndScreen(() -> {
            if (client != null) client.session().returnToLobby();
        }, this::mainMenu, () -> show("GAME"));
        main = new MainMenuScreen(() -> show("INSTRUCTIONS"), this::quit, () -> show("INTRO"));
        CinematicArtwork intro = new CinematicArtwork(MenuAssets.INTRO, "Enter the Maze",
                .294, .857, .412, .105, () -> show("MAIN"));
        pages.add(intro, "INTRO");
        pages.add(main, "MAIN");
        pages.add(new InstructionsScreen(() -> { connection.reset(); show("CONNECT"); },
                () -> show("MAIN")), "INSTRUCTIONS");
        pages.add(connection, "CONNECT");
        pages.add(lobby, "LOBBY");
        pages.add(ending, "END");
        setContentPane(pages);
        setGlassPane(sceneFade);
        setSize(1360, 900);
        setMinimumSize(new Dimension(960, 720));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent event) { quit(); }
            @Override public void windowDeactivated(WindowEvent event) {
                if (game != null) game.stopInput();
            }
        });
        show("INTRO");
        setVisible(true);
    }

    private void show(String page) {
        layout.show(pages, page);
        revalidate();
        repaint();
        if (page.equals("GAME") && game != null) game.focusMaze();
    }

    // Each attempt has an identity so late worker/events cannot reopen an abandoned session.

    private void connect(ConnectionScreen.Request request) {
        closeSession();
        java.util.concurrent.CompletableFuture<Void> previousHostStopped = hostStopped;
        long attempt = ++epoch;
        int selectedAvatar = main.selectedAvatar();
        String rememberedToken = request.host() ? null : sessions.tokenFor(request.address(), request.name());
        final String resumeToken = rememberedToken != null || request.host()
                ? rememberedToken : SavedJoin.tokenFor(request.address(), request.name());
        activeRequest = request;
        NetworkClient network = new NetworkClient();
        GamePanel panel = new GamePanel(request.name(), network);
        client = network;
        game = panel;
        ownTeam = -1;
        lastOutcome = null;
        panel.setOnResults(() -> show("END"));
        panel.setOnMainMenu(this::mainMenu);
        network.session().addListener(events(attempt));
        pages.add(panel, "GAME");
        connection.busy(true);
        new SwingWorker<HostedServer, Void>() {
            @Override protected HostedServer doInBackground() throws Exception {
                HostedServer server = null;
                ConnectionHandshake handshake = new ConnectionHandshake();
                network.session().addListener(handshake);
                try {
                    previousHostStopped.get(7, java.util.concurrent.TimeUnit.SECONDS);
                    if (attempt != epoch) return null;
                    if (request.host()) server = HostedServer.start();
                    if (attempt != epoch) {
                        if (server != null) server.stop();
                        return null;
                    }
                    boolean resumed = network.connectPlayer(request.address(), Protocol.PORT,
                            request.name(), resumeToken, line -> {
                        if (attempt == epoch) {
                            panel.receive(line);
                            if (line.startsWith("INTERACTION - AVATAR_TAKEN ")) {
                                SwingUtilities.invokeLater(() -> {
                                    if (attempt == epoch) lobby.avatarNotice(
                                            "Avatar already reserved. Choose another below before Ready.");
                                });
                            }
                            if (line.startsWith(Protocol.AVATAR + " ")) {
                                var choice = com.convergence.common.AvatarChoice.parse(line);
                                SwingUtilities.invokeLater(() -> {
                                    if (attempt != epoch) return;
                                    lobby.avatar(choice.route(), choice.avatar());
                                    ending.avatar(choice.route(), choice.avatar());
                                });
                            }
                        }
                    }, () -> {});
                    if (attempt != epoch) {
                        network.close();
                        if (server != null) server.stop();
                        return null;
                    }
                    if (!resumed) network.send(Protocol.SELECT_AVATAR + " " + selectedAvatar);
                    handshake.await(com.convergence.net.common.NetConfig.CONNECT_TIMEOUT_MS);
                    if (attempt == epoch) restartFinishedRoundOnRejoin(resumed, network);
                    return server;
                } catch (Exception error) {
                    network.close();
                    if (server != null) server.stop();
                    throw error;
                } finally {
                    network.session().removeListener(handshake);
                }
            }

            @Override protected void done() {
                try {
                    HostedServer server = get();
                    if (attempt != epoch) {
                        stopHost(server);
                        return;
                    }
                    hosted = server;
                    connection.busy(false);
                    lobby.connection(server == null ? "Host: " + request.address() + ":5000"
                            : "Share this IP: " + server.lanAddress() + ":" + server.port());
                } catch (Exception error) {
                    if (attempt != epoch) return;
                    Throwable cause = error.getCause() == null ? error : error.getCause();
                    if (cause instanceof ConnectionException problem) connection.error(problem.error());
                    else connection.error("Could not connect to the host. Please try again.");
                    show("CONNECT");
                }
            }
        }.execute();
    }

    /** Returning from Main Menu to a finished server requests a fresh lobby before Ready. */
    static void restartFinishedRoundOnRejoin(boolean resumed, NetworkClient network) {
        var state = network.session().lobby();
        if (resumed && state != null && "ENDED".equals(state.phase()))
            network.session().returnToLobby();
    }

    private NetEventListener events(long attempt) {
        return new NetEventListener() {
            private void ui(Runnable action) {
                SwingUtilities.invokeLater(() -> { if (attempt == epoch) action.run(); });
            }
            @Override public void onConnected(int id, int team) { ui(() -> ownTeam = team); }
            @Override public void onLobby(LobbyState state) {
                ui(() -> {
                    lobby.update(state, ownTeam);
                    if (state.phase().equals("LOBBY")) show("LOBBY");
                    if (state.phase().equals("PAUSED") || state.phase().equals("PLAYING")) show("GAME");
                    if (state.phase().equals("ENDED") && !victoryShowing) {
                        ending.outcome(lastOutcome == null ? RoundOutcome.RECOVERY_FAILED : lastOutcome);
                        show("END");
                    }
                });
            }
            @Override public void onRoundStarted() { ui(() -> show("GAME")); }
            @Override public void onResumed() { ui(() -> show("GAME")); }
            @Override public void onRoundEnded(RoundOutcome outcome) {
                ui(() -> {
                    lastOutcome = outcome;
                    ending.outcome(outcome);
                    if (outcome != RoundOutcome.WIN) { show("END"); return; }
                    victoryShowing = true;
                    show("GAME");
                    victoryTimer = new javax.swing.Timer(FinalePresentation.VICTORY_HOLD_MS, event -> {
                        sceneFade.start(() -> attempt == epoch && lastOutcome == RoundOutcome.WIN, () -> {
                            victoryShowing = false;
                            show("END");
                        });
                    });
                    victoryTimer.setRepeats(false);
                    victoryTimer.start();
                });
            }
            @Override public void onReturnedToLobby() {
                ui(() -> { cancelVictory(); lastOutcome = null; show("LOBBY"); });
            }
            @Override public void onConnectionError(NetError error) {
                ui(() -> {
                    // The earned victory scene belongs to this player until they leave it.
                    if(lastOutcome==RoundOutcome.WIN) {
                        if(!victoryShowing) show("END");
                        return;
                    }
                    connection.error(error);
                    if (game != null) game.setPlaying(false);
                    show("CONNECT");
                });
            }
        };
    }

    private void mainMenu() {
        if (client != null) {
            String message = hosted == null
                    ? "Leave this game and return to the main menu?"
                    : "Leave this game and return to the main menu?\n"
                            + "You are the host. Leaving will disconnect both players.";
            int choice = JOptionPane.showOptionDialog(this, message, "Leave game?",
                    JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE, null,
                    new String[]{"Leave game", "Cancel"}, "Cancel");
            if (choice != JOptionPane.YES_OPTION) return;
        }
        epoch++;
        closeSession();
        connection.busy(false);
        show("MAIN");
    }

    private void cancelVictory() {
        victoryShowing = false;
        if (victoryTimer != null) victoryTimer.stop();
        sceneFade.cancel();
    }

    private void closeSession() {
        cancelVictory();
        if (game != null) { game.stop(); pages.remove(game); game = null; }
        if (client != null) {
            if (activeRequest != null && !activeRequest.host()) {
                String token = client.session().token();
                sessions.remember(activeRequest.address(), activeRequest.name(), token);
                SavedJoin.remember(activeRequest.address(), activeRequest.name(), token);
            }
            client.close(); client = null;
        }
        activeRequest = null;
        HostedServer previous = hosted;
        hosted = null;
        stopHost(previous);
    }

    // Closing a hosted session disconnects both players; never wait for server threads on Swing.

    private void stopHost(HostedServer server) {
        if (server == null) return;

        // Release the previous listening port before another Host attempt binds it.

        hostStopped = hostStopped.handle((ignored, error) -> null).thenRunAsync(server::stop);
    }

    private void quit() { epoch++; closeSession(); dispose(); }
}
