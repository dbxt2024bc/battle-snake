package com.battlesnake.bot.model;

/** The full /move (and /start, /end) request payload. */
public record GameState(Game game, int turn, Board board, Snake you) {
}
