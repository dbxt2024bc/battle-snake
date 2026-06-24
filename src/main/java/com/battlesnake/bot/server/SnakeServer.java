package com.battlesnake.bot.server;

import com.battlesnake.bot.logic.Agent;
import com.battlesnake.bot.model.GameState;
import com.battlesnake.bot.model.Move;
import com.battlesnake.bot.model.MoveResponse;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

/**
 * Minimal HTTP server for the four Battlesnake webhooks, built on the JDK's
 * com.sun.net.httpserver (no web framework). The server is stateless: every
 * request carries the full game state.
 *
 * <p>Routing note: contexts match by longest path prefix, so "/move", "/start"
 * and "/end" win over the catch-all "/" (which answers the info handshake).
 */
public final class SnakeServer {

    private final Agent agent = new Agent();
    private final HttpServer http;

    public SnakeServer(int port) throws IOException {
        http = HttpServer.create(new InetSocketAddress(port), 0);
        http.createContext("/", this::handleInfo);
        http.createContext("/start", this::handleStart);
        http.createContext("/move", this::handleMove);
        http.createContext("/end", this::handleEnd);
        // Games run concurrently; serve them on a pool rather than the single default thread.
        http.setExecutor(Executors.newCachedThreadPool());
    }

    public void start() {
        http.start();
    }

    private void handleInfo(HttpExchange ex) throws IOException {
        drain(ex);
        writeJson(ex, agent.info());
    }

    private void handleStart(HttpExchange ex) throws IOException {
        drain(ex);
        writeEmpty(ex);
    }

    private void handleMove(HttpExchange ex) throws IOException {
        MoveResponse resp;
        try {
            GameState state = Json.MAPPER.readValue(ex.getRequestBody(), GameState.class);
            resp = agent.move(state);
        } catch (Exception e) {
            // Never let /move fail: a non-200 or timeout makes the engine repeat our last
            // move, which is frequently fatal. Always answer with a legal move.
            resp = new MoveResponse(Move.UP);
        }
        writeJson(ex, resp);
    }

    private void handleEnd(HttpExchange ex) throws IOException {
        drain(ex);
        writeEmpty(ex);
    }

    private static void drain(HttpExchange ex) throws IOException {
        try (InputStream in = ex.getRequestBody()) {
            in.readAllBytes();
        }
    }

    private static void writeEmpty(HttpExchange ex) throws IOException {
        ex.sendResponseHeaders(200, -1);
        ex.close();
    }

    private static void writeJson(HttpExchange ex, Object body) throws IOException {
        byte[] bytes = Json.MAPPER.writeValueAsBytes(body);
        ex.getResponseHeaders().set("Content-Type", "application/json");
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}
