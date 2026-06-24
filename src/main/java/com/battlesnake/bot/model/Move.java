package com.battlesnake.bot.model;

/**
 * The four legal moves. Direction math follows the engine convention up=+y.
 */
public enum Move {
    UP(0, 1, "up"),
    DOWN(0, -1, "down"),
    LEFT(-1, 0, "left"),
    RIGHT(1, 0, "right");

    public final int dx;
    public final int dy;
    public final String api;

    Move(int dx, int dy, String api) {
        this.dx = dx;
        this.dy = dy;
        this.api = api;
    }

    /** The coordinate reached by applying this move from {@code from}. */
    public Coord from(Coord from) {
        return new Coord(from.x() + dx, from.y() + dy);
    }
}
