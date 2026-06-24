package com.battlesnake.bot.engine;

import com.battlesnake.bot.model.Board;
import com.battlesnake.bot.model.Coord;
import com.battlesnake.bot.model.Game;
import com.battlesnake.bot.model.GameState;
import com.battlesnake.bot.model.Move;
import com.battlesnake.bot.model.RoyaleSettings;
import com.battlesnake.bot.model.Ruleset;
import com.battlesnake.bot.model.Settings;
import com.battlesnake.bot.model.Snake;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * In-process Royale match runner — our local stand-in for the official CLI (which a
 * corporate Group Policy blocks from executing). It drives full games through the
 * verified {@link Sim} core and adds the two stages the search sim omits: the random
 * edge shrink and food spawning, both seeded for reproducibility.
 *
 * <p>Run via {@code scripts/arena.sh} (see {@link #main}).
 */
public final class Arena {

    public record Result(int winner, int turns) {
        boolean draw() {
            return winner < 0;
        }
    }

    private final int width;
    private final int height;
    private final int shrinkEveryN;
    private final int hazardDamage;
    private final int foodSpawnChance;
    private final int minimumFood;

    // Live safe-zone rectangle; everything outside is hazard.
    private int minX, maxX, minY, maxY;

    public Arena(int width, int height, int shrinkEveryN, int hazardDamage,
                 int foodSpawnChance, int minimumFood) {
        this.width = width;
        this.height = height;
        this.shrinkEveryN = shrinkEveryN;
        this.hazardDamage = hazardDamage;
        this.foodSpawnChance = foodSpawnChance;
        this.minimumFood = minimumFood;
    }

    public static Arena royaleDefault(int width, int height) {
        return new Arena(width, height, 25, 14, 15, 1);
    }

    /** Play one game. Returns the winning snake index (or -1 for a draw) and the turn count. */
    public Result play(Policy[] policies, long seed, int maxTurns, boolean render) {
        Random rng = new Random(seed);
        minX = 0;
        maxX = width - 1;
        minY = 0;
        maxY = height - 1;

        Sim master = initialState(policies.length, rng);
        int n = policies.length;

        while (master.aliveCount() > 1 && master.turn < maxTurns) {
            if (render) renderBoard(master);

            Move[] moves = new Move[n];
            for (int i = 0; i < n; i++) {
                if (!master.snakes[i].alive) continue;
                Sim view = master.copy();
                view.you = i;
                moves[i] = policies[i].move(view);
            }
            master.applyMoves(moves);

            if (master.turn % shrinkEveryN == 0) {
                shrinkOneEdge(master, rng);
            }
            spawnFood(master, rng);
        }

        if (render) renderBoard(master);

        int winner = -1;
        if (master.aliveCount() == 1) {
            for (int i = 0; i < n; i++) {
                if (master.snakes[i].alive) winner = i;
            }
        }
        return new Result(winner, master.turn);
    }

    // ---- setup --------------------------------------------------------------

    private Sim initialState(int n, Random rng) {
        // Spread starting positions; each snake starts coiled (length 3) on one cell.
        int[][] spots = {
                {1, height / 2}, {width - 2, height / 2},
                {width / 2, 1}, {width / 2, height - 2},
                {1, 1}, {width - 2, height - 2}, {1, height - 2}, {width - 2, 1}
        };
        Snake[] snakes = new Snake[n];
        for (int i = 0; i < n; i++) {
            int x = spots[i % spots.length][0];
            int y = spots[i % spots.length][1];
            List<Coord> body = List.of(new Coord(x, y), new Coord(x, y), new Coord(x, y));
            snakes[i] = new Snake("S" + i, "S" + i, 100, body, new Coord(x, y), 3, "0", "");
        }

        List<Coord> food = new ArrayList<>();
        food.add(new Coord(width / 2, height / 2)); // center pellet

        Settings settings = new Settings(foodSpawnChance, minimumFood, hazardDamage,
                new RoyaleSettings(shrinkEveryN));
        Ruleset rs = new Ruleset("royale", "v1", settings);
        Game game = new Game("arena", rs, "royale", 500);
        Board board = new Board(height, width, food, new ArrayList<>(), List.of(snakes));
        GameState gs = new GameState(game, 0, board, snakes[0]);

        Sim sim = Sim.fromGameState(gs);
        spawnFood(sim, rng); // top up to minimumFood
        return sim;
    }

    // ---- royale stages omitted by the search sim ----------------------------

    private void shrinkOneEdge(Sim sim, Random rng) {
        List<Integer> shrinkable = new ArrayList<>();
        if (minX < maxX) shrinkable.add(0); // left
        if (minX < maxX) shrinkable.add(1); // right
        if (minY < maxY) shrinkable.add(2); // bottom
        if (minY < maxY) shrinkable.add(3); // top
        if (shrinkable.isEmpty()) return;

        switch (shrinkable.get(rng.nextInt(shrinkable.size()))) {
            case 0 -> minX++;
            case 1 -> maxX--;
            case 2 -> minY++;
            default -> maxY--;
        }

        boolean[] hazard = new boolean[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (x < minX || x > maxX || y < minY || y > maxY) {
                    hazard[x + y * width] = true;
                }
            }
        }
        sim.hazard = hazard;
    }

    private void spawnFood(Sim sim, Random rng) {
        boolean[] occupied = new boolean[width * height];
        for (SimSnake s : sim.snakes) {
            if (!s.alive) continue;
            for (int k = 0; k < s.count; k++) {
                int c = s.segment(k);
                if (c >= 0) occupied[c] = true;
            }
        }
        List<Integer> empties = new ArrayList<>();
        int foodCount = 0;
        for (int c = 0; c < sim.cells; c++) {
            if (sim.food[c]) foodCount++;
            else if (!occupied[c]) empties.add(c);
        }

        while (foodCount < minimumFood && !empties.isEmpty()) {
            int idx = rng.nextInt(empties.size());
            sim.food[empties.remove(idx)] = true;
            foodCount++;
        }
        if (!empties.isEmpty() && rng.nextInt(100) < foodSpawnChance) {
            sim.food[empties.get(rng.nextInt(empties.size()))] = true;
        }
    }

    // ---- rendering ----------------------------------------------------------

    private void renderBoard(Sim sim) {
        char[][] grid = new char[height][width];
        for (char[] row : grid) java.util.Arrays.fill(row, '.');
        for (int c = 0; c < sim.cells; c++) {
            if (sim.hazard[c]) grid[c / width][c % width] = '~';
        }
        for (int c = 0; c < sim.cells; c++) {
            if (sim.food[c]) grid[c / width][c % width] = '*';
        }
        for (int i = 0; i < sim.snakes.length; i++) {
            SimSnake s = sim.snakes[i];
            if (!s.alive) continue;
            char body = (char) ('a' + i);
            char head = (char) ('A' + i);
            for (int k = 0; k < s.count; k++) {
                int cell = s.segment(k);
                if (cell < 0) continue;
                grid[cell / width][cell % width] = (k == 0) ? head : body;
            }
        }
        StringBuilder sb = new StringBuilder();
        sb.append("turn ").append(sim.turn).append(" | alive ").append(sim.aliveCount()).append('\n');
        for (int y = height - 1; y >= 0; y--) {
            for (int x = 0; x < width; x++) sb.append(grid[y][x]);
            sb.append('\n');
        }
        System.out.println(sb);
    }

    // ---- entry point --------------------------------------------------------

    public static void main(String[] args) {
        int games = args.length > 0 ? Integer.parseInt(args[0]) : 20;
        long seed = args.length > 1 ? Long.parseLong(args[1]) : 1L;
        boolean mirror = args.length > 2 && args[2].equalsIgnoreCase("mirror");

        Arena arena = Arena.royaleDefault(11, 11);

        Brain brain = new Brain();
        Policy p0 = wrap("reflex", brain::chooseFromSim);
        Policy p1 = mirror
                ? wrap("reflex-2", new Brain()::chooseFromSim)
                : new RandomSafePolicy(new Random(seed * 31 + 7));

        int[] wins = new int[2];
        int draws = 0;
        for (int g = 0; g < games; g++) {
            boolean render = g == 0;
            Result r = arena.play(new Policy[]{p0, p1}, seed + g, 1000, render);
            if (r.draw()) draws++;
            else wins[r.winner()]++;
            System.out.printf("game %2d: winner=%s turns=%d%n",
                    g, r.draw() ? "draw" : (r.winner() == 0 ? p0.name() : p1.name()), r.turns());
        }
        System.out.printf("%n=== %s vs %s over %d games ===%n", p0.name(), p1.name(), games);
        System.out.printf("%s: %d wins (%.0f%%) | %s: %d wins (%.0f%%) | draws: %d%n",
                p0.name(), wins[0], 100.0 * wins[0] / games,
                p1.name(), wins[1], 100.0 * wins[1] / games, draws);
    }

    private interface Decider {
        Move decide(Sim sim);
    }

    private static Policy wrap(String name, Decider d) {
        return new Policy() {
            @Override
            public Move move(Sim sim) {
                return d.decide(sim);
            }

            @Override
            public String name() {
                return name;
            }
        };
    }
}
