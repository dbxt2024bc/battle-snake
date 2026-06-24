package com.battlesnake.bot.engine;

/**
 * Survival-first, lexicographic evaluation of a {@link Sim} state from our snake's
 * perspective. Terminal outcomes (death / sole survivor) dominate; within "alive",
 * a weighted sum led by reachable space and Voronoi area control decides.
 *
 * <p>Higher is better for us.
 */
public final class Evaluator {

    private final Weights w;

    public Evaluator(Weights w) {
        this.w = w;
    }

    public Weights weights() {
        return w;
    }

    public double evaluate(Sim sim) {
        SimSnake me = sim.me();

        // ---- terminal overrides (lexicographic floor / ceiling) ----
        if (!me.alive) {
            return w.loss;
        }
        if (sim.aliveCount() == 1) {
            return w.win; // sole survivor
        }

        // ---- heuristic sum (alive, non-terminal) ----
        boolean[] blocked = Analysis.obstacles(sim);
        int[][] dist = Analysis.distanceFields(sim, blocked);
        int[] distMe = dist[sim.you];

        double score = 0.0;

        // Reachable space (anti-trap). A region smaller than our body is near-fatal.
        int reach = Analysis.reachableCount(distMe);
        score += w.space * reach;
        if (reach < me.length()) {
            score -= w.trapBase + w.trapPerCell * (me.length() - reach);
        }

        // Voronoi area control vs the strongest opponent.
        int[] control = Analysis.voronoiControl(sim, dist);
        int myControl = control[sim.you];
        int bestOppControl = 0;
        for (int i = 0; i < control.length; i++) {
            if (i != sim.you && sim.snakes[i].alive) {
                bestOppControl = Math.max(bestOppControl, control[i]);
            }
        }
        score += w.voronoi * (myControl - bestOppControl);

        // Length advantage (capped so we don't over-eat in Royale's shrinking zone).
        int longestOpp = 0;
        for (int i = 0; i < sim.snakes.length; i++) {
            if (i != sim.you && sim.snakes[i].alive) {
                longestOpp = Math.max(longestOpp, sim.snakes[i].count);
            }
        }
        int lenAdv = clamp(me.length() - longestOpp, -w.lengthAdvantageCap, w.lengthAdvantageCap);
        score += w.length * lenAdv;

        // Health buffer.
        score += w.health * me.health;

        // Food pull — only when hungry, so a healthy snake doesn't chase food into danger.
        if (me.health < w.hungryBelow) {
            int fd = Analysis.nearestFoodDistance(sim, distMe);
            if (fd >= 0) {
                // Scale by how hungry we are: more urgent as health drops.
                double urgency = (w.hungryBelow - me.health) / (double) w.hungryBelow;
                score -= w.foodDistance * fd * (0.5 + urgency);
            }
        }

        // Hazard aversion.
        score -= w.hazardInReach * Analysis.hazardCellsInReach(sim, distMe);
        if (sim.isHazard(me.headCell())) {
            score -= w.endingOnHazard;
        }

        // Centrality, ramped up as the game progresses toward shrink events.
        double cx = (sim.width - 1) / 2.0;
        double cy = (sim.height - 1) / 2.0;
        double centerDist = Math.abs(me.hx - cx) + Math.abs(me.hy - cy);
        double ramp = 1.0 + (double) sim.turn / sim.shrinkEveryN;
        score -= w.centrality * ramp * centerDist;

        // Head-to-head danger: a longer/equal opponent head close enough to contest
        // our next cell.
        int threats = 0;
        for (int i = 0; i < sim.snakes.length; i++) {
            if (i == sim.you) continue;
            SimSnake o = sim.snakes[i];
            if (!o.alive || !sim.inBounds(o.hx, o.hy)) continue;
            if (o.length() >= me.length()) {
                int md = Math.abs(o.hx - me.hx) + Math.abs(o.hy - me.hy);
                if (md <= 2) threats++;
            }
        }
        score -= w.headToHead * threats;

        return score;
    }

    private static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}
