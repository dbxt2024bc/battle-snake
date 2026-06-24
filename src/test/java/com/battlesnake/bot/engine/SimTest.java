package com.battlesnake.bot.engine;

import com.battlesnake.bot.model.Board;
import com.battlesnake.bot.model.Coord;
import com.battlesnake.bot.model.Game;
import com.battlesnake.bot.model.GameState;
import com.battlesnake.bot.model.Move;
import com.battlesnake.bot.model.RoyaleSettings;
import com.battlesnake.bot.model.Ruleset;
import com.battlesnake.bot.model.Settings;
import com.battlesnake.bot.model.Snake;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Validates the turn simulator against the engine's resolution order and the
 * well-known "snake-killing" gotchas (tail vacation, side-by-side swap,
 * head-to-head by length, hazard-skip-on-food).
 */
class SimTest {

    // ---- builders -----------------------------------------------------------

    private static Coord c(int x, int y) {
        return new Coord(x, y);
    }

    /** body coords are head-first, given as flat x,y pairs. */
    private static Snake sn(String id, int health, int... xy) {
        List<Coord> body = new ArrayList<>();
        for (int i = 0; i < xy.length; i += 2) {
            body.add(c(xy[i], xy[i + 1]));
        }
        return new Snake(id, id, health, body, body.get(0), body.size(), "0", "");
    }

    private static GameState gs(int w, int h, int turn, int hazardDmg, int shrinkN,
                                List<Coord> food, List<Coord> hazards, String youId, Snake... snakes) {
        Settings settings = new Settings(15, 1, hazardDmg, new RoyaleSettings(shrinkN));
        Ruleset rs = new Ruleset("royale", "v1", settings);
        Game game = new Game("g", rs, "royale", 500);
        Snake you = null;
        for (Snake s : snakes) {
            if (s.id().equals(youId)) you = s;
        }
        Board board = new Board(h, w, food, hazards, List.of(snakes));
        return new GameState(game, turn, board, you);
    }

    private static void step(Sim sim, Map<String, Move> moves) {
        Move[] arr = new Move[sim.snakes.length];
        for (int i = 0; i < arr.length; i++) {
            arr[i] = moves.getOrDefault(sim.snakes[i].id, Move.UP);
        }
        sim.applyMoves(arr);
    }

    private static SimSnake find(Sim sim, String id) {
        for (SimSnake s : sim.snakes) {
            if (s.id.equals(id)) return s;
        }
        throw new AssertionError("no snake " + id);
    }

    // ---- tests --------------------------------------------------------------

    @Test
    void basicMove_addsHead_removesTail_decrementsHealth() {
        Sim sim = Sim.fromGameState(gs(11, 11, 1, 14, 25, List.of(), List.of(), "A",
                sn("A", 100, 5, 5, 5, 4, 5, 3)));
        step(sim, Map.of("A", Move.UP));

        SimSnake a = find(sim, "A");
        assertTrue(a.alive);
        assertEquals(99, a.health);
        assertEquals(3, a.count);
        assertEquals(sim.pack(5, 6), a.headCell());
        assertEquals(sim.pack(5, 4), a.tailCell()); // old tail (5,3) vacated
        assertEquals(2, sim.turn);
    }

    @Test
    void wallCollision_eliminates() {
        Sim sim = Sim.fromGameState(gs(11, 11, 1, 14, 25, List.of(), List.of(), "A",
                sn("A", 100, 0, 5, 1, 5, 2, 5)));
        step(sim, Map.of("A", Move.LEFT)); // (0,5) -> (-1,5) out of bounds
        assertFalse(find(sim, "A").alive);
    }

    @Test
    void selfCollision_intoMidBody_eliminates() {
        // Head (5,5); moving RIGHT lands on (6,5), a NON-tail own segment.
        Sim sim = Sim.fromGameState(gs(11, 11, 1, 14, 25, List.of(), List.of(), "A",
                sn("A", 100, 5, 5, 5, 6, 6, 6, 6, 5, 7, 5)));
        step(sim, Map.of("A", Move.RIGHT));
        assertFalse(find(sim, "A").alive);
    }

    @Test
    void tailChase_safe_whenTailVacates() {
        // A moves into B's current tail (6,3); B does NOT have a stacked tail, so it vacates.
        Sim sim = Sim.fromGameState(gs(11, 11, 1, 14, 25, List.of(), List.of(), "A",
                sn("A", 100, 5, 3, 4, 3, 3, 3),
                sn("B", 100, 6, 5, 6, 4, 6, 3)));
        step(sim, Map.of("A", Move.RIGHT, "B", Move.UP));
        assertTrue(find(sim, "A").alive, "entering a vacating tail must be safe");
        assertTrue(find(sim, "B").alive);
        assertEquals(sim.pack(6, 3), find(sim, "A").headCell());
    }

    @Test
    void tailChase_unsafe_whenSnakeCarriesStackedTail() {
        // B has a stacked tail at (6,3) (it ate last turn), so (6,3) does NOT vacate.
        Sim sim = Sim.fromGameState(gs(11, 11, 1, 14, 25, List.of(), List.of(), "A",
                sn("A", 100, 5, 3, 4, 3, 3, 3),
                sn("B", 100, 6, 5, 6, 4, 6, 3, 6, 3)));
        step(sim, Map.of("A", Move.RIGHT, "B", Move.UP));
        assertFalse(find(sim, "A").alive, "tail of a snake that just ate stays put");
    }

    @Test
    void headToHead_longerSurvives_shorterDies() {
        // Both move to (5,5). A length 3 beats B length 2.
        Sim sim = Sim.fromGameState(gs(11, 11, 1, 14, 25, List.of(), List.of(), "A",
                sn("A", 100, 4, 5, 3, 5, 2, 5),
                sn("B", 100, 6, 5, 7, 5)));
        step(sim, Map.of("A", Move.RIGHT, "B", Move.LEFT));
        assertTrue(find(sim, "A").alive);
        assertFalse(find(sim, "B").alive);
    }

    @Test
    void headToHead_equalLength_bothDie() {
        Sim sim = Sim.fromGameState(gs(11, 11, 1, 14, 25, List.of(), List.of(), "A",
                sn("A", 100, 4, 5, 3, 5),
                sn("B", 100, 6, 5, 7, 5)));
        step(sim, Map.of("A", Move.RIGHT, "B", Move.LEFT));
        assertFalse(find(sim, "A").alive);
        assertFalse(find(sim, "B").alive);
    }

    @Test
    void sideBySideSwap_isDoubleKO_evenWhenLonger() {
        // A (len 3) and B (len 2) swap cells -> both die by body collision; length doesn't save A.
        Sim sim = Sim.fromGameState(gs(11, 11, 1, 14, 25, List.of(), List.of(), "A",
                sn("A", 100, 5, 5, 4, 5, 3, 5),
                sn("B", 100, 6, 5, 7, 5)));
        step(sim, Map.of("A", Move.RIGHT, "B", Move.LEFT));
        assertFalse(find(sim, "A").alive, "swap is a body collision, not a head-to-head");
        assertFalse(find(sim, "B").alive);
    }

    @Test
    void hazardDamage_stacksWithDecay_15Total() {
        Sim sim = Sim.fromGameState(gs(11, 11, 1, 14, 25, List.of(), List.of(c(5, 6)), "A",
                sn("A", 100, 5, 5, 5, 4, 5, 3)));
        step(sim, Map.of("A", Move.UP)); // ends on hazard (5,6), no food
        SimSnake a = find(sim, "A");
        assertTrue(a.alive);
        assertEquals(85, a.health); // 100 -1 (decay) -14 (hazard)
    }

    @Test
    void foodOnHazard_skipsHazardDamage_andHeals() {
        Sim sim = Sim.fromGameState(gs(11, 11, 1, 14, 25, List.of(c(5, 6)), List.of(c(5, 6)), "A",
                sn("A", 50, 5, 5, 5, 4, 5, 3)));
        step(sim, Map.of("A", Move.UP)); // food sits on the hazard cell
        SimSnake a = find(sim, "A");
        assertTrue(a.alive);
        assertEquals(100, a.health);     // healed, no hazard penalty
        assertEquals(4, a.count);        // grew
        assertFalse(sim.isFood(sim.pack(5, 6))); // food consumed
    }

    @Test
    void eatingFood_healsAndGrows_andRemovesFood() {
        Sim sim = Sim.fromGameState(gs(11, 11, 1, 14, 25, List.of(c(5, 6)), List.of(), "A",
                sn("A", 70, 5, 5, 5, 4, 5, 3)));
        step(sim, Map.of("A", Move.UP));
        SimSnake a = find(sim, "A");
        assertEquals(100, a.health);
        assertEquals(4, a.count);
        assertFalse(sim.isFood(sim.pack(5, 6)));
    }

    @Test
    void starvation_eliminatesAtZeroHealth() {
        Sim sim = Sim.fromGameState(gs(11, 11, 1, 14, 25, List.of(), List.of(), "A",
                sn("A", 1, 5, 5, 5, 4, 5, 3)));
        step(sim, Map.of("A", Move.UP)); // 1 -> 0
        assertFalse(find(sim, "A").alive);
    }

    @Test
    void eatingAtOneHealth_survives_becauseFeedPrecedesElimination() {
        Sim sim = Sim.fromGameState(gs(11, 11, 1, 14, 25, List.of(c(5, 6)), List.of(), "A",
                sn("A", 1, 5, 5, 5, 4, 5, 3)));
        step(sim, Map.of("A", Move.UP)); // 1 -> 0 (decay) then feed -> 100
        SimSnake a = find(sim, "A");
        assertTrue(a.alive);
        assertEquals(100, a.health);
    }

    @Test
    void clone_isIndependentOfOriginal() {
        Sim sim = Sim.fromGameState(gs(11, 11, 1, 14, 25, List.of(), List.of(), "A",
                sn("A", 100, 5, 5, 5, 4, 5, 3)));
        Sim clone = sim.copy();
        step(clone, Map.of("A", Move.UP));
        // original untouched
        assertEquals(1, sim.turn);
        assertEquals(100, find(sim, "A").health);
        assertEquals(sim.pack(5, 5), find(sim, "A").headCell());
        // clone advanced
        assertEquals(2, clone.turn);
        assertEquals(99, find(clone, "A").health);
    }
}
