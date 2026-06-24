package com.battlesnake.bot.model;

/** The active ruleset (name is e.g. "royale"). */
public record Ruleset(String name, String version, Settings settings) {
}
