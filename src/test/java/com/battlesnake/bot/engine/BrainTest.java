package com.battlesnake.bot.engine;

import com.battlesnake.bot.model.Move;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.battlesnake.bot.engine.TestStates.gs;
import static com.battlesnake.bot.engine.TestStates.sn;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class BrainTest {

    private final Brain brain = new Brain();

    @Test
    void prefersOpenSpaceOverACorridor() {
        // Vertical wall (our own body) at x=1, head at the bottom (1,0).
        // LEFT -> the thin x=0 strip (~10 cells); RIGHT -> the wide open right side (~99 cells).
        Sim sim = Sim.fromGameState(gs(11, 11, 1, 14, 25, List.of(), List.of(), "A",
                sn("A", 100, 1, 0, 1, 1, 1, 2, 1, 3, 1, 4, 1, 5, 1, 6, 1, 7, 1, 8, 1, 9, 1, 10)));
        assertEquals(Move.RIGHT, brain.reflexMove(sim));
    }

    @Test
    void avoidsLosingHeadToHead_whenSaferMoveExists() {
        // Longer opponent head at (7,5) makes RIGHT->(6,5) a losing head-to-head risk.
        // DOWN->(5,4) is into our own body. UP/LEFT are safe and open.
        Sim sim = Sim.fromGameState(gs(11, 11, 1, 14, 25, List.of(), List.of(), "A",
                sn("A", 100, 5, 5, 5, 4, 5, 3),
                sn("B", 100, 7, 5, 8, 5, 8, 6, 8, 7)));
        Move m = brain.reflexMove(sim);
        assertNotEquals(Move.RIGHT, m, "should not step beside a longer head");
        assertNotEquals(Move.DOWN, m, "should not move into own body");
    }

    @Test
    void neverWalksIntoAWall() {
        // Cornered at (0,0); only UP and RIGHT are in bounds, RIGHT is our body -> must go UP.
        Sim sim = Sim.fromGameState(gs(11, 11, 1, 14, 25, List.of(), List.of(), "A",
                sn("A", 100, 0, 0, 1, 0, 2, 0)));
        assertEquals(Move.UP, brain.reflexMove(sim));
    }
}
