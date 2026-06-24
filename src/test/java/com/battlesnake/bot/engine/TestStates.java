package com.battlesnake.bot.engine;

import com.battlesnake.bot.model.Board;
import com.battlesnake.bot.model.Coord;
import com.battlesnake.bot.model.Game;
import com.battlesnake.bot.model.GameState;
import com.battlesnake.bot.model.RoyaleSettings;
import com.battlesnake.bot.model.Ruleset;
import com.battlesnake.bot.model.Settings;
import com.battlesnake.bot.model.Snake;

import java.util.ArrayList;
import java.util.List;

/** Shared builders for engine tests. */
final class TestStates {

    private TestStates() {
    }

    static Coord c(int x, int y) {
        return new Coord(x, y);
    }

    /** body coords head-first as flat x,y pairs. */
    static Snake sn(String id, int health, int... xy) {
        List<Coord> body = new ArrayList<>();
        for (int i = 0; i < xy.length; i += 2) {
            body.add(c(xy[i], xy[i + 1]));
        }
        return new Snake(id, id, health, body, body.get(0), body.size(), "0", "");
    }

    static GameState gs(int w, int h, int turn, int hazardDmg, int shrinkN,
                        List<Coord> food, List<Coord> hazards, String youId, Snake... snakes) {
        Settings settings = new Settings(15, 1, hazardDmg, new RoyaleSettings(shrinkN));
        Ruleset rs = new Ruleset("royale", "v1", settings);
        Game game = new Game("g", rs, "royale", 500);
        Snake you = null;
        for (Snake s : snakes) {
            if (s.id().equals(youId)) you = s;
        }
        Board board = new Board(h, w, food, hazards, List.of(snakes));
        return new GameState(game, turn, board, you);
    }

    static SimSnake find(Sim sim, String id) {
        for (SimSnake s : sim.snakes) {
            if (s.id.equals(id)) return s;
        }
        throw new AssertionError("no snake " + id);
    }
}
