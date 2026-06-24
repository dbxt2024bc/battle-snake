package com.battlesnake.bot.server;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Shared, thread-safe Jackson mapper. */
public final class Json {

    public static final ObjectMapper MAPPER = new ObjectMapper()
            // The engine may add fields across versions; tolerate anything we don't model.
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            // Keep responses tidy (e.g. omit a null shout).
            .setSerializationInclusion(JsonInclude.Include.NON_NULL);

    private Json() {
    }
}
