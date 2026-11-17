package com.convergence.client.ui;

import com.convergence.client.networking.*;

import com.convergence.common.AvatarChoice;
import org.junit.Test;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import static org.junit.Assert.*;

public class AvatarSelectionTest {
    @Test public void menuButtonsSelectEachAvatarWithAccessibleState() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            MainMenuScreen menu = new MainMenuScreen(() -> {}, () -> {});
            AvatarSelectionPanel panel = menu.avatars;
            JPanel gallery = (JPanel) panel.getComponent(0);
            for (int n = 0; n < 3; n++) {
                JToggleButton button = (JToggleButton) gallery.getComponent(n);
                button.doClick(); assertEquals(n, menu.selectedAvatar());
                assertTrue(button.isSelected());
                assertTrue(button.getAccessibleContext().getAccessibleName().contains(AvatarChoice.name(n)));
                for (int other = 0; other < 3; other++) {
                    assertEquals(n == other, ((JToggleButton) gallery.getComponent(other)).isSelected());
                }
            }
        });
    }

    @Test public void sharedAvatarFramesChangeAppearanceWithoutChangingRouteAndSurviveReset() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            MazePanel maze = new MazePanel(); maze.setTeam(0); maze.setAvatar(0, 2);
            maze.setAvatar(1, 0); maze.resetRound();
            assertEquals(2, maze.avatarForRoute(0)); assertEquals(0, maze.avatarForRoute(1));
            for (int avatar = 0; avatar < 3; avatar++) for (PlayerFacing facing : PlayerFacing.values()) {
                BufferedImage image = new BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB);
                var g = image.createGraphics();
                PlayerSpriteRenderer.paint(g, avatar, 0, 0, 100, 0, facing, -1);
                PlayerSpriteRenderer.paint(g, avatar, 0, 0, 100, 0, facing, 1); g.dispose();
                assertTrue(PlayerAssets.forAvatar(avatar, facing).image().getColorModel().hasAlpha());
            }
            assertTrue(MenuAssets.PORTRAITS[2].getHeight() > MenuAssets.PORTRAITS[2].getWidth());
        });
    }

    @Test public void gamePanelAppliesTheServerAvatarFrame() throws Exception {
        GamePanel[] game = new GamePanel[1];
        SwingUtilities.invokeAndWait(() -> game[0] = new GamePanel("A", new MenuUiTest.RecordingClient()));
        game[0].receive("AVATAR 1 0 2");
        SwingUtilities.invokeAndWait(() -> {});
        SwingUtilities.invokeAndWait(() -> {
            MazePanel maze = findMaze(game[0]); assertNotNull(maze);
            assertEquals(2, maze.avatarForRoute(0)); game[0].stop();
        });
    }
    private MazePanel findMaze(Container root) {
        for (Component child : root.getComponents()) {
            if (child instanceof MazePanel maze) return maze;
            if (child instanceof Container container) {
                MazePanel found = findMaze(container); if (found != null) return found;
            }
        }
        return null;
    }

    @Test public void invalidWireIdentitiesCannotIndexSpriteArrays() {
        assertEquals(new AvatarChoice(2, 1, 2), AvatarChoice.parse("AVATAR 2 1 2"));
        for (String line : new String[]{"AVATAR 0 0 0", "AVATAR 1 2 0", "AVATAR 1 0 3", "AVATAR x 0 0"}) {
            try { AvatarChoice.parse(line); fail("Rejected: " + line); }
            catch (IllegalArgumentException expected) { }
        }
    }
}
