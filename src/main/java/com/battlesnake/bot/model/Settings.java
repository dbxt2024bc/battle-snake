package com.battlesnake.bot.model;

/**
 * Ruleset settings. Any of these may be absent depending on the host/version,
 * so the logic layer must apply Royale defaults when reading them
 * (hazardDamagePerTurn=14, shrinkEveryNTurns=25, foodSpawnChance=15, minimumFood=1).
 */
public record Settings(
        Integer foodSpawnChance,
        Integer minimumFood,
        Integer hazardDamagePerTurn,
        RoyaleSettings royale) {
}
