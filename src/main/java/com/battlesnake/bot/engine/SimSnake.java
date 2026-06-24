package com.battlesnake.bot.engine;

import java.util.Arrays;

/**
 * A snake inside the simulator. The body is a ring buffer of packed cells
 * ({@code cell = x + y*width}) ordered head -> tail, giving O(1) head push and
 * tail pop and a cheap array clone for the search hot loop (no boxing).
 *
 * <p>{@code length() == count}: a snake that just ate carries a stacked (duplicated)
 * tail, so its count already reflects the grown length. An out-of-bounds head is
 * stored as the sentinel {@code -1} so the rest of the body still blocks others.
 */
final class SimSnake {

    String id;
    boolean alive = true;
    int health;

    int[] body;     // ring buffer of packed cells, capacity == body.length
    int headIdx;    // index of the head within body
    int count;      // number of occupied segments (== length)

    int hx;         // head x (may be out of bounds after a move)
    int hy;         // head y (may be out of bounds after a move)

    private SimSnake() {
    }

    /** Build with capacity {@code cap}; segments supplied head-first as packed cells. */
    static SimSnake create(String id, int health, int hx, int hy, int[] segmentsHeadFirst, int cap) {
        SimSnake s = new SimSnake();
        s.id = id;
        s.health = health;
        s.hx = hx;
        s.hy = hy;
        s.body = new int[cap];
        s.headIdx = 0;
        s.count = 0;
        for (int cell : segmentsHeadFirst) {
            s.body[s.count++] = cell;
        }
        return s;
    }

    int length() {
        return count;
    }

    int headCell() {
        return body[headIdx];
    }

    int tailCell() {
        return body[(headIdx + count - 1) % body.length];
    }

    /** Segment at logical index i (0 == head). */
    int segment(int i) {
        return body[(headIdx + i) % body.length];
    }

    /** Add a new head cell (use -1 for an out-of-bounds head). */
    void pushHead(int cell) {
        int cap = body.length;
        headIdx = (headIdx - 1 + cap) % cap;
        body[headIdx] = cell;
        count++;
    }

    /** Remove the tail segment (it vacates as the head advances). */
    void popTail() {
        count--;
    }

    /** Duplicate the current tail at the tail end (growth after eating). */
    void growTail() {
        int t = tailCell();
        body[(headIdx + count) % body.length] = t;
        count++;
    }

    SimSnake copy() {
        SimSnake s = new SimSnake();
        s.id = id;
        s.alive = alive;
        s.health = health;
        s.body = Arrays.copyOf(body, body.length);
        s.headIdx = headIdx;
        s.count = count;
        s.hx = hx;
        s.hy = hy;
        return s;
    }
}
