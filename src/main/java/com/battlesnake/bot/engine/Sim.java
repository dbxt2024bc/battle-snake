package com.battlesnake.bot.engine;

import com.battlesnake.bot.model.Coord;
import com.battlesnake.bot.model.GameState;
import com.battlesnake.bot.model.Move;
import com.battlesnake.bot.model.Ruleset;
import com.battlesnake.bot.model.Settings;
import com.battlesnake.bot.model.Snake;

import java.util.List;

/**
 * Mutable game state + an exact Royale turn simulator. Cells are packed as
 * {@code x + y*width}. Origin (0,0) is bottom-left (up = +y).
 *
 * <p>The simulator mirrors the engine's per-tick resolution order:
 * <pre>
 *   Movement (add head, remove tail)  ->  Starvation (-1 health)
 *   ->  Hazard damage (-14, skipped if head on food)
 *   ->  Feed (health=100, grow)       ->  Elimination (simultaneous)
 * </pre>
 * Two engine stages are deliberately NOT simulated because they are random and
 * cannot be predicted: spawning new hazards (the shrink picks a random edge) and
 * spawning new food. Hazards are therefore treated as static for the lookahead,
 * and we never plan around food that might appear. Re-read the live board each turn.
 */
public final class Sim {

    // Royale defaults, applied when a setting is absent (null).
    private static final int DEFAULT_HAZARD_DAMAGE = 14;
    private static final int DEFAULT_SHRINK_EVERY_N = 25;
    private static final int DEFAULT_FOOD_SPAWN_CHANCE = 15;
    private static final int DEFAULT_MINIMUM_FOOD = 1;

    final int width;
    final int height;
    final int cells;

    int turn;

    final int hazardDamage;
    final int shrinkEveryN;
    final int foodSpawnChance;
    final int minimumFood;

    boolean[] hazard;         // static across a single lookahead; the arena grows it between turns
    boolean[] food;           // mutable; cloned per state

    SimSnake[] snakes;
    int you;                  // index of our snake in `snakes`

    private Sim(int width, int height, int turn, int hazardDamage, int shrinkEveryN,
                int foodSpawnChance, int minimumFood, boolean[] hazard) {
        this.width = width;
        this.height = height;
        this.cells = width * height;
        this.turn = turn;
        this.hazardDamage = hazardDamage;
        this.shrinkEveryN = shrinkEveryN;
        this.foodSpawnChance = foodSpawnChance;
        this.minimumFood = minimumFood;
        this.hazard = hazard;
    }

    // ---- construction -------------------------------------------------------

    public static Sim fromGameState(GameState gs) {
        int w = gs.board().width();
        int h = gs.board().height();

        int hazardDamage = DEFAULT_HAZARD_DAMAGE;
        int shrinkEveryN = DEFAULT_SHRINK_EVERY_N;
        int foodSpawnChance = DEFAULT_FOOD_SPAWN_CHANCE;
        int minimumFood = DEFAULT_MINIMUM_FOOD;

        Ruleset rs = gs.game() != null ? gs.game().ruleset() : null;
        if (rs != null && rs.settings() != null) {
            Settings s = rs.settings();
            if (s.hazardDamagePerTurn() != null) hazardDamage = s.hazardDamagePerTurn();
            if (s.foodSpawnChance() != null) foodSpawnChance = s.foodSpawnChance();
            if (s.minimumFood() != null) minimumFood = s.minimumFood();
            if (s.royale() != null && s.royale().shrinkEveryNTurns() != null) {
                shrinkEveryN = s.royale().shrinkEveryNTurns();
            }
        }
        if (shrinkEveryN <= 0) shrinkEveryN = DEFAULT_SHRINK_EVERY_N; // guard div-by-zero

        boolean[] hazard = new boolean[w * h];
        if (gs.board().hazards() != null) {
            for (Coord c : gs.board().hazards()) {
                if (inBounds(c.x(), c.y(), w, h)) hazard[c.x() + c.y() * w] = true;
            }
        }
        boolean[] food = new boolean[w * h];
        if (gs.board().food() != null) {
            for (Coord c : gs.board().food()) {
                if (inBounds(c.x(), c.y(), w, h)) food[c.x() + c.y() * w] = true;
            }
        }

        Sim sim = new Sim(w, h, gs.turn(), hazardDamage, shrinkEveryN,
                foodSpawnChance, minimumFood, hazard);
        sim.food = food;

        int cap = w * h + 1; // +1 so growth never wraps onto the head
        List<Snake> apiSnakes = gs.board().snakes();
        sim.snakes = new SimSnake[apiSnakes.size()];
        String myId = gs.you() != null ? gs.you().id() : null;
        sim.you = 0;
        for (int i = 0; i < apiSnakes.size(); i++) {
            Snake s = apiSnakes.get(i);
            int[] segs = new int[s.body().size()];
            for (int k = 0; k < segs.length; k++) {
                Coord c = s.body().get(k);
                segs[k] = c.x() + c.y() * w;
            }
            sim.snakes[i] = SimSnake.create(s.id(), s.health(), s.head().x(), s.head().y(), segs, cap);
            if (s.id().equals(myId)) sim.you = i;
        }
        return sim;
    }

    public Sim copy() {
        Sim c = new Sim(width, height, turn, hazardDamage, shrinkEveryN,
                foodSpawnChance, minimumFood, hazard);
        c.food = food.clone();
        c.you = you;
        c.snakes = new SimSnake[snakes.length];
        for (int i = 0; i < snakes.length; i++) {
            c.snakes[i] = snakes[i].copy();
        }
        return c;
    }

    // ---- simulation ---------------------------------------------------------

    /**
     * Advance one tick. {@code moves[i]} is the move for snake {@code i}; entries for
     * dead snakes are ignored, and a null move for a live snake defaults to UP
     * (callers in search always supply real moves).
     */
    public void applyMoves(Move[] moves) {
        int n = snakes.length;

        // Stage A: movement + per-turn health decay.
        for (int i = 0; i < n; i++) {
            SimSnake s = snakes[i];
            if (!s.alive) continue;
            Move m = moves[i] != null ? moves[i] : Move.UP;
            int nx = s.hx + m.dx;
            int ny = s.hy + m.dy;
            s.hx = nx;
            s.hy = ny;
            s.pushHead(inBounds(nx, ny) ? pack(nx, ny) : -1);
            s.popTail();
            s.health -= 1;
        }

        // Stage B: hazard damage (skipped when the head ends on a food cell).
        for (int i = 0; i < n; i++) {
            SimSnake s = snakes[i];
            if (!s.alive || !inBounds(s.hx, s.hy)) continue;
            int c = s.headCell();
            if (hazard[c] && !food[c]) s.health -= hazardDamage;
        }

        // Stage C: feed. Snapshot food so two snakes on one cell both eat; clear after.
        boolean[] eaten = null;
        for (int i = 0; i < n; i++) {
            SimSnake s = snakes[i];
            if (!s.alive || !inBounds(s.hx, s.hy)) continue;
            int c = s.headCell();
            if (food[c]) {
                s.health = 100;
                s.growTail();
                if (eaten == null) eaten = new boolean[cells];
                eaten[c] = true;
            }
        }
        if (eaten != null) {
            for (int c = 0; c < cells; c++) if (eaten[c]) food[c] = false;
        }

        // Stage D: simultaneous elimination, evaluated on the post-move snapshot.
        // occBody counts body segments at index >= 1; heads are excluded so that
        // head-on-head is resolved by the separate head-to-head rule below.
        int[] occBody = new int[cells];
        for (int i = 0; i < n; i++) {
            SimSnake s = snakes[i];
            if (!s.alive) continue;
            for (int k = 1; k < s.count; k++) {
                int c = s.segment(k);
                if (c >= 0) occBody[c]++;
            }
        }

        boolean[] dead = new boolean[n];
        for (int i = 0; i < n; i++) {
            SimSnake s = snakes[i];
            if (!s.alive) continue;
            if (!inBounds(s.hx, s.hy)) {       // wall collision
                dead[i] = true;
            } else if (s.health <= 0) {        // starvation / hazard death
                dead[i] = true;
            } else if (occBody[s.headCell()] > 0) { // self / body / side-by-side swap
                dead[i] = true;
            }
        }
        // Head-to-head: you lose if another live, in-bounds head shares your cell and is
        // at least as long (strictly longer survives; equal length -> both die).
        for (int i = 0; i < n; i++) {
            SimSnake s = snakes[i];
            if (!s.alive || dead[i] || !inBounds(s.hx, s.hy)) continue;
            int sc = s.headCell();
            for (int j = 0; j < n; j++) {
                if (j == i) continue;
                SimSnake t = snakes[j];
                if (!t.alive || !inBounds(t.hx, t.hy)) continue;
                if (t.headCell() == sc && t.count >= s.count) {
                    dead[i] = true;
                    break;
                }
            }
        }

        for (int i = 0; i < n; i++) {
            if (dead[i]) snakes[i].alive = false;
        }

        turn++;
    }

    // ---- queries / helpers --------------------------------------------------

    int pack(int x, int y) {
        return x + y * width;
    }

    int unpackX(int cell) {
        return cell % width;
    }

    int unpackY(int cell) {
        return cell / width;
    }

    boolean inBounds(int x, int y) {
        return x >= 0 && x < width && y >= 0 && y < height;
    }

    static boolean inBounds(int x, int y, int w, int h) {
        return x >= 0 && x < w && y >= 0 && y < h;
    }

    boolean isHazard(int cell) {
        return hazard[cell];
    }

    boolean isFood(int cell) {
        return food[cell];
    }

    SimSnake me() {
        return snakes[you];
    }

    int aliveCount() {
        int c = 0;
        for (SimSnake s : snakes) if (s.alive) c++;
        return c;
    }
}
