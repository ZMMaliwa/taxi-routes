package dev.zukisa.taxiroutes.graph;

import dev.zukisa.taxiroutes.ds.HashTable;
import dev.zukisa.taxiroutes.ds.MinHeap;
import dev.zukisa.taxiroutes.model.Route;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Finds the best trip between two stops with Dijkstra's algorithm.
 *
 * <p>The search runs over <em>states</em> {@code (stop, route you are on)} rather than
 * just stops, because what a step costs depends on whether you stay in the same taxi:
 * <ul>
 *   <li>staying on the same route costs only the travel minutes;</li>
 *   <li>boarding a new taxi also costs a wait at the rank and a new fare.</li>
 * </ul>
 * With S stops, R routes and E edges there are at most S·R states, and the run time
 * is O((S·R + E·R) log(S·R)) using the indexed {@link MinHeap}.
 */
public final class RoutePlanner {

    /** What to minimise. */
    public enum Goal {
        FASTEST, CHEAPEST, FEWEST_TAXIS;

        public static Goal parse(String s) {
            if (s == null || s.isBlank()) return FASTEST;
            return switch (s.trim().toLowerCase()) {
                case "fastest", "time" -> FASTEST;
                case "cheapest", "fare" -> CHEAPEST;
                case "fewest", "fewest_taxis", "transfers" -> FEWEST_TAXIS;
                default -> throw new IllegalArgumentException("Unknown goal: " + s + " (use fastest, cheapest or fewest)");
            };
        }
    }

    /** One taxi ride: board at {@code from}, ride through {@code stops}, get off at {@code to}. */
    public record Ride(String routeId, String routeName, List<String> stops, int minutes, int fareRands) {
        public String from() { return stops.get(0); }
        public String to() { return stops.get(stops.size() - 1); }
    }

    public record Trip(List<Ride> rides, int totalMinutes, int totalFare, int waitMinutes, int statesExplored) {
        public int taxis() { return rides.size(); }
    }

    /** Average wait at a rank each time you board a taxi. */
    public static final int WAIT_MINUTES = 8;

    private final TransitGraph graph;

    public RoutePlanner(TransitGraph graph) {
        this.graph = graph;
    }

    private record State(String stop, String route) {}

    private record Label(int minutes, int fare, int taxis, State previous, TransitGraph.Edge via) {}

    private static double cost(Goal goal, int minutes, int fare, int taxis) {
        // Primary objective, with the others as tie-breakers.
        return switch (goal) {
            case FASTEST -> minutes + fare / 1000.0;
            case CHEAPEST -> fare * 1000.0 + minutes;
            case FEWEST_TAXIS -> taxis * 100_000.0 + minutes + fare / 1000.0;
        };
    }

    public Optional<Trip> plan(String from, String to, Goal goal) {
        if (!graph.hasStop(from)) throw new IllegalArgumentException("Unknown stop: " + from);
        if (!graph.hasStop(to)) throw new IllegalArgumentException("Unknown stop: " + to);
        if (from.equals(to)) return Optional.of(new Trip(List.of(), 0, 0, 0, 0));

        HashTable<State, Label> best = new HashTable<>();
        HashTable<State, Boolean> settled = new HashTable<>();
        MinHeap<State> queue = new MinHeap<>();

        State start = new State(from, null);
        best.put(start, new Label(0, 0, 0, null, null));
        queue.push(start, 0);
        int explored = 0;

        while (!queue.isEmpty()) {
            State current = queue.pop();
            settled.put(current, true);
            explored++;
            Label label = best.get(current);

            if (current.stop().equals(to)) {
                return Optional.of(buildTrip(current, best, explored));
            }

            for (TransitGraph.Edge edge : graph.edgesFrom(current.stop())) {
                boolean boarding = !edge.routeId().equals(current.route());
                Route route = graph.route(edge.routeId());
                int minutes = label.minutes() + edge.minutes() + (boarding ? WAIT_MINUTES : 0);
                int fare = label.fare() + (boarding ? route.fareRands() : 0);
                int taxis = label.taxis() + (boarding ? 1 : 0);

                State next = new State(edge.to(), edge.routeId());
                if (settled.containsKey(next)) continue;
                double newCost = cost(goal, minutes, fare, taxis);
                Label old = best.get(next);
                if (old == null || newCost < cost(goal, old.minutes(), old.fare(), old.taxis())) {
                    best.put(next, new Label(minutes, fare, taxis, current, edge));
                    queue.pushOrDecrease(next, newCost);
                }
            }
        }
        return Optional.empty(); // the stops are not connected
    }

    /** Walk the predecessor links back from the goal, then group hops into rides. */
    private Trip buildTrip(State goalState, HashTable<State, Label> best, int explored) {
        List<TransitGraph.Edge> hops = new ArrayList<>();
        for (State s = goalState; best.get(s).via() != null; s = best.get(s).previous()) {
            hops.add(best.get(s).via());
        }
        Collections.reverse(hops);

        List<Ride> rides = new ArrayList<>();
        List<String> stops = new ArrayList<>();
        String routeId = null;
        int minutes = 0;
        for (TransitGraph.Edge hop : hops) {
            if (!hop.routeId().equals(routeId)) {
                if (routeId != null) rides.add(ride(routeId, stops, minutes));
                routeId = hop.routeId();
                stops = new ArrayList<>(List.of(hop.from()));
                minutes = 0;
            }
            stops.add(hop.to());
            minutes += hop.minutes();
        }
        rides.add(ride(routeId, stops, minutes));

        Label end = best.get(goalState);
        int waits = rides.size() * WAIT_MINUTES;
        return new Trip(List.copyOf(rides), end.minutes(), end.fare(), waits, explored);
    }

    private Ride ride(String routeId, List<String> stops, int minutes) {
        Route r = graph.route(routeId);
        return new Ride(routeId, r.name(), List.copyOf(stops), minutes, r.fareRands());
    }

    /**
     * Breadth-first search over stops: every stop reachable from {@code from}, with the
     * fewest hops to reach it. O(V + E). Used to report which stops a network can reach.
     */
    public HashTable<String, Integer> reachable(String from) {
        HashTable<String, Integer> depth = new HashTable<>();
        java.util.ArrayDeque<String> queue = new java.util.ArrayDeque<>();
        depth.put(from, 0);
        queue.add(from);
        while (!queue.isEmpty()) {
            String s = queue.poll();
            for (TransitGraph.Edge e : graph.edgesFrom(s)) {
                if (!depth.containsKey(e.to())) {
                    depth.put(e.to(), depth.get(s) + 1);
                    queue.add(e.to());
                }
            }
        }
        return depth;
    }
}
