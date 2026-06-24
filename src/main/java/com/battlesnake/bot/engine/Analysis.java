package com.battlesnake.bot.engine;

import java.util.ArrayDeque;
import java.util.Arrays;

/**
 * Board-control primitives over a {@link Sim} state: obstacle maps, BFS distance
 * fields, flood-fill reachable space, and Voronoi area control.
 *
 * <p>All methods treat the state as "now" — bodies block, but each snake's tail tip
 * is passable because it vacates next move (UNLESS that snake carries a stacked tail
 * from having just eaten, in which case it stays put).
 */
final class Analysis {

    private Analysis() {
    }

    /** Cells a snake cannot enter next move. */
    static boolean[] obstacles(Sim sim) {
        boolean[] blocked = new boolean[sim.cells];
        for (SimSnake s : sim.snakes) {
            if (!s.alive) continue;
            for (int k = 0; k < s.count; k++) {
                int c = s.segment(k);
                if (c >= 0) blocked[c] = true;
            }
            // The tail tip vacates next move, so it's enterable — unless it's stacked
            // (snake ate last turn and will grow into it).
            if (s.count >= 2) {
                int tail = s.segment(s.count - 1);
                int beforeTail = s.segment(s.count - 2);
                if (tail >= 0 && tail != beforeTail) {
                    blocked[tail] = false;
                }
            }
        }
        return blocked;
    }

    /** BFS distance from {@code start} over non-blocked cells; -1 = unreachable. */
    static int[] bfs(Sim sim, int start, boolean[] blocked) {
        int[] dist = new int[sim.cells];
        Arrays.fill(dist, -1);
        int w = sim.width;
        int h = sim.height;
        ArrayDeque<Integer> q = new ArrayDeque<>();
        dist[start] = 0;
        q.add(start);
        while (!q.isEmpty()) {
            int cur = q.poll();
            int x = cur % w;
            int y = cur / w;
            int nd = dist[cur] + 1;
            if (x + 1 < w) relax(cur + 1, nd, dist, blocked, q);
            if (x - 1 >= 0) relax(cur - 1, nd, dist, blocked, q);
            if (y + 1 < h) relax(cur + w, nd, dist, blocked, q);
            if (y - 1 >= 0) relax(cur - w, nd, dist, blocked, q);
        }
        return dist;
    }

    private static void relax(int nb, int nd, int[] dist, boolean[] blocked, ArrayDeque<Integer> q) {
        if (dist[nb] == -1 && !blocked[nb]) {
            dist[nb] = nd;
            q.add(nb);
        }
    }

    /** Distance fields from every live, in-bounds snake's head; index by snake, null if dead. */
    static int[][] distanceFields(Sim sim, boolean[] blocked) {
        int n = sim.snakes.length;
        int[][] d = new int[n][];
        for (int i = 0; i < n; i++) {
            SimSnake s = sim.snakes[i];
            if (s.alive && sim.inBounds(s.hx, s.hy)) {
                d[i] = bfs(sim, s.headCell(), blocked);
            }
        }
        return d;
    }

    /** Count of free cells reachable from a distance field (dist >= 1). */
    static int reachableCount(int[] dist) {
        int c = 0;
        for (int v : dist) {
            if (v >= 1) c++;
        }
        return c;
    }

    /**
     * Voronoi area control: each free cell is awarded to the snake that reaches it
     * first; ties go to the longer snake, and equal-length ties are contested (no one).
     * Returns per-snake controlled-cell counts.
     */
    static int[] voronoiControl(Sim sim, int[][] dist) {
        int n = sim.snakes.length;
        int[] control = new int[n];
        for (int c = 0; c < sim.cells; c++) {
            int best = -1;
            int bestDist = Integer.MAX_VALUE;
            int bestLen = -1;
            boolean contested = false;
            for (int i = 0; i < n; i++) {
                int[] di = dist[i];
                if (di == null) continue;
                int dc = di[c];
                if (dc < 1) continue; // only free cells the snake can actually reach
                if (dc < bestDist) {
                    bestDist = dc;
                    best = i;
                    bestLen = sim.snakes[i].count;
                    contested = false;
                } else if (dc == bestDist) {
                    int len = sim.snakes[i].count;
                    if (len > bestLen) {
                        best = i;
                        bestLen = len;
                        contested = false;
                    } else if (len == bestLen) {
                        contested = true;
                    }
                }
            }
            if (best >= 0 && !contested) control[best]++;
        }
        return control;
    }

    /** Manhattan distance (over the distance field) to the nearest reachable food; -1 if none. */
    static int nearestFoodDistance(Sim sim, int[] distMe) {
        int best = -1;
        for (int c = 0; c < sim.cells; c++) {
            if (sim.food[c] && distMe[c] >= 1) {
                if (best == -1 || distMe[c] < best) best = distMe[c];
            }
        }
        return best;
    }

    /** Number of hazard cells inside my reachable region. */
    static int hazardCellsInReach(Sim sim, int[] distMe) {
        int c = 0;
        for (int i = 0; i < sim.cells; i++) {
            if (distMe[i] >= 1 && sim.hazard[i]) c++;
        }
        return c;
    }
}
