package com.battlesnake.bot.model;

import java.util.List;

/** The board grid for the current turn. */
public record Board(
        int height,
        int width,
        List<Coord> food,
        List<Coord> hazards,
        List<Snake> snakes) {
}
