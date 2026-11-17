package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.common.GameConfig;
import com.convergence.common.Protocol;
import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.event.*;
import java.util.LinkedHashMap;
import java.util.function.Consumer;

/** Held keys produce bounded small-step requests; typing or losing focus stops input immediately. */
final class MovementInput extends KeyAdapter {
    private final LinkedHashMap<Integer, String> held = new LinkedHashMap<>();
    private final Consumer<String> send;
    private final Consumer<PlayerFacing> face;
    private final Timer timer;
    private boolean enabled;

    MovementInput(JComponent surface, Consumer<String> send, Consumer<PlayerFacing> face) {
        this.send = send; this.face = face;
        timer = new Timer(GameConfig.WALK_INTERVAL_MS, event -> publish());
        surface.addKeyListener(this);
        surface.addFocusListener(new FocusAdapter() {
            @Override public void focusLost(FocusEvent event) { stop(); }
        });
        surface.addHierarchyListener(event -> {
            if (!surface.isShowing()) stop();
        });
    }

    void setEnabled(boolean value) { enabled = value; if (!value) stop(); }

    @Override public void keyPressed(KeyEvent event) {
        String direction = switch (event.getKeyCode()) {
            case KeyEvent.VK_W, KeyEvent.VK_UP -> "UP";
            case KeyEvent.VK_S, KeyEvent.VK_DOWN -> "DOWN";
            case KeyEvent.VK_A, KeyEvent.VK_LEFT -> "LEFT";
            case KeyEvent.VK_D, KeyEvent.VK_RIGHT -> "RIGHT";
            default -> null;
        };
        if (!enabled || direction == null || held.containsKey(event.getKeyCode())) return;
        held.put(event.getKeyCode(), direction);
        publish();
        timer.start();
    }

    @Override public void keyReleased(KeyEvent event) {
        if (held.remove(event.getKeyCode()) == null) return;
        if (held.isEmpty()) stop();
        else publish();
    }

    private void publish() {
        if (!enabled || held.isEmpty()) { stop(); return; }
        String direction = null;
        for (String next : held.values()) direction = next;
        face.accept(PlayerFacing.valueOf(direction));
        send.accept(Protocol.STEP + " " + direction);
    }

    void stop() {
        boolean moving = !held.isEmpty() || timer.isRunning();
        held.clear(); timer.stop();
        if (moving) send.accept(Protocol.STEP + " STOP");
    }
}
