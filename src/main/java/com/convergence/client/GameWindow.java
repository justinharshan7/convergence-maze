package com.convergence.client;

import com.convergence.common.Protocol;

import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.JButton;
import javax.swing.JTextField;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;

/**
 * OWNER: Member 1. The player window: 5 x 5 view, chat, timer.
 * Already working: movement, chat, time display, traps, key questions and server-filtered views.
 * TODO (Member 1): key counter, final puzzle, win/lose screens and round reset UI.
 */
public class GameWindow extends JFrame {
    private final MazePanel mazePanel = new MazePanel();
    private final NetworkClient network = new NetworkClient();
    private final JLabel timeLabel = new JLabel("Time: -");
    private final ChatPanel chatPanel;
    private final String playerName;
    private volatile int myId = -1;
    private final JPanel questionPanel = new JPanel(new BorderLayout());
    private final JTextArea prompt = new JTextArea(3, 30);
    private final JTextField answer = new JTextField();
    private final JLabel questionStatus = new JLabel();
    private String questionId;

    public GameWindow(String host, String name) throws Exception {
        super("Convergence Maze - " + name);
        playerName = name;

        chatPanel = new ChatPanel(
                text -> network.send(Protocol.CHAT + " " + text),
                () -> mazePanel.requestFocusInWindow());

        JPanel top = new JPanel();
        top.add(timeLabel);

        setLayout(new BorderLayout());
        add(top, BorderLayout.NORTH);
        add(mazePanel, BorderLayout.CENTER);
        add(chatPanel, BorderLayout.EAST);
        prompt.setEditable(false);
        prompt.setLineWrap(true);
        prompt.setWrapStyleWord(true);
        questionPanel.add(prompt, BorderLayout.NORTH);
        JPanel controls = new JPanel(new BorderLayout());
        controls.add(answer, BorderLayout.CENTER);
        JButton submit = new JButton("Answer");
        JButton cancel = new JButton("Cancel");
        JPanel buttons = new JPanel();
        buttons.add(submit); buttons.add(cancel);
        controls.add(buttons, BorderLayout.EAST);
        questionPanel.add(controls, BorderLayout.CENTER);
        questionPanel.add(questionStatus, BorderLayout.SOUTH);
        add(questionPanel, BorderLayout.SOUTH);
        questionPanel.setVisible(false);
        Runnable submitAnswer = () -> {
            if (questionId != null) network.send(Protocol.ANSWER + " " + questionId + " " + answer.getText());
        };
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
                switch (e.getKeyCode()) {
                    case KeyEvent.VK_UP:
                    case KeyEvent.VK_W:
                        network.send(Protocol.MOVE + " UP");
                        break;
                    case KeyEvent.VK_DOWN:
                    case KeyEvent.VK_S:
                        network.send(Protocol.MOVE + " DOWN");
                        break;
                    case KeyEvent.VK_LEFT:
                    case KeyEvent.VK_A:
                        network.send(Protocol.MOVE + " LEFT");
                        break;
                    case KeyEvent.VK_RIGHT:
                    case KeyEvent.VK_D:
                        network.send(Protocol.MOVE + " RIGHT");
                        break;
                    case KeyEvent.VK_E:
                        network.send(Protocol.INTERACT);
                        break;
                    default:
                        break;
                }
            }
        });

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        pack();
        setLocationRelativeTo(null);
        setVisible(true);
        mazePanel.requestFocusInWindow();

        network.connect(host, this::onMessage);
        network.send(Protocol.JOIN + " " + name);
    }

    private static String formatTime(int seconds) {
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }

    private void closeQuestion() {
        questionId = null;
        questionPanel.setVisible(false);
        revalidate();
        mazePanel.requestFocusInWindow();
    }

    /** Called from the network thread, so UI changes go through invokeLater. */
    private void onMessage(String line) {
        String[] p = line.split(" ", 4);
        switch (p[0]) {
            case Protocol.QUESTION:
                SwingUtilities.invokeLater(() -> {
                    if (p[1].equals(questionId)) return;
                    questionId = p[1];
                    prompt.setText(p[3]);
                    answer.setText("");
                    questionStatus.setText(p[2].equals("CLUE")
                            ? "One submission consumes this clue, even if wrong. Cancel to leave it."
                            : "Answer here, or cancel and press E later.");
                    questionPanel.setVisible(true);
                    revalidate();
                    answer.requestFocusInWindow();
                });
                break;
            case Protocol.INTERACTION:
                SwingUtilities.invokeLater(() -> {
                    boolean current = p[1].equals(questionId) || p[1].equals("-");
                    if (p[2].equals("RETRY") && current) {
                        questionStatus.setText(p[3]);
                        answer.selectAll();
                        answer.requestFocusInWindow();
                    } else if ((p[2].equals("UNAVAILABLE") || p[2].equals("INVALID")) && current) {
                        questionStatus.setText(p[3]);
                    } else if (current && (p[2].equals("CANCELLED") || p[2].equals("STALE")
                            || p[2].equals("COLLECTED") || p[2].equals("CLUE_CORRECT")
                            || p[2].equals("CLUE_WRONG"))) {
                        if (questionId != null) closeQuestion();
                    }
                    if (!p[2].equals("CANCELLED") || !p[1].equals("-")) chatPanel.addMessage("[game] " + p[3]);
                });
                break;
            case Protocol.HINT:
                String hint = line.substring(Protocol.HINT.length() + 1);
                SwingUtilities.invokeLater(() -> chatPanel.addMessage("[hint] " + hint));
                break;
            case Protocol.KEY_FOUND:
            case Protocol.GATE_OPEN:
                SwingUtilities.invokeLater(() -> chatPanel.addMessage("[game] " +
                        (p[0].equals(Protocol.KEY_FOUND) ? "Collected key " : "Opened gate ") + p[2] + "."));
                break;
            case Protocol.WELCOME: {
                myId = Integer.parseInt(p[1]);
                int team = Integer.parseInt(p[2]);
                SwingUtilities.invokeLater(() -> {
                    mazePanel.setTeam(team);
                    setTitle("Convergence Maze - " + playerName + " (Route " + (team == 0 ? "A" : "B") + ")");
                });
                break;
            }
            case Protocol.VIEW: {
                // VIEW myRow myCol rows
                int r = Integer.parseInt(p[1]);
                int c = Integer.parseInt(p[2]);
                String data = p[3];
                SwingUtilities.invokeLater(() -> mazePanel.setView(r, c, data));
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
                SwingUtilities.invokeLater(mazePanel::clearPlayers);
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
                SwingUtilities.invokeLater(() -> chatPanel.addMessage(text));
                break;
            }
            case Protocol.CHAT: {
                String text = line.substring(Protocol.CHAT.length() + 1);
                SwingUtilities.invokeLater(() -> chatPanel.addMessage(text));
                break;
            }
            case Protocol.FULL:
                SwingUtilities.invokeLater(() -> chatPanel.addMessage("Game is full (2 players)."));
                break;
            default:

                // Final puzzle and round outcome/reset messages remain unfinished.

                break;
        }
    }
}
