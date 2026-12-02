package dev.zukisa.taxiroutes.web;

import dev.zukisa.taxiroutes.ds.LruCache;
import dev.zukisa.taxiroutes.ds.Trie;
import dev.zukisa.taxiroutes.graph.RoutePlanner;
import dev.zukisa.taxiroutes.graph.TransitGraph;
import dev.zukisa.taxiroutes.model.Route;
import dev.zukisa.taxiroutes.model.Stop;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Application logic behind the HTTP API: autocomplete, route planning and caching. */
public final class RouteService {

    private final TransitGraph graph;
    private final RoutePlanner planner;
    private final Trie<Stop> stopIndex = new Trie<>();
    private final LruCache<String, Optional<RoutePlanner.Trip>> cache;
    private final java.util.concurrent.atomic.AtomicLong tripsPlanned = new java.util.concurrent.atomic.AtomicLong();

    public RouteService(TransitGraph graph, int cacheSize) {
        this.graph = graph;
        this.planner = new RoutePlanner(graph);
        this.cache = new LruCache<>(cacheSize);
        for (Stop s : graph.stops()) {
            stopIndex.insertAllWords(s.name(), s);
            stopIndex.insertAllWords(s.area(), s);
            stopIndex.insert(s.id(), s);
        }
    }

    public List<Map<String, Object>> autocomplete(String prefix, int limit) {
        List<Stop> found = prefix == null || prefix.isBlank()
                ? graph.stops()
                : stopIndex.startsWith(prefix, limit, Comparator.comparing(Stop::name));
        List<Map<String, Object>> out = new ArrayList<>();
        for (Stop s : found.subList(0, Math.min(limit, found.size()))) out.add(stopJson(s));
        return out;
    }

    public Map<String, Object> plan(String from, String to, RoutePlanner.Goal goal) {
        tripsPlanned.incrementAndGet();
        String key = from + "|" + to + "|" + goal;
        Optional<RoutePlanner.Trip> trip = cache.get(key);
        boolean cached = trip != null;
        if (!cached) {
            trip = planner.plan(from, to, goal);
            cache.put(key, trip);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("from", stopJson(graph.stop(from)));
        out.put("to", stopJson(graph.stop(to)));
        out.put("goal", goal.name().toLowerCase());
        out.put("cached", cached);
        if (trip.isEmpty()) {
            out.put("found", false);
            return out;
        }
        RoutePlanner.Trip t = trip.get();
        out.put("found", true);
        out.put("totalMinutes", t.totalMinutes());
        out.put("totalFare", t.totalFare());
        out.put("taxis", t.taxis());
        out.put("waitMinutes", t.waitMinutes());
        out.put("statesExplored", t.statesExplored());
        List<Map<String, Object>> rides = new ArrayList<>();
        for (RoutePlanner.Ride r : t.rides()) {
            Map<String, Object> ride = new LinkedHashMap<>();
            ride.put("routeId", r.routeId());
            ride.put("routeName", r.routeName());
            ride.put("fare", r.fareRands());
            ride.put("minutes", r.minutes());
            List<Map<String, Object>> stops = new ArrayList<>();
            for (String id : r.stops()) stops.add(stopJson(graph.stop(id)));
            ride.put("stops", stops);
            rides.add(ride);
        }
        out.put("rides", rides);
        return out;
    }

    /** Plan the same trip for every goal, so the dashboard can compare the options side by side. */
    public Map<String, Object> compare(String from, String to) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("from", stopJson(graph.stop(from)));
        out.put("to", stopJson(graph.stop(to)));
        Map<String, Object> options = new LinkedHashMap<>();
        for (RoutePlanner.Goal goal : RoutePlanner.Goal.values()) {
            options.put(goal.name().toLowerCase(), plan(from, to, goal));
        }
        out.put("options", options);
        return out;
    }

    /**
     * Recent searches, most recent first, read straight from the LRU cache's recency
     * order (its doubly linked list). Each from/to pair appears once.
     */
    public List<Map<String, Object>> recent(int limit) {
        List<Map<String, Object>> out = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (String key : cache.keysByRecency()) {
            String[] parts = key.split("\\|");
            if (parts.length != 3 || parts[0].equals(parts[1]) || !seen.add(parts[0] + "|" + parts[1])) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("from", stopJson(graph.stop(parts[0])));
            m.put("to", stopJson(graph.stop(parts[1])));
            out.add(m);
            if (out.size() == limit) break;
        }
        return out;
    }

    public Map<String, Object> network() {
        List<Map<String, Object>> routes = new ArrayList<>();
        for (Route r : graph.routes()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.id());
            m.put("name", r.name());
            m.put("fare", r.fareRands());
            m.put("minutes", r.minutes().stream().mapToInt(Integer::intValue).sum());
            m.put("stops", r.stops());
            routes.add(m);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("stops", autocomplete(null, Integer.MAX_VALUE));
        out.put("routes", routes);
        return out;
    }

    public Map<String, Object> stats() {
        LruCache.Stats s = cache.stats();
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("size", s.size());
        c.put("capacity", s.capacity());
        c.put("hits", s.hits());
        c.put("misses", s.misses());
        c.put("evictions", s.evictions());
        c.put("hitRate", Math.round(s.hitRate() * 1000) / 1000.0);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("stops", graph.stopCount());
        out.put("routes", graph.routes().size());
        out.put("edges", graph.edgeCount());
        out.put("trieKeys", stopIndex.keyCount());
        out.put("tripsPlanned", tripsPlanned.get());
        out.put("cache", c);
        return out;
    }

    public boolean hasStop(String id) {
        return graph.hasStop(id);
    }

    private static Map<String, Object> stopJson(Stop s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.id());
        m.put("name", s.name());
        m.put("area", s.area());
        m.put("lat", s.lat());
        m.put("lon", s.lon());
        return m;
    }
}
