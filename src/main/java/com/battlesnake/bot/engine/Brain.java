package com.battlesnake.bot.engine;

import com.battlesnake.bot.model.GameState;
import com.battlesnake.bot.model.Move;

/**
 * The decision engine. Public entry point that the server-facing Agent calls.
 *
 * <p>For now it returns the reflex move; the iterative-deepening alpha-beta search
 * will layer on top in the next build phase, with {@link #reflexMove} remaining the
 * always-legal failsafe (used on timeout, error, or when search finds nothing).
 */
public final class Brain {

    private final Evaluator evaluator;

    public Brain() {
        this(new Evaluator(Weights.defaults()));
    }

    public Brain(Evaluator evaluator) {
        this.evaluator = evaluator;
    }

    public Move chooseMove(GameState gs) {
        Sim sim = Sim.fromGameState(gs);
        if (sim.snakes.length == 0) {
            return Move.UP;
        }
        return chooseFromSim(sim);
    }

    /** Decide for the snake at {@code sim.you}. Used by both the server path and the arena. */
    public Move chooseFromSim(Sim sim) {
        return reflexMove(sim);
    }

    /**
     * Pick a move by tier then reachable space. Tiers (high to low):
     * fully safe (no body collision, no losing head-to-head) > body-safe but
     * head-to-head-risky > last resort. Within a tier, maximize flood-fill space,
     * tie-broken by hazard avoidance, centrality, and (when hungry) food proximity.
     * Always returns a legal move.
     */
    Move reflexMove(Sim sim) {
        SimSnake me = sim.me();
        boolean[] blocked = Analysis.obstacles(sim);

        Move best = null;
        int bestTier = -1;
        double bestScore = Double.NEGATIVE_INFINITY;

        for (Move m : Move.values()) {
            int nx = me.hx + m.dx;
            int ny = me.hy + m.dy;
            if (!sim.inBounds(nx, ny)) continue;

            int tc = sim.pack(nx, ny);
            boolean bodySafe = !blocked[tc];
            boolean h2hSafe = !losesHeadToHead(sim, me, nx, ny);
            int tier = bodySafe ? (h2hSafe ? 2 : 1) : 0;

            // Reachable space from the new head position.
            boolean[] bm = blocked.clone();
            bm[tc] = true; // our new head occupies this cell
            int[] dist = Analysis.bfs(sim, tc, bm);
            int space = Analysis.reachableCount(dist);

            double cx = (sim.width - 1) / 2.0;
            double cy = (sim.height - 1) / 2.0;
            double centerDist = Math.abs(nx - cx) + Math.abs(ny - cy);
            double score = space
                    - (sim.isHazard(tc) ? 5.0 : 0.0)
                    - 0.1 * centerDist;

            if (me.health < 40) {
                int fd = Analysis.nearestFoodDistance(sim, dist);
                if (fd >= 0) score -= 0.3 * fd;
            }

            if (tier > bestTier || (tier == bestTier && score > bestScore)) {
                bestTier = tier;
                bestScore = score;
                best = m;
            }
        }

        return best != null ? best : Move.UP;
    }

    /** True if an equal-or-longer opponent head could also step into (nx,ny). */
    private static boolean losesHeadToHead(Sim sim, SimSnake me, int nx, int ny) {
        for (int i = 0; i < sim.snakes.length; i++) {
            if (i == sim.you) continue;
            SimSnake o = sim.snakes[i];
            if (!o.alive || !sim.inBounds(o.hx, o.hy)) continue;
            if (o.length() >= me.length()) {
                int md = Math.abs(o.hx - nx) + Math.abs(o.hy - ny);
                if (md == 1) return true;
            }
        }
        return false;
    }
}
