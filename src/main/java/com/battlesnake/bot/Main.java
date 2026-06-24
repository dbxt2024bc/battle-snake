package com.battlesnake.bot;

import com.battlesnake.bot.server.SnakeServer;

/** Process entry point. Binds to $PORT (default 8080) and serves the webhooks. */
public final class Main {

    public static void main(String[] args) throws Exception {
        int port = resolvePort();
        new SnakeServer(port).start();
        System.out.println("Battlesnake listening on port " + port);
    }

    private static int resolvePort() {
        String env = System.getenv("PORT");
        if (env != null && !env.isBlank()) {
            try {
                return Integer.parseInt(env.trim());
            } catch (NumberFormatException ignored) {
                // fall through to default
            }
        }
        return 8080;
    }
}
