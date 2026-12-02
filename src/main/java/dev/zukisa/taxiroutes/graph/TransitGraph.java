package dev.zukisa.taxiroutes.graph;

import dev.zukisa.taxiroutes.ds.HashTable;
import dev.zukisa.taxiroutes.model.Route;
import dev.zukisa.taxiroutes.model.Stop;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A directed, weighted multigraph stored as adjacency lists.
 *
 * <p>Vertices are stops. Each taxi route adds an edge in both directions between
 * consecutive stops, labelled with the route, so two stops can be joined by several
 * edges (one per route). Lookups use our own {@link HashTable}: O(1) to find a
 * stop's neighbours, O(V + E) memory.
 */
public final class TransitGraph {

    /** One hop on one route. */
    public record Edge(String from, String to, String routeId, int minutes) {}

    private final HashTable<String, Stop> stops = new HashTable<>();
    private final HashTable<String, Route> routes = new HashTable<>();
    private final HashTable<String, List<Edge>> adjacency = new HashTable<>();
    private int edgeCount;

    public void addStop(Stop stop) {
        if (stops.put(stop.id(), stop) != null) throw new IllegalArgumentException("duplicate stop " + stop.id());
        adjacency.put(stop.id(), new ArrayList<>());
    }

    public void addRoute(Route route) {
        if (routes.containsKey(route.id())) throw new IllegalArgumentException("duplicate route " + route.id());
        for (String s : route.stops()) {
            if (!stops.containsKey(s)) throw new IllegalArgumentException(route.id() + " uses unknown stop " + s);
        }
        routes.put(route.id(), route);
        for (int i = 0; i < route.minutes().size(); i++) {
            String a = route.stops().get(i), b = route.stops().get(i + 1);
            int m = route.minutes().get(i);
            if (m <= 0) throw new IllegalArgumentException(route.id() + ": travel time must be positive");
            adjacency.get(a).add(new Edge(a, b, route.id(), m));
            adjacency.get(b).add(new Edge(b, a, route.id(), m));
            edgeCount += 2;
        }
    }

    public List<Edge> edgesFrom(String stopId) {
        List<Edge> edges = adjacency.get(stopId);
        return edges == null ? List.of() : Collections.unmodifiableList(edges);
    }

    public Stop stop(String id) {
        return stops.get(id);
    }

    public Route route(String id) {
        return routes.get(id);
    }

    public boolean hasStop(String id) {
        return stops.containsKey(id);
    }

    public List<Stop> stops() {
        List<Stop> all = stops.values();
        all.sort((a, b) -> a.name().compareTo(b.name()));
        return all;
    }

    public List<Route> routes() {
        List<Route> all = routes.values();
        all.sort((a, b) -> a.id().compareTo(b.id()));
        return all;
    }

    public int stopCount() {
        return stops.size();
    }

    public int edgeCount() {
        return edgeCount;
    }
}
