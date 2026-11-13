package com.convergence.game;

import com.convergence.common.FinaleLayout;
import com.convergence.net.server.recovery.RecoveryBatch;
import org.junit.Test;
import static org.junit.Assert.*;

public class FinalExitTest {
    private GameState complete() throws Exception {
        GameState state=new GameState();state.addPlayer("A");state.addPlayer("B");
        state.prepareDevelopmentFinale();
        var question=state.interact(1);
        for(int n=0;n<3;n++) question=state.answer(1,question.finale().token(),FinalPuzzleTest.solution(question.finale().prompt()));
        return state;
    }
    @Test public void gatePlatformIsSeparateFromTheQuestionCircleAndFence() {
        double bottom=6+FinaleLayout.EXIT_CENTRE_Y+FinaleLayout.EXIT_HALF_HEIGHT;
        double questionTop=6+com.convergence.common.FinaleCircle.CENTRE_Y
                -com.convergence.common.FinaleCircle.RADIUS_Y;
        assertTrue("Visible walking gap before the question circle",questionTop-bottom>.4);
        for(double x=22.7;x<=24.3;x+=.1) for(double y=5.1;y<=5.6;y+=.05) {
            if(FinaleLayout.onExit(6,23,x,y)) {
                assertFalse(com.convergence.common.FinaleCircle.contains(6,23,x,y));
                assertFalse(FinaleLayout.blocksFence(6,23,x,y,.16));
            }
        }
        assertTrue(FinaleLayout.onExit(6,23,23.14,5.3));
        assertTrue(FinaleLayout.onExit(6,23,23.86,5.3));
    }
    @Test public void thirdAnswerArmsTheSealWithoutWinningOrBlockingMovement() throws Exception {
        GameState state=complete();
        assertTrue(state.elixirComplete());assertFalse(state.isWon());
        assertFalse(state.activateFinalGate());assertEquals(0,state.finalExitCount());
        assertEquals("EXIT_READY",state.interact(1).status());
        assertEquals("FINISHED",state.answer(1,"stale:question","anything").status());
        assertTrue(state.move(1,"LEFT"));
    }
    @Test public void bothConnectedFootPositionsMustArriveAndWinOnlyOnce() throws Exception {
        GameState state=complete();
        Player a=state.getPlayer(1),b=state.getPlayer(2);
        a.row=5;a.col=23;
        assertEquals(1,state.finalExitCount());assertFalse(state.activateFinalGate());
        b.row=5;b.col=23;b.offsetY=400;
        assertFalse(state.activateFinalGate());
        b.offsetY=0;state.setConnected(2,false);
        assertFalse(state.activateFinalGate());
        state.setConnected(2,true);
        assertTrue(state.activateFinalGate());assertTrue(state.isWon());
        assertFalse(state.activateFinalGate());assertNull(state.step(1,"UP",1));
    }
    @Test public void recoveryRestoresArmedSealInsteadOfPrematureVictory() throws Exception {
        GameState state=complete();
        var lines=RecoveryBatch.linesFor(state,1,900);
        assertTrue(lines.stream().anyMatch(l->l.startsWith("FINAL_EXIT ")));
        assertFalse(lines.stream().anyMatch(l->l.startsWith("WIN ")||l.startsWith("FINAL_PUZZLE ")));
        Player a=state.getPlayer(1),b=state.getPlayer(2);a.row=5;a.col=23;b.row=5;b.col=23;
        state.activateFinalGate();
        assertTrue(RecoveryBatch.linesFor(state,1,900).stream().anyMatch(l->l.startsWith("WIN ")));
    }
    @Test public void matchingFenceArcsBlockCrossingWhileBothEntrancesRemainOpen() {
        assertTrue(FinaleLayout.blocksFence(6,23,23.5,6.8-.8125,.16));
        assertTrue(FinaleLayout.blocksFence(6,23,23.5,6.8+.8125,.16));
        assertFalse(FinaleLayout.blocksFence(6,23,23.5-1.25,6.8,.16));
        assertFalse(FinaleLayout.blocksFence(6,23,23.5+1.25,6.8,.16));
        assertTrue(FinaleLayout.crossesFence(6,23,23.5,6.5,23.5,5.5));
        assertFalse(FinaleLayout.crossesFence(6,23,21.5,6.5,23.5,6.5));
    }
    @Test public void serverRequiresTheSideEntranceAndAllowsApproachToGate() throws Exception {
        GameState state=complete();
        assertFalse(state.move(1,"UP"));
        for(String step:new String[]{"LEFT","LEFT","UP","RIGHT","RIGHT"}) assertTrue(step,state.move(1,step));
        assertEquals(1,state.finalExitCount());
    }
}
