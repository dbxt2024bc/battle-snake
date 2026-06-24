package com.battlesnake.bot.model;

/** The GET / response: registers appearance + api version with the engine. */
public record InfoResponse(
        String apiversion,
        String author,
        String color,
        String head,
        String tail) {
}
