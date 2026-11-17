package com.convergence.client.ui;

import com.convergence.client.networking.*;
import com.convergence.net.common.LobbyState;
import org.junit.Test;
import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import static org.junit.Assert.*;
public class LobbyAvatarTest {
    @Test public void takenChoiceIsBlockedAndAvailableChoiceUsesExistingCallback() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var sent = new ArrayList<Integer>();
            LobbyScreen lobby = new LobbyScreen(() -> { }, () -> { }, sent::add);
            lobby.update(LobbyState.parse("LOBBY LOBBY CONNECTED CONNECTED A B"), 1);
            lobby.avatar(0, 2); lobby.avatar(1, 1);
            JComboBox<?> picker = find(lobby);
            assertNotNull(picker);
            picker.setSelectedIndex(2); assertTrue(sent.isEmpty());
            assertEquals(1, picker.getSelectedIndex());
            picker.setSelectedIndex(0); assertEquals(java.util.List.of(0), sent);
            lobby.avatar(1, 0);
            lobby.update(LobbyState.parse("LOBBY LOBBY CONNECTED READY A B"), 1);
            assertFalse(picker.isEnabled());
        });
    }
    private JComboBox<?> find(Container parent) {
        for (Component c : parent.getComponents()) {
            if (c instanceof JComboBox<?> box) return box;
            if (c instanceof Container child) { var found = find(child); if (found != null) return found; }
        }
        return null;
    }
}
