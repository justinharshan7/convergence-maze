package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import javax.swing.SwingUtilities;
import java.util.HashSet;
import java.util.Set;
import static org.junit.Assert.*;

public class PlayerFacingTest {
    @Test public void stepsTurnButTeleportsAndRepeatedPositionsKeepFacing() {
        assertEquals(PlayerFacing.UP, PlayerFacing.afterStep(PlayerFacing.DOWN, -1, 0));
        assertEquals(PlayerFacing.DOWN, PlayerFacing.afterStep(PlayerFacing.UP, 1, 0));
        assertEquals(PlayerFacing.LEFT, PlayerFacing.afterStep(PlayerFacing.DOWN, 0, -1));
        assertEquals(PlayerFacing.RIGHT, PlayerFacing.afterStep(PlayerFacing.DOWN, 0, 1));
        assertEquals(PlayerFacing.LEFT, PlayerFacing.afterStep(PlayerFacing.LEFT, 0, 0));
        assertEquals(PlayerFacing.LEFT, PlayerFacing.afterStep(PlayerFacing.LEFT, 8, 3));
    }

    @Test public void localFacingSurvivesUnchangedViewsAndHiddenMatesForgetPose() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            MazePanel panel = new MazePanel();
            panel.setView(2, 2, "...../...../...../...../.....");
            panel.face(PlayerFacing.RIGHT);
            panel.setView(2, 2, "...../...../...../...../.....");
            assertEquals(PlayerFacing.RIGHT, panel.facing());
            panel.setTeammate(2, 2, 3);
            panel.setTeammate(2, 1, 3);
            assertEquals(PlayerFacing.UP, panel.teammateFacing(2));
            panel.setTeammate(2, 9, 9);
            assertEquals(PlayerFacing.UP, panel.teammateFacing(2));
            panel.clearPlayers();
            panel.setTeammate(2, 9, 9);
            assertEquals(PlayerFacing.DOWN, panel.teammateFacing(2));
        });
    }

    @Test public void bothPlayersHaveFourDistinctCachedTransparentAssets() {
        for (int team = 0; team < 2; team++) {
            Set<PlayerAssets.Sprite> poses = new HashSet<>();
            for (PlayerFacing direction : PlayerFacing.values()) {
                var sprite = PlayerAssets.forTeam(team, direction);
                assertSame(sprite, PlayerAssets.forTeam(team, direction));
                assertTrue(sprite.width() > 0 && sprite.height() > 0);
                assertTrue(sprite.image().getColorModel().hasAlpha());
                poses.add(sprite);
            }
            assertEquals(4, poses.size());
        }
    }
}
