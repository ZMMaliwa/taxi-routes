package dev.zukisa.taxiroutes.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.zukisa.taxiroutes.graph.RoutePlanner;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** HTTP API and static page, on the JDK's built-in server. */
public final class Server {

    private final HttpServer http;
    private final RouteService service;
    private final ExecutorService workers;

    public Server(RouteService service, int port) throws IOException {
        this.service = service;
        this.http = HttpServer.create(new InetSocketAddress(port), 0);
        // Daemon worker threads, shut down in stop(), so a stopped server never keeps the JVM alive.
        this.workers = Executors.newFixedThreadPool(4, r -> {
            Thread t = new Thread(r, "http-worker");
            t.setDaemon(true);
            return t;
        });
        http.setExecutor(workers);
        http.createContext("/api/health", ex -> json(ex, 200, Map.of("ok", true)));
        http.createContext("/api/stops", this::stops);
        http.createContext("/api/network", ex -> json(ex, 200, service.network()));
        http.createContext("/api/route", this::route);
        http.createContext("/api/compare", this::compare);
        http.createContext("/api/recent", ex -> json(ex, 200, service.recent(parseLimit(query(ex).get("limit")))));
        http.createContext("/api/stats", ex -> json(ex, 200, service.stats()));
        http.createContext("/", this::staticPage);
    }

    public void start() {
        http.start();
    }

    public void stop() {
        http.stop(0);
        workers.shutdownNow();
    }

    public int port() {
        return http.getAddress().getPort();
    }

    private void stops(HttpExchange ex) throws IOException {
        Map<String, String> q = query(ex);
        json(ex, 200, service.autocomplete(q.get("q"), parseLimit(q.get("limit"))));
    }

    private void route(HttpExchange ex) throws IOException {
        Map<String, String> q = query(ex);
        String from = q.get("from"), to = q.get("to");
        if (from == null || to == null) {
            json(ex, 400, Map.of("error", "Pass both 'from' and 'to' stop ids."));
            return;
        }
        if (!service.hasStop(from) || !service.hasStop(to)) {
            json(ex, 404, Map.of("error", "Unknown stop id."));
            return;
        }
        try {
            json(ex, 200, service.plan(from, to, RoutePlanner.Goal.parse(q.get("goal"))));
        } catch (IllegalArgumentException e) {
            json(ex, 400, Map.of("error", e.getMessage()));
        }
    }

    private void compare(HttpExchange ex) throws IOException {
        Map<String, String> q = query(ex);
        String from = q.get("from"), to = q.get("to");
        if (from == null || to == null) {
            json(ex, 400, Map.of("error", "Pass both 'from' and 'to' stop ids."));
        } else if (!service.hasStop(from) || !service.hasStop(to)) {
            json(ex, 404, Map.of("error", "Unknown stop id."));
        } else {
            json(ex, 200, service.compare(from, to));
        }
    }

    /** The only files served from /static: an explicit allowlist, so no path can escape it. */
    private static final Map<String, String[]> STATIC_FILES = Map.of(
            "/", new String[] {"/static/index.html", "text/html; charset=utf-8"},
            "/index.html", new String[] {"/static/index.html", "text/html; charset=utf-8"},
            "/premium.css", new String[] {"/static/premium.css", "text/css; charset=utf-8"});

    private void staticPage(HttpExchange ex) throws IOException {
        String[] file = STATIC_FILES.get(ex.getRequestURI().getPath());
        if (file == null) {
            send(ex, 404, "text/plain; charset=utf-8", "Not found".getBytes(StandardCharsets.UTF_8));
            return;
        }
        try (InputStream in = Server.class.getResourceAsStream(file[0])) {
            if (in == null) throw new IOException(file[0] + " missing");
            send(ex, 200, file[1], in.readAllBytes());
        }
    }

    private static int parseLimit(String s) {
        try {
            return s == null ? 8 : Math.max(1, Math.min(50, Integer.parseInt(s)));
        } catch (NumberFormatException e) {
            return 8;
        }
    }

    static Map<String, String> query(HttpExchange ex) {
        Map<String, String> out = new HashMap<>();
        String raw = ex.getRequestURI().getRawQuery();
        if (raw == null) return out;
        for (String pair : raw.split("&")) {
            int eq = pair.indexOf('=');
            if (eq < 0) continue;
            out.put(URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8),
                    URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8));
        }
        return out;
    }

    private static void json(HttpExchange ex, int status, Object body) throws IOException {
        send(ex, status, "application/json; charset=utf-8", Json.write(body).getBytes(StandardCharsets.UTF_8));
    }

    private static void send(HttpExchange ex, int status, String type, byte[] body) throws IOException {
        if (!"GET".equals(ex.getRequestMethod()) && !"HEAD".equals(ex.getRequestMethod())) {
            status = 405;
            body = "{\"error\":\"Only GET is supported.\"}".getBytes(StandardCharsets.UTF_8);
            type = "application/json; charset=utf-8";
        }
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        boolean head = "HEAD".equals(ex.getRequestMethod());
        ex.sendResponseHeaders(status, head ? -1 : body.length);
        if (!head) {
            try (OutputStream out = ex.getResponseBody()) {
                out.write(body);
            }
        }
        ex.close();
    }
}
