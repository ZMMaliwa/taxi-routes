package dev.zukisa.taxiroutes.web;

import dev.zukisa.taxiroutes.graph.NetworkLoader;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.*;

class ServerTest {

    private Server server;
    private final HttpClient client = HttpClient.newHttpClient();

    @BeforeEach
    void start() throws Exception {
        server = new Server(new RouteService(NetworkLoader.loadDefault(), 8), 0); // port 0 = any free port
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop();
    }

    private HttpResponse<String> get(String path) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + server.port() + path)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void health() throws Exception {
        HttpResponse<String> r = get("/api/health");
        assertEquals(200, r.statusCode());
        assertEquals("{\"ok\":true}", r.body());
    }

    @Test
    void autocompleteUsesTheTrie() throws Exception {
        String body = get("/api/stops?q=khay").body();
        assertTrue(body.contains("\"id\":\"khayelitsha\""));
        assertFalse(body.contains("bellville"));
        assertTrue(get("/api/stops?q=flats&limit=50").body().contains("gugulethu")); // matches by area too
    }

    @Test
    void routeIsPlannedAndThenServedFromTheCache() throws Exception {
        String first = get("/api/route?from=bellville&to=mowbray&goal=cheapest").body();
        assertTrue(first.contains("\"found\":true"));
        assertTrue(first.contains("\"totalFare\":36"));
        assertTrue(first.contains("\"cached\":false"));
        String second = get("/api/route?from=bellville&to=mowbray&goal=cheapest").body();
        assertTrue(second.contains("\"cached\":true"));
        assertTrue(get("/api/stats").body().contains("\"hits\":1"));
    }

    @Test
    void badRequestsGetClearErrors() throws Exception {
        assertEquals(400, get("/api/route?from=bellville").statusCode());
        assertEquals(404, get("/api/route?from=bellville&to=atlantis").statusCode());
        assertEquals(400, get("/api/route?from=bellville&to=cbd&goal=teleport").statusCode());
        assertEquals(404, get("/nope").statusCode());
    }

    @Test
    void servesThePage() throws Exception {
        HttpResponse<String> r = get("/");
        assertEquals(200, r.statusCode());
        assertTrue(r.body().contains("Cape Town Taxi Route Planner"));
        assertTrue(get("/api/network").body().contains("\"routes\""));
    }

    @Test
    void compareReturnsAllThreeOptions() throws Exception {
        String body = get("/api/compare?from=bellville&to=mowbray").body();
        assertTrue(body.contains("\"fastest\":{"));
        assertTrue(body.contains("\"cheapest\":{"));
        assertTrue(body.contains("\"fewest_taxis\":{"));
        assertTrue(body.contains("\"totalMinutes\":66"));
        assertTrue(body.contains("\"totalFare\":36"));
        assertEquals(400, get("/api/compare?from=bellville").statusCode());
        assertEquals(404, get("/api/compare?from=bellville&to=atlantis").statusCode());
    }

    @Test
    void recentSearchesComeFromTheCacheMostRecentFirst() throws Exception {
        assertEquals("[]", get("/api/recent").body());
        get("/api/route?from=langa&to=wynberg");
        get("/api/compare?from=bellville&to=mowbray");
        String body = get("/api/recent").body();
        assertTrue(body.indexOf("bellville") < body.indexOf("langa"), body);
        assertEquals(1, body.split("\"mowbray\"").length - 1, "each pair is listed once");
        assertTrue(get("/api/stats").body().contains("\"tripsPlanned\":4"));
    }

    @Test
    void servesThePageAndStylesheetButNothingElseFromStatic() throws Exception {
        HttpResponse<String> page = get("/");
        assertEquals(200, page.statusCode());
        assertTrue(page.headers().firstValue("Content-Type").orElse("").startsWith("text/html"));
        HttpResponse<String> css = get("/premium.css");
        assertEquals(200, css.statusCode());
        assertTrue(css.headers().firstValue("Content-Type").orElse("").startsWith("text/css"));
        assertEquals(404, get("/data/stops.csv").statusCode());
        assertEquals(404, get("/static/index.html").statusCode());
    }
}
