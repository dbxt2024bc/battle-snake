package com.battlesnake.bot.engine;

/**
 * Tunable evaluation weights. Only relative magnitudes matter; these are the
 * starting points from the build guide, refined later via self-play A/B.
 * Survival (WIN/LOSS) is lexicographically dominant — orders of magnitude above
 * any heuristic sum — so the snake never trades its life for a nicer position.
 */
public final class Weights {

    /** Terminal values. Huge so they dominate every heuristic term. */
    public double win = 1_000_000.0;
    public double loss = -1_000_000.0;

    /** Reachable free space (flood fill from my head). */
    public double space = 1.0;
    /** Extra penalty per cell when reachable space < my length (near-fatal trap). */
    public double trapBase = 300.0;
    public double trapPerCell = 40.0;

    /** Voronoi area control: (my controlled cells - best opponent's). */
    public double voronoi = 2.0;

    /** Length advantage (my length - longest opponent), capped to avoid over-eating. */
    public double length = 18.0;
    public int lengthAdvantageCap = 6;

    /** Health buffer. */
    public double health = 0.4;

    /** Food pull, only when hungry (gated by {@link #hungryBelow}). */
    public int hungryBelow = 40;
    public double foodDistance = 2.0;

    /** Hazard aversion. */
    public double hazardInReach = 0.6;   // per hazard cell inside my reachable region
    public double endingOnHazard = 25.0; // flat penalty for ending the turn in sauce

    /** Centrality: pull toward center, ramped up as the board shrinks. */
    public double centrality = 1.2;

    /** Head-to-head danger near a longer/equal opponent head. */
    public double headToHead = 35.0;

    public static Weights defaults() {
        return new Weights();
    }
}
