package com.battlesnake.bot.engine;

import com.battlesnake.bot.model.Move;

import java.util.Random;

/**
 * Weak baseline: pick a uniformly random move that isn't immediately suicidal
 * (in bounds and not into a body that won't vacate). Used to measure our snake's
 * absolute strength — a competent snake should crush this almost every game.
 */
public final class RandomSafePolicy implements Policy {

    private final Random rng;

    public RandomSafePolicy(Random rng) {
        this.rng = rng;
    }

    @Override
    public Move move(Sim sim) {
        SimSnake me = sim.me();
        boolean[] blocked = Analysis.obstacles(sim);
        Move[] all = Move.values();
        int start = rng.nextInt(all.length);
        Move fallback = null;
        for (int k = 0; k < all.length; k++) {
            Move m = all[(start + k) % all.length];
            int nx = me.hx + m.dx;
            int ny = me.hy + m.dy;
            if (!sim.inBounds(nx, ny)) continue;
            if (fallback == null) fallback = m;
            if (!blocked[sim.pack(nx, ny)]) return m;
        }
        return fallback != null ? fallback : Move.UP;
    }

    @Override
    public String name() {
        return "random-safe";
    }
}
