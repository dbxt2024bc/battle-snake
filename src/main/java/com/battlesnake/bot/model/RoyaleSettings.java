package com.battlesnake.bot.model;

/**
 * Royale-specific ruleset settings (nested under settings.royale). May be absent.
 * Field is boxed so the logic layer can tell "absent" (null) from an explicit value
 * and apply the correct default (25).
 */
public record RoyaleSettings(Integer shrinkEveryNTurns) {
}
