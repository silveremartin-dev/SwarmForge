/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.server.rest;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.swarmforge.server.security.JwtUtil;

import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.logging.Logger;

/**
 * Simple REST API server using built-in HttpServer.
 * Alternative to gRPC for web clients.
 *
 * @author Gemini AI Assistant
 */
public class RestApiServer {

    private static final Logger LOG = Logger.getLogger(RestApiServer.class.getName());
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private HttpServer server;
    private final int port;
    private org.swarmforge.core.simulation.Simulation simulation;

    public RestApiServer(int port) {
        this.port = port;
    }

    public void setSimulation(org.swarmforge.core.simulation.Simulation simulation) {
        this.simulation = simulation;
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);

        // API endpoints
        server.createContext("/api/status", new StatusHandler());
        server.createContext("/api/colonies", new ColoniesHandler());
        server.createContext("/api/simulation/control", new ControlHandler());
        server.createContext("/api/world", new WorldHandler());

        server.setExecutor(java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor());
        server.start();

        LOG.info("REST API started on port " + port);
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    private boolean isAuthorized(HttpExchange exchange) {
        String authHeader = exchange.getRequestHeaders().getFirst("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return false;
        }
        String token = authHeader.substring(7).trim();
        try {
            var claims = JwtUtil.validateToken(token);
            return claims != null && claims.getSubject() != null;
        } catch (Exception e) {
            LOG.warning("REST API authentication failed: " + e.getMessage());
            return false;
        }
    }

    private void handleCors(HttpExchange exchange) {
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type, Authorization");
    }

    private void sendJson(HttpExchange exchange, Object obj) throws IOException {
        String json = MAPPER.writeValueAsString(obj);
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        handleCors(exchange);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void sendError(HttpExchange exchange, int code, String message) throws IOException {
        Map<String, Object> error = Map.of("error", message, "code", code);
        String json = MAPPER.writeValueAsString(error);
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        handleCors(exchange);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    // === Handlers ===

    class StatusHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                handleCors(exchange);
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            if (!"GET".equals(exchange.getRequestMethod())) {
                sendError(exchange, 405, "Method not allowed");
                return;
            }

            Map<String, Object> status = new HashMap<>();
            status.put("running", simulation != null && simulation.isRunning());
            status.put("tick", simulation != null ? simulation.getTickCount() : 0);
            status.put("colonies", simulation != null ? simulation.getColonies().size() : 0);
            status.put("version", "1.0.0-beta.4");

            sendJson(exchange, status);
        }
    }

    private boolean validateAuthorizedGet(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equals(exchange.getRequestMethod())) {
            handleCors(exchange);
            exchange.sendResponseHeaders(204, -1);
            return false;
        }
        if (!"GET".equals(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method not allowed");
            return false;
        }
        if (!isAuthorized(exchange)) {
            sendError(exchange, 401, "Unauthorized: Valid Bearer JWT token required");
            return false;
        }
        if (simulation == null) {
            sendError(exchange, 503, "Simulation not running");
            return false;
        }
        return true;
    }

    class ColoniesHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!validateAuthorizedGet(exchange)) return;

            List<Map<String, Object>> colonies = new ArrayList<>();
            for (var colony : simulation.getColonies()) {
                Map<String, Object> c = new HashMap<>();
                c.put("id", colony.getId().toString());
                c.put("species", colony.getSpeciesName());
                c.put("population", colony.getPopulation());
                c.put("food", colony.getFoodStored());
                c.put("nestX", colony.getNestX());
                c.put("nestY", colony.getNestY());
                c.put("nestZ", colony.getNestZ());
                colonies.add(c);
            }

            sendJson(exchange, colonies);
        }
    }

    class ControlHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                handleCors(exchange);
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            if (!"POST".equals(exchange.getRequestMethod())) {
                sendError(exchange, 405, "Method not allowed");
                return;
            }

            if (!isAuthorized(exchange)) {
                sendError(exchange, 401, "Unauthorized: Valid Bearer JWT token required for control actions");
                return;
            }

            // Read body with 64KB maximum limit to protect against DoS memory exhaustion
            StringBuilder sb = new StringBuilder();
            int totalBytes = 0;
            char[] buffer = new char[4096];
            try (var reader = new BufferedReader(new InputStreamReader(exchange.getRequestBody(), StandardCharsets.UTF_8))) {
                int read;
                while ((read = reader.read(buffer)) != -1) {
                    totalBytes += read;
                    if (totalBytes > 65536) {
                        sendError(exchange, 413, "Payload Too Large (max 64KB)");
                        return;
                    }
                    sb.append(buffer, 0, read);
                }
            }
            String body = sb.toString();

            Map<String, Object> request;
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> parsed = MAPPER.readValue(body, Map.class);
                request = parsed;
            } catch (Exception ex) {
                sendError(exchange, 400, "Invalid JSON payload");
                return;
            }
            Object actionObj = request != null ? request.get("action") : null;
            String action = actionObj instanceof String s ? s : null;

            Map<String, Object> response = new HashMap<>();

            if (action == null) {
                sendError(exchange, 400, "Missing required 'action' field");
                return;
            }
            if (simulation != null) {
                switch (action) {
                    case "start" -> {
                        simulation.start();
                        response.put("status", "started");
                    }
                    case "pause" -> {
                        simulation.pause();
                        response.put("status", "paused");
                    }
                    case "stop" -> {
                        simulation.stop();
                        response.put("status", "stopped");
                    }
                    default -> {
                        response.put("error", "Unknown action");
                    }
                }
            } else {
                response.put("error", "No simulation");
            }

            sendJson(exchange, response);
        }
    }

    class WorldHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!validateAuthorizedGet(exchange)) return;

            var terrarium = simulation.getTerrarium();
            Map<String, Object> world = new HashMap<>();
            world.put("width", terrarium.getWidth());
            world.put("height", terrarium.getHeight());
            world.put("depth", terrarium.getDepth());

            sendJson(exchange, world);
        }
    }
}
