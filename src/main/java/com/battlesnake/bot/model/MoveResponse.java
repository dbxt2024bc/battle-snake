package com.battlesnake.bot.model;

/** The /move response body. {@code shout} is optional (null -> omitted). */
public record MoveResponse(String move, String shout) {

    public MoveResponse(Move move) {
        this(move.api, null);
    }
}
