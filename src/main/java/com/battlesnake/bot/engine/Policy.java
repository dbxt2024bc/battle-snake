package com.battlesnake.bot.engine;

import com.battlesnake.bot.model.Move;

/**
 * A move-chooser for the arena. The given {@link Sim} has {@code you} set to the
 * snake being asked to move; implementations must return a legal direction.
 */
public interface Policy {

    Move move(Sim sim);

    String name();
}
