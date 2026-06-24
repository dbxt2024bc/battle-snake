package com.battlesnake.bot.model;

/**
 * A board coordinate. Origin (0,0) is the BOTTOM-LEFT; x grows right, y grows up.
 * (This matches the engine: up=+y, down=-y, left=-x, right=+x.)
 */
public record Coord(int x, int y) {

    public Coord translate(int dx, int dy) {
        return new Coord(x + dx, y + dy);
    }

    public int manhattan(Coord other) {
        return Math.abs(x - other.x) + Math.abs(y - other.y);
    }
}
