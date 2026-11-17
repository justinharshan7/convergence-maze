package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.common.Protocol;

import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.JButton;
import javax.swing.JTextField;
import javax.swing.JTextArea;
import javax.swing.BorderFactory;
import javax.swing.JSplitPane;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.io.IOException;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;

/**
 * OWNER: Member 1. The player window: 5 x 5 view, chat, timer.
 * Already working: movement, chat, time display, traps, key questions and server-filtered views.
 * Lifecycle events control input; all gameplay decisions remain server-owned.
 */
final class GamePanel extends JPanel {
    private final MazePanel mazePanel = new MazePanel();
    private final NetworkClient network;
    private final MovementInput movement;
    private final JLabel timeLabel = new JLabel("Time: -");
    private final ChatPanel chatPanel;
    private final JSplitPane sidebar;
    private final NotificationPanel notifications = new NotificationPanel();
    private final String playerName;
    private volatile int myId = -1;
    private final QuestionPanel questionPanel = new QuestionPanel();
    private final JTextArea prompt = questionPanel.prompt;
    private final JTextField answer = questionPanel.answer;
    private final JTextArea questionStatus = questionPanel.status;
    private String questionId;
    private final JButton submit = questionPanel.submit;
    private final JButton cancel = questionPanel.cancel;
    private String finalSession;
    private int finalProgress = -1;
    private boolean playing;
    private boolean restoring;
    private final java.util.Set<String> displayedHints = new java.util.HashSet<>();
    private Runnable onMainMenu = () -> {};
    private final JLabel connectionStatus = new JLabel();
    private final JButton results = new JButton("Results");
    private Runnable onResults = () -> {};
    private boolean won;
    private boolean exitGuidance;
    private boolean roundEnded;
    private final CheckpointPanel checkpointPanel = new CheckpointPanel();
    private final WizardPlayArea playArea = new WizardPlayArea(mazePanel, questionPanel);
    private final javax.swing.Timer victoryWelcome = new javax.swing.Timer(2800, event -> celebrateFinale());

    private void celebrateFinale() {
        victoryWelcome.stop();
        if(!won || !roundEnded) return;
        questionPanel.setKind("WIN"); questionPanel.correctReaction();
        prompt.setText("Together, you have opened the way. Welcome to the Land of Wonders!");
        questionStatus.setText("Shared victory - elixir full: 3/3.");
        answer.setEnabled(false); submit.setEnabled(false); cancel.setEnabled(false);
        questionPanel.setVisible(true);
        notifications.addMessage("[game] Welcome to the Land of Wonders!");
        revalidate(); repaint();
    }

    GamePanel(String name, NetworkClient network) {
        super(new BorderLayout());
        playerName = name;
        this.network = network;
        movement = new MovementInput(mazePanel, network::send, mazePanel::face);
        mazePanel.setOnFinalInteract(() -> {
            if (playing && !roundEnded && questionId == null) {
                movement.stop();
                network.send(Protocol.INTERACT);
            }
        });

        chatPanel = new ChatPanel(
                text -> network.send(Protocol.CHAT + " " + text),
                () -> mazePanel.requestFocusInWindow());

        setLayout(new BorderLayout());
        JPanel header = new JPanel(new BorderLayout(12, 0));
        GameTheme.surface(header);
        GameTheme.label(timeLabel, true);
        timeLabel.setFont(new java.awt.Font(java.awt.Font.SERIF, java.awt.Font.BOLD, 18));
        header.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
        JLabel gameTitle = new JLabel("Convergence Maze");
        gameTitle.setFont(new java.awt.Font(java.awt.Font.SERIF, java.awt.Font.BOLD, 20));
        GameTheme.label(gameTitle, true);
        timeLabel.setHorizontalAlignment(JLabel.CENTER);
        header.add(gameTitle, BorderLayout.WEST);
        header.add(timeLabel, BorderLayout.CENTER);
        JPanel actions = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 8, 0));
        GameTheme.surface(actions);
        actions.add(checkpointPanel);
        JButton menu = new JButton("Main Menu");
        GameTheme.button(menu);
        menu.addActionListener(event -> onMainMenu.run());
        actions.add(menu);
        GameTheme.button(results);
        results.setVisible(false);
        results.addActionListener(event -> onResults.run());
        actions.add(results);
        header.add(actions, BorderLayout.EAST);
        GameTheme.label(connectionStatus, false);
        connectionStatus.setVisible(false);
        header.add(connectionStatus, BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);
        add(playArea, BorderLayout.CENTER);
        sidebar = createSidebar(notifications, chatPanel);
        add(sidebar, BorderLayout.EAST);
        questionPanel.setVisible(false);
        Runnable submitAnswer = () -> {
            if (playing && !roundEnded && questionId != null) {
                network.send(Protocol.ANSWER + " " + questionId + " " + questionPanel.submission());
            }
        };
        questionPanel.hint.addActionListener(event -> {
            if (playing && !roundEnded && questionId != null) {
                network.send(Protocol.REQUEST_HINT + " " + questionId);
            }
        });
        answer.addActionListener(e -> submitAnswer.run());
        submit.addActionListener(e -> submitAnswer.run());
        cancel.addActionListener(e -> {
            if (questionId != null) network.send(Protocol.CANCEL + " " + questionId);
            closeQuestion();
        });

        mazePanel.setFocusable(true);
        mazePanel.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (!playing || roundEnded) return;
                switch (e.getKeyCode()) {
                    case KeyEvent.VK_E:
                        movement.stop();
                        network.send(Protocol.INTERACT);
                        break;
                    default:
                        break;
                }
            }
        });

        network.session().addListener(new com.convergence.net.client.NetEventListener() {
            @Override public void onRoundStarted() { ui(() -> setPlaying(true)); }
            @Override public void onPaused(int seconds) {
                ui(() -> pause("Partner disconnected. Recovery: " + seconds + " seconds."));
            }
            @Override public void onRecovering(int attempt, int seconds) {
                ui(() -> pause("Reconnecting… attempt " + attempt + " · " + seconds + " seconds."));
            }
            @Override public void onRestoreStarted() {
                ui(() -> { restoring = true; pause("Restoring your saved progress…"); });
            }
            @Override public void onRestoreFinished() { ui(() -> restoring = false); }
            @Override public void onResumed() { ui(() -> setPlaying(true)); }
            @Override public void onReturnedToLobby() { ui(GamePanel.this::resetRound); }
            @Override public void onRoundEnded(com.convergence.net.common.RoundOutcome outcome) {
                ui(() -> {
                    roundEnded = true;
                    results.setVisible(true);
                    setPlaying(false);
                    playArea.endRound();
                });
            }
            @Override public void onConnectionError(com.convergence.net.common.NetError error) {
                ui(() -> pause(error.userMessage()));
            }
        });
    }

    private static void ui(Runnable action) { SwingUtilities.invokeLater(action); }

    void setOnResults(Runnable action) { onResults = action; }

    void setOnMainMenu(Runnable action) { onMainMenu = action; }

    void focusMaze() { if (playing) mazePanel.requestFocusInWindow(); }

    void setPlaying(boolean value) {
        playing = value && !roundEnded;
        movement.setEnabled(playing);
        if (!playing) mazePanel.stopMotion();
        connectionStatus.setVisible(false);
        boolean answering = playing && questionId != null;
        answer.setEnabled(answering);
        submit.setEnabled(answering);
        cancel.setEnabled(answering || playing && exitGuidance && !won);
        questionPanel.hint.setEnabled(answering && !questionPanel.hintText.isVisible());
        if (playing && !questionPanel.isVisible()) focusMaze();
        revalidate();
    }

    private void pause(String message) {
        setPlaying(false);
        connectionStatus.setText(message);
        connectionStatus.setVisible(true);
        revalidate();
    }

    // Reset client presentation only; the server has already created the new round.

    void resetRound() {
        playing = false;
        victoryWelcome.stop();
        won = false;
        exitGuidance=false;
        roundEnded = false;
        results.setVisible(false);
        restoring = false;
        questionId = null;
        finalSession = null;
        finalProgress = -1;
        movement.setEnabled(false);
        questionPanel.setVisible(false);
        questionPanel.setKind("KEY");
        prompt.setText("");
        answer.setText("");
        questionStatus.setText("");
        mazePanel.resetRound();
        checkpointPanel.setStatus(0, false, false, true);
        playArea.resetRound();
        notifications.clear();
        displayedHints.clear();
        timeLabel.setText("Time: 20:00");
        connectionStatus.setVisible(false);
        revalidate();
        repaint();
    }

    void stopInput() { movement.stop(); }

    void stop() {
        victoryWelcome.stop();
        playing = false;
        movement.setEnabled(false);
        mazePanel.stopMotion();
        questionPanel.setVisible(false);
    }

    // Give wrapped messages more room while keeping independent history heights.

    static JSplitPane createSidebar(NotificationPanel notifications, ChatPanel chat) {
        JSplitPane sidebar = new JSplitPane(JSplitPane.VERTICAL_SPLIT, notifications, chat);
        sidebar.setResizeWeight(1.0 / 3.0);
        sidebar.setContinuousLayout(true);
        sidebar.setDividerSize(6);
        sidebar.setBorder(BorderFactory.createEmptyBorder());
        GameTheme.divider(sidebar);
        sidebar.setPreferredSize(new Dimension(340, 200));
        return sidebar;
    }

    @Override public void doLayout() {
        if (sidebar != null) {
            int width = Math.max(264, Math.min(380, (int) (getWidth() * .23)));
            sidebar.setPreferredSize(new Dimension(width, 200));
        }
        super.doLayout();
    }

    private static String formatTime(int seconds) {
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }

    private void closeQuestion() {
        if (won) return;
        questionId = null;
        questionPanel.setVisible(false);
        playArea.refreshPrompt();
        revalidate();
        mazePanel.requestFocusInWindow();
    }

    /** Called from the network thread, so UI changes go through invokeLater. */
    void receive(String line) {
        String[] p = line.split(" ", 4);
        switch (p[0]) {
            case Protocol.CENTRE: {
                SwingUtilities.invokeLater(() -> {
                    if (p[1].equals("-")) mazePanel.clearCentre();
                    else mazePanel.setCentre(Integer.parseInt(p[1]), Integer.parseInt(p[2]));
                    playArea.refreshPrompt();
                });
                break;
            }
            case Protocol.CHECKPOINT: {
                String[] checkpoint = line.split(" ");
                SwingUtilities.invokeLater(() -> checkpointPanel.setStatus(
                        Integer.parseInt(checkpoint[1]), checkpoint[2].equals("1"),
                        checkpoint[3].equals("1"), checkpoint[4].equals("1")));
                break;
            }
            case Protocol.FINAL_PROGRESS: {
                int progress = Integer.parseInt(p[2]);
                SwingUtilities.invokeLater(() -> {
                    if (finalSession != null && !finalSession.equals(p[1])) return;
                    if (progress < finalProgress) return;
                    finalSession = p[1];
                    finalProgress = progress;
                    mazePanel.setFinalProgress(progress, !restoring);
                });
                break;
            }
            case Protocol.FINAL_PUZZLE: {
                String[] finale = line.split(" ", 7);
                int progress = Integer.parseInt(finale[3]);
                int letters = Integer.parseInt(finale[5]);
                SwingUtilities.invokeLater(() -> {
                    if (roundEnded || progress < finalProgress) return;
                    if (finalSession != null && !finalSession.equals(finale[1])) return;
                    finalSession = finale[1];
                    finalProgress = progress;
                    mazePanel.setFinalProgress(progress, !restoring);
                    String token = finale[1] + ":" + finale[2];
                    boolean sameQuestion = token.equals(questionId);
                    questionId = token;
                    boolean advanced = progress > 0 && !sameQuestion && questionPanel.isVisible();
                    questionPanel.setKind("FINAL");
                    if (advanced) questionPanel.correctReaction();
                    prompt.setText(finale[6] + "\n" + "_ ".repeat(letters).trim());
                    if (!sameQuestion) answer.setText("");
                    questionStatus.setText("Shared finale: " + progress + "/3. Either player can answer.");
                    movement.stop();
                    questionPanel.setVisible(true);
                    revalidate();
                    if (!sameQuestion) answer.requestFocusInWindow();
                });
                break;
            }
            case Protocol.FINAL_EXIT: {
                int count=Integer.parseInt(p[2]);
                SwingUtilities.invokeLater(() -> {
                    if(roundEnded || finalSession!=null && !finalSession.equals(p[1])) return;
                    finalSession=p[1]; finalProgress=3;
                    mazePanel.setFinalProgress(3,!restoring); mazePanel.setExitReady(count);
                    if(!exitGuidance) {
                        exitGuidance=true; questionId=null; movement.stop();
                        questionPanel.setKind("EXIT"); questionPanel.correctReaction();
                        prompt.setText("The elixir is complete! Stand together on the golden platform before the gate to open the way.");
                        questionPanel.setVisible(true);
                    }
                    questionStatus.setText(count==1 ? "Waiting for your partner..."
                            : "Both players must reach the platform.");
                    cancel.setEnabled(true); playArea.refreshPrompt(); revalidate();
                });
                break;
            }
            case Protocol.WIN: {
                String[] victory = line.split(" ", 3);
                SwingUtilities.invokeLater(() -> {
                    if (won || finalSession != null && !finalSession.equals(victory[1])) return;
                    won = true;
                    roundEnded = true;
                    movement.setEnabled(false);
                    playArea.endRound();
                    questionPanel.setKind("EXIT");
                    questionPanel.cancel.setVisible(false);
                    finalSession = victory[1];
                    finalProgress = 3;
                    questionId = null;
                    mazePanel.setFinalProgress(3, !restoring);
                    mazePanel.openFinalGate(!restoring);
                    prompt.setText("The way is opening... Watch the golden gate!");
                    questionStatus.setText("Stay together. Your new adventure awaits.");
                    answer.setEnabled(false);
                    submit.setEnabled(false);
                    cancel.setEnabled(false);
                    movement.stop();
                    questionPanel.setVisible(true);
                    notifications.addMessage("[game] The golden gate is opening...");
                    if(restoring) celebrateFinale();
                    else { victoryWelcome.setRepeats(false); victoryWelcome.restart(); }
                    revalidate();
                });
                break;
            }
            case Protocol.AVATAR: {
                var choice = com.convergence.common.AvatarChoice.parse(line);
                SwingUtilities.invokeLater(() -> mazePanel.setAvatar(choice.route(), choice.avatar()));
                break;
            }
            case Protocol.QUESTION:
                SwingUtilities.invokeLater(() -> {
                    if (roundEnded) return;
                    if (p[1].equals(questionId)) return;
                    questionId = p[1];
                    questionPanel.setKind(p[2]);
                    prompt.setText(p[3]);
                    answer.setText("");
                    questionStatus.setText(p[2].equals("CLUE")
                            ? "One submission consumes this clue, even if wrong. Cancel to leave it."
                            : p[2].equals("GATE") ? "Choose Place Keys, or Cancel to keep exploring."
                            : "Answer here, or cancel and press E later.");
                    movement.stop();
                    questionPanel.setVisible(true);
                    playArea.refreshPrompt();
                    revalidate();
                    if (p[2].equals("GATE")) submit.requestFocusInWindow();
                    else answer.requestFocusInWindow();
                });
                break;
            case Protocol.QUESTION_HINT_AVAILABLE: {
                SwingUtilities.invokeLater(() -> {
                    if (!won && p[1].equals(questionId)) {
                        questionPanel.setHintAvailable(p[2].equals("1"));
                    }
                });
                break;
            }
            case Protocol.QUESTION_HINT: {
                String[] guidance = line.split(" ", 3);
                if (guidance.length != 3) break;
                SwingUtilities.invokeLater(() -> {
                    if (!won && guidance[1].equals(questionId) && questionPanel.isVisible()) {
                        questionPanel.showHint(guidance[2]);
                        answer.requestFocusInWindow();
                    }
                });
                break;
            }
            case Protocol.INTERACTION:
                SwingUtilities.invokeLater(() -> {
                    boolean current = p[1].equals(questionId) || p[1].equals("-");
                    if (p[2].equals("EXIT_READY")) {
                        exitGuidance=false; // The following authoritative FINAL_EXIT reopens the guide on E.
                    }
                    if (p[2].equals("RETRY") && current) {
                        questionStatus.setText(p[3]);
                        questionPanel.retryReaction();
                        answer.selectAll();
                        answer.requestFocusInWindow();
                    } else if (current && (p[2].equals("FINAL_ADVANCED")
                            || p[2].equals("FINAL_COMPLETE"))) {
                        questionPanel.correctReaction();
                    } else if ((p[2].equals("UNAVAILABLE") || p[2].equals("INVALID")
                            || p[2].equals("NOT_READY")) && current) {
                        questionStatus.setText(p[3]);
                    } else if (current && (p[2].equals("CANCELLED") || p[2].equals("STALE")
                            || p[2].equals("COLLECTED") || p[2].equals("CLUE_SUBMITTED")
                            || p[2].equals("GATE_OPENED"))) {
                        if (questionId != null && (p[2].equals("COLLECTED")
                                || p[2].equals("CLUE_SUBMITTED") || p[2].equals("GATE_OPENED"))) {
                            questionId = null;
                            questionStatus.setText(p[3]);
                            questionPanel.finishReaction(p[2].equals("CLUE_SUBMITTED"),
                                    this::closeQuestion);
                        } else if (questionId != null) closeQuestion();
                    }
                    if (!p[2].equals("CANCELLED") || !p[1].equals("-")) {
                        notifications.addMessage("[game] " + p[3]);
                    }
                });
                break;
            case Protocol.HINT:
                String hint = line.substring(Protocol.HINT.length() + 1);
                SwingUtilities.invokeLater(() -> {
                    // Each choice has one immutable direction per round; recovery repeats its text.

                    if (displayedHints.add(hint)) notifications.addMessage("[hint] " + hint);
                });
                break;
            case Protocol.KEY_FOUND:
            case Protocol.GATE_OPEN:
                SwingUtilities.invokeLater(() -> {
                    if (p[0].equals(Protocol.KEY_FOUND)) {
                        mazePanel.keyCollected(Integer.parseInt(p[1]), Integer.parseInt(p[2]));
                        playArea.refreshPrompt();
                    } else if (!restoring) {
                        mazePanel.gateOpened(Integer.parseInt(p[2]));
                    }
                    notifications.addMessage("[game] "
                            + (p[0].equals(Protocol.KEY_FOUND) ? "Collected key " : "Opened gate ")
                            + p[2] + ".");
                });
                break;
            case Protocol.WELCOME: {
                myId = Integer.parseInt(p[1]);
                int team = Integer.parseInt(p[2]);
                SwingUtilities.invokeLater(() -> {
                    mazePanel.setTeam(team);
                    movement.setEnabled(playing && !roundEnded);
                    network.send(Protocol.STEP + " STOP");
                    notifications.addMessage("[connection] Connected as Route "
                            + (team == 0 ? "A" : "B") + ".");

                });
                break;
            }
            case Protocol.VIEW: {
                // VIEW myRow myCol rows
                int r = Integer.parseInt(p[1]);
                int c = Integer.parseInt(p[2]);
                String data = p[3];
                SwingUtilities.invokeLater(() -> {
                    if (roundEnded) return;
                    mazePanel.setView(r, c, data);
                    playArea.refreshPrompt();
                });
                break;
            }
            case Protocol.MOTION: {
                String[] motion = line.split(" ");
                if (motion.length != 9) break;
                SwingUtilities.invokeLater(() -> {
                    if (roundEnded) return;
                    int id = Integer.parseInt(motion[1]);
                    mazePanel.setMotion(id == myId, id, Integer.parseInt(motion[2]),
                            Integer.parseInt(motion[3]), Integer.parseInt(motion[4]),
                            Integer.parseInt(motion[5]), PlayerFacing.valueOf(motion[6]),
                            Long.parseLong(motion[7]), motion[8]);
                });
                break;
            }
            case Protocol.POS: {
                int id = Integer.parseInt(p[1]);
                int r = Integer.parseInt(p[2]);
                int c = Integer.parseInt(p[3]);
                if (id != myId) {
                    SwingUtilities.invokeLater(() -> mazePanel.setTeammate(id, r, c));
                }
                break;
            }
            case Protocol.HIDE_PLAYERS:
                SwingUtilities.invokeLater(mazePanel::beginPlayerRefresh);
                break;
            case Protocol.TIME: {
                String text = "Time: " + formatTime(Integer.parseInt(p[1]));
                SwingUtilities.invokeLater(() -> timeLabel.setText(text));
                break;
            }
            case Protocol.TRAP: {
                int id = Integer.parseInt(p[1]);
                String text = id == myId
                        ? "[game] You stepped on a trap! Back to the choice block. -1:00"
                        : "[game] The other player stepped on a trap and went back to the choice block. -1:00";
                SwingUtilities.invokeLater(() -> {
                    if (id == myId) mazePanel.stopMotion();
                    notifications.addMessage(text);
                });
                break;
            }
            case Protocol.CHAT: {
                String text = line.substring(Protocol.CHAT.length() + 1);
                SwingUtilities.invokeLater(() -> chatPanel.addMessage(text));
                break;
            }
            case Protocol.LOSE:
                SwingUtilities.invokeLater(() -> {
                    roundEnded = true;
                    movement.setEnabled(false);
                    closeQuestion();
                    mazePanel.stopMotion();
                    playArea.endRound();
                    notifications.addMessage("[game] Time is up. Both players lose.");
                });
                break;
            case Protocol.FULL:
                SwingUtilities.invokeLater(() -> notifications.addMessage("Game is full (2 players)."));
                break;
            default:

                // Round reset messages await lifecycle integration.

                break;
        }
    }
}
