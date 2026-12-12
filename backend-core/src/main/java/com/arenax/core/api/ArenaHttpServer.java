package com.arenax.core.api;

import com.arenax.core.model.*;
import com.arenax.core.service.ArenaService;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * Embedded Java HTTP REST server exposing ARENA X business operations and SQLite state
 * at /api/v1/* and serving the backend-integrated web frontend.
 */
public class ArenaHttpServer {
    private static final Gson GSON = new GsonBuilder().create();
    private final ArenaService service;
    private final HttpServer server;
    private final int port;

    public ArenaHttpServer(ArenaService service, int preferredPort) throws IOException {
        this.service = service;
        HttpServer created;
        try {
            created = HttpServer.create(new InetSocketAddress("127.0.0.1", preferredPort), 0);
        } catch (IOException busy) {
            created = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        }
        this.server = created;
        this.port = server.getAddress().getPort();
        this.server.setExecutor(Executors.newFixedThreadPool(4));
        registerRoutes();
    }

    public int getPort() {
        return port;
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
    }

    private void registerRoutes() {
        server.createContext("/api/v1/health", ex -> handleJson(ex, () -> Map.of("status", "ok", "schemaVersion", service.getDatabaseManager().getSchemaVersion())));
        server.createContext("/api/v1/workspace", ex -> handleJson(ex, service::getWorkspace));
        server.createContext("/api/v1/tournaments", ex -> {
            String method = ex.getRequestMethod();
            String id = tailId(ex.getRequestURI().getPath(), "/api/v1/tournaments");
            if ("GET".equals(method)) {
                handleJson(ex, service::listTournaments);
            } else if ("POST".equals(method) || "PUT".equals(method)) {
                handleJson(ex, () -> {
                    Tournament t = GSON.fromJson(readBody(ex), Tournament.class);
                    if (id != null && !id.isEmpty()) t.setId(id);
                    return service.saveTournament(t);
                });
            } else if ("DELETE".equals(method) && id != null) {
                handleJson(ex, () -> {
                    service.deleteTournament(id);
                    return Map.of("deleted", id);
                });
            } else {
                sendJson(ex, 405, Map.of("error", "Method not allowed"));
            }
        });
        server.createContext("/api/v1/teams", ex -> {
            String method = ex.getRequestMethod();
            String id = tailId(ex.getRequestURI().getPath(), "/api/v1/teams");
            if ("GET".equals(method)) {
                handleJson(ex, service::listTeams);
            } else if ("POST".equals(method) || "PUT".equals(method)) {
                handleJson(ex, () -> {
                    Team tm = GSON.fromJson(readBody(ex), Team.class);
                    if (id != null && !id.isEmpty()) tm.setId(id);
                    return service.saveTeam(tm);
                });
            } else if ("DELETE".equals(method) && id != null) {
                handleJson(ex, () -> {
                    service.deleteTeam(id);
                    return Map.of("deleted", id);
                });
            } else {
                sendJson(ex, 405, Map.of("error", "Method not allowed"));
            }
        });
        server.createContext("/api/v1/players", ex -> {
            String method = ex.getRequestMethod();
            String path = ex.getRequestURI().getPath();
            if ("POST".equals(method) && path.endsWith("/verify")) {
                String id = path.substring("/api/v1/players/".length(), path.length() - "/verify".length());
                handleJson(ex, () -> service.verifyPlayer(id));
                return;
            }
            String id = tailId(path, "/api/v1/players");
            if ("GET".equals(method)) {
                handleJson(ex, service::listPlayers);
            } else if ("POST".equals(method) || "PUT".equals(method)) {
                handleJson(ex, () -> {
                    Player p = GSON.fromJson(readBody(ex), Player.class);
                    if (id != null && !id.isEmpty()) p.setId(id);
                    return service.savePlayer(p);
                });
            } else if ("DELETE".equals(method) && id != null) {
                handleJson(ex, () -> {
                    service.deletePlayer(id);
                    return Map.of("deleted", id);
                });
            } else {
                sendJson(ex, 405, Map.of("error", "Method not allowed"));
            }
        });
        server.createContext("/api/v1/venues", ex -> {
            String method = ex.getRequestMethod();
            String path = ex.getRequestURI().getPath();
            if ("POST".equals(method) && path.endsWith("/cycle")) {
                String id = path.substring("/api/v1/venues/".length(), path.length() - "/cycle".length());
                handleJson(ex, () -> service.cycleVenueStatus(id));
                return;
            }
            String id = tailId(path, "/api/v1/venues");
            if ("GET".equals(method)) {
                handleJson(ex, service::listVenues);
            } else if ("POST".equals(method)) {
                handleJson(ex, () -> service.addVenue(GSON.fromJson(readBody(ex), Venue.class)));
            } else if ("DELETE".equals(method) && id != null) {
                handleJson(ex, () -> {
                    service.deleteVenue(id);
                    return Map.of("deleted", id);
                });
            } else {
                sendJson(ex, 405, Map.of("error", "Method not allowed"));
            }
        });
        server.createContext("/api/v1/matches", ex -> {
            String method = ex.getRequestMethod();
            String path = ex.getRequestURI().getPath();
            if ("GET".equals(method)) {
                handleJson(ex, service::listMatches);
            } else if ("POST".equals(method) && path.endsWith("/smart-schedule")) {
                handleJson(ex, () -> {
                    @SuppressWarnings("unchecked")
                    Map<String, String> body = GSON.fromJson(readBody(ex), Map.class);
                    return service.generateSmartFixtures(body.get("tournamentId"), body.get("startDate"), body.get("venueId"));
                });
            } else if ("POST".equals(method) && path.endsWith("/score")) {
                String id = path.substring("/api/v1/matches/".length(), path.length() - "/score".length());
                handleJson(ex, () -> {
                    ScoreReq req = GSON.fromJson(readBody(ex), ScoreReq.class);
                    return service.adjustScore(id, req.side, req.delta);
                });
            } else if ("POST".equals(method) && path.endsWith("/start")) {
                String id = path.substring("/api/v1/matches/".length(), path.length() - "/start".length());
                handleJson(ex, () -> service.startMatch(id));
            } else if ("POST".equals(method) && path.endsWith("/next-period")) {
                String id = path.substring("/api/v1/matches/".length(), path.length() - "/next-period".length());
                handleJson(ex, () -> service.nextPeriod(id));
            } else if ("POST".equals(method) && path.endsWith("/finalize")) {
                String id = path.substring("/api/v1/matches/".length(), path.length() - "/finalize".length());
                handleJson(ex, () -> service.finalizeMatch(id));
            } else if ("POST".equals(method) && path.endsWith("/events")) {
                String id = path.substring("/api/v1/matches/".length(), path.length() - "/events".length());
                handleJson(ex, () -> {
                    @SuppressWarnings("unchecked")
                    Map<String, String> body = GSON.fromJson(readBody(ex), Map.class);
                    return service.addMatchEvent(id, body.get("text"));
                });
            } else if ("POST".equals(method)) {
                handleJson(ex, () -> service.scheduleMatch(GSON.fromJson(readBody(ex), MatchFixture.class)));
            } else {
                sendJson(ex, 405, Map.of("error", "Method not allowed"));
            }
        });
        server.createContext("/api/v1/sports", ex -> {
            if ("GET".equals(ex.getRequestMethod())) {
                handleJson(ex, service::listSports);
            } else if ("POST".equals(ex.getRequestMethod())) {
                handleJson(ex, () -> {
                    SportReq req = GSON.fromJson(readBody(ex), SportReq.class);
                    return service.addCustomSport(req.name, req.scoreUnit, req.increments);
                });
            } else {
                sendJson(ex, 405, Map.of("error", "Method not allowed"));
            }
        });
        server.createContext("/api/v1/standings", ex -> {
            String query = ex.getRequestURI().getQuery();
            String tid = queryParam(query, "tournamentId", "All");
            String sortBy = queryParam(query, "sortBy", "points");
            String sortDir = queryParam(query, "sortDir", "desc");
            handleJson(ex, () -> service.computeStandings(tid, sortBy, sortDir));
        });
        server.createContext("/api/v1/settings", ex -> {
            if ("GET".equals(ex.getRequestMethod())) {
                handleJson(ex, service::getSettings);
            } else if ("POST".equals(ex.getRequestMethod()) || "PUT".equals(ex.getRequestMethod())) {
                handleJson(ex, () -> service.updateSettings(GSON.fromJson(readBody(ex), AppSettings.class)));
            } else {
                sendJson(ex, 405, Map.of("error", "Method not allowed"));
            }
        });
        server.createContext("/api/v1/notifications/read-all", ex -> handleJson(ex, () -> {
            service.markAllNotificationsRead();
            return Map.of("ok", true);
        }));
        server.createContext("/api/v1/undo", ex -> handleJson(ex, service::undoLastAction));
        server.createContext("/api/v1/reset", ex -> handleJson(ex, service::resetDemo));
        server.createContext("/api/v1/import", ex -> handleJson(ex, () -> service.importWorkspaceJson(readBody(ex))));
        server.createContext("/", ex -> {
            try (InputStream in = ArenaHttpServer.class.getResourceAsStream("/web/index.html")) {
                if (in == null) {
                    sendBytes(ex, 200, "text/plain; charset=utf-8", "ARENA X Java REST API active on /api/v1/workspace".getBytes(StandardCharsets.UTF_8));
                    return;
                }
                sendBytes(ex, 200, "text/html; charset=utf-8", in.readAllBytes());
            }
        });
    }

    @FunctionalInterface
    private interface SupplierWithError<T> {
        T get() throws Exception;
    }

    private <T> void handleJson(HttpExchange ex, SupplierWithError<T> action) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(ex.getRequestMethod())) {
            ex.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            ex.getResponseHeaders().add("Access-Control-Allow-Methods", "GET,POST,PUT,DELETE,OPTIONS");
            ex.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");
            ex.sendResponseHeaders(204, -1);
            return;
        }
        try {
            Object res = action.get();
            sendJson(ex, 200, res);
        } catch (ValidationException ve) {
            sendJson(ex, 400, Map.of("error", ve.getMessage()));
        } catch (AuthorizationException ae) {
            sendJson(ex, 403, Map.of("error", ae.getMessage()));
        } catch (Exception e) {
            sendJson(ex, 500, Map.of("error", e.getMessage() == null ? "Internal error" : e.getMessage()));
        }
    }

    private void sendJson(HttpExchange ex, int status, Object payload) throws IOException {
        byte[] bytes = GSON.toJson(payload).getBytes(StandardCharsets.UTF_8);
        sendBytes(ex, status, "application/json; charset=utf-8", bytes);
    }

    private void sendBytes(HttpExchange ex, int status, String contentType, byte[] bytes) throws IOException {
        ex.getResponseHeaders().set("Content-Type", contentType);
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String readBody(HttpExchange ex) throws IOException {
        try (InputStream is = ex.getRequestBody()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static String tailId(String path, String prefix) {
        if (path == null || !path.startsWith(prefix + "/")) return null;
        String tail = path.substring(prefix.length() + 1);
        int slash = tail.indexOf('/');
        return slash >= 0 ? tail.substring(0, slash) : tail;
    }

    private static String queryParam(String query, String key, String fallback) {
        if (query == null) return fallback;
        for (String pair : query.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0 && key.equals(pair.substring(0, eq))) {
                return java.net.URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
            }
        }
        return fallback;
    }

    private static class ScoreReq {
        String side;
        int delta;
    }

    private static class SportReq {
        String name;
        String scoreUnit;
        List<Integer> increments;
    }
}
