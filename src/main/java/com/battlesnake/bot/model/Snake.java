package com.battlesnake.bot.model;

import java.util.List;

/**
 * One snake as sent by the engine. {@code body} is ordered head -> tail,
 * so {@code body.get(0) == head} and {@code length == body.size()}.
 * Unknown fields (squad, customizations, ...) are ignored by the mapper config.
 */
public record Snake(
        String id,
        String name,
        int health,
        List<Coord> body,
        Coord head,
        int length,
        String latency,
        String shout) {

    public Coord tail() {
        return body.get(body.size() - 1);
    }
}
