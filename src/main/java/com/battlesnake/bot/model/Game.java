package com.battlesnake.bot.model;

/** Global game metadata. {@code timeout} is the per-move budget in ms (incl. network). */
public record Game(String id, Ruleset ruleset, String map, int timeout) {
}
