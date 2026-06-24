package com.battlesnake.bot.logic;

import com.battlesnake.bot.engine.Brain;
import com.battlesnake.bot.model.GameState;
import com.battlesnake.bot.model.InfoResponse;
import com.battlesnake.bot.model.Move;
import com.battlesnake.bot.model.MoveResponse;

/**
 * Server-facing adapter: turns webhook calls into responses, delegating the actual
 * decision to {@link Brain}. Kept thin so the transport layer and the AI stay separate.
 */
public final class Agent {

    private final Brain brain = new Brain();

    public InfoResponse info() {
        return new InfoResponse("1", "xtention", "#7C3AED", "smile", "bolt");
    }

    public MoveResponse move(GameState state) {
        try {
            return new MoveResponse(brain.chooseMove(state));
        } catch (RuntimeException e) {
            // Last-ditch safety: never throw out of /move. The server also guards this,
            // but returning a thought-out default here keeps us off the engine's repeat-last.
            return new MoveResponse(Move.UP);
        }
    }
}
