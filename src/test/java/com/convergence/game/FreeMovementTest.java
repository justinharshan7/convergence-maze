package com.convergence.game;

import com.convergence.common.GameConfig;
import org.junit.Test;
import static org.junit.Assert.*;

public class FreeMovementTest {
    private long time = 1_000_000_000L;
    private GameState.Step step(GameState state, Player player, String direction) {
        time += 50_000_000L;
        return state.step(player.id, direction, time);
    }

    @Test public void smallStepsUsePathWidthWithoutEnteringGrassAndAreRateLimited() {
        GameState state = new GameState(); Player p = state.addPlayer("A");
        p.row = 3; p.col = 3;
        assertTrue(step(state, p, "LEFT").moved());
        assertEquals(3, p.row); assertEquals(3, p.col);
        assertEquals(-GameConfig.WALK_STEP_UNITS, p.offsetX);
        int before = p.offsetX;
        for (int i = 0; i < 100; i++) assertNull(state.step(p.id, "LEFT", time));
        assertEquals(before, p.offsetX);
        for (int i = 0; i < 20; i++) step(state, p, "LEFT");
        assertEquals(3, p.col);
        assertTrue(p.offsetX <= -160 && p.offsetX >= -340);
        var position = state.motionFor(p.id);
        assertNull(state.step(p.id, "DIAGONAL", time + 100_000_000L));
        assertEquals(position, state.motionFor(p.id));
        state.setConnected(p.id, false);
        assertNull(step(state, p, "RIGHT"));
    }

    @Test public void checkpointSnapsAndLocksUntilBothClueRequirementsAreMet() {
        GameState state = new GameState();
        Player a = state.addPlayer("A"), b = state.addPlayer("B");
        a.row = 3; a.col = 3;
        boolean snapped = false;
        for (int i = 0; i < 8; i++) snapped |= step(state, a, "DOWN").snapped();
        assertTrue(snapped); assertEquals(4, a.row); assertEquals(0, a.offsetY);
        var question = state.interact(a.id);
        for (int i = 0; i < 8; i++) assertFalse(step(state, a, "RIGHT").moved());
        assertEquals(question, state.interact(a.id));
        state.answer(a.id, question.id(), "wrong");
        assertFalse(step(state, a, "RIGHT").moved());
        var clue = Maze.load().object(1, TileType.CLUE, 1);
        b.row = clue.row(); b.col = clue.col();
        var other = state.interact(b.id); state.answer(b.id, other.id(), "wrong");
        assertTrue(step(state, a, "RIGHT").moved());
        assertEquals(GameConfig.WALK_STEP_UNITS, a.offsetX);
    }

    @Test public void questionsRemainActiveInsideTheirAreaButInvalidateAfterLeaving() {
        GameState state = new GameState(); Player p = state.addPlayer("A");
        p.row = 3; p.col = 3;
        var question = state.interact(p.id);
        step(state, p, "UP");
        assertEquals(question, state.interact(p.id));
        for (int i = 0; i < 7; i++) step(state, p, "UP");
        assertEquals(2, p.row);
        assertEquals("STALE", state.answer(p.id, question.id(), "wrong").status());
    }

    @Test public void closedGatesBlockTheFootCircleAndOpeningUsesTheSameKeyRules() throws Exception {
        GameState state = new GameState(); Player p = state.addPlayer("A");
        Maze maze = Maze.load(); var gate = maze.object(0, TileType.GATE, 1);
        int[][] dirs = {{0,-1},{0,1},{-1,0},{1,0}};
        int dr = 0, dc = 0;
        for (int[] d : dirs) if (maze.permits(0, gate.row()+d[0], gate.col()+d[1])
                && maze.tile(gate.row()+d[0], gate.col()+d[1]) != TileType.GATE) {
            dr=d[0]; dc=d[1]; break;
        }
        assertTrue(dr != 0 || dc != 0);
        String direction = dr == 1 ? "UP" : dr == -1 ? "DOWN" : dc == 1 ? "LEFT" : "RIGHT";
        p.row = gate.row()+dr; p.col = gate.col()+dc;
        int row=p.row, col=p.col;
        for(int i=0;i<20;i++) step(state,p,direction);
        assertEquals(row,p.row); assertEquals(col,p.col);
        for(int n=1;n<=3;n++) {
            var key=maze.object(0,TileType.KEY,n);
            p.row=key.row();p.col=key.col();p.offsetX=0;p.offsetY=0;
            var question=state.interact(p.id);
            state.answer(p.id,question.id(),KeyProgressTest.solution(question.text()));
        }
        KeyProgressTest.openGate(state, maze, p, 1);
        p.row=row;p.col=col;p.offsetX=0;p.offsetY=0;
        for(int i=0;i<7;i++) step(state,p,direction);
        assertEquals(gate.row(),p.row);assertEquals(gate.col(),p.col);
        state.restart();
        assertEquals(0,p.offsetX);assertEquals(0,p.offsetY);
    }

    @Test public void visibleMotionSnapshotsCannotFetchLaterPrivateCoordinates() {
        GameState state=new GameState();Player a=state.addPlayer("A"),b=state.addPlayer("B");
        a.row=6;a.col=23;b.row=6;b.col=24;
        var visible=state.visibleMotionsFor(a.id);
        assertEquals(1,visible.size());
        b.row=2;b.col=43;b.offsetX=80;
        assertTrue(state.visibleMotionsFor(a.id).isEmpty());
        assertEquals(6,visible.get(0).row());assertEquals(24,visible.get(0).col());
        assertEquals(0,visible.get(0).offsetX());
    }

    @Test public void fasterStepsClampExactlyAtAWallAndStopDoesNotTeleport() {
        GameState state=new GameState();Player p=state.addPlayer("A");p.row=3;p.col=3;
        assertTrue(step(state,p,"STOP").snapped());
        for(int i=0;i<10;i++) step(state,p,"LEFT");
        assertEquals(-GameConfig.POSITION_UNITS/2+GameConfig.PLAYER_RADIUS_UNITS,p.offsetX);
        var stop=step(state,p,"STOP");
        assertFalse(stop.snapped());assertFalse(stop.moved());
        assertEquals(p.offsetX,stop.motion().offsetX());
    }
}
