package dev.zukisa.taxiroutes.graph;

import dev.zukisa.taxiroutes.graph.RoutePlanner.Goal;
import dev.zukisa.taxiroutes.graph.RoutePlanner.Trip;
import dev.zukisa.taxiroutes.model.Route;
import dev.zukisa.taxiroutes.model.Stop;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RoutePlannerTest {

    /**
     * A small network where the goals disagree:
     *   express A–D: R30, 3 stops, no change needed
     *   locals   A–B (R10) and B–D (R10): cheaper but needs a change
     */
    private static TransitGraph smallNetwork() {
        TransitGraph g = new TransitGraph();
        for (String id : List.of("A", "B", "C", "D", "E")) g.addStop(new Stop(id, "Stop " + id, "Test", 0, 0));
        g.addRoute(new Route("express", "Express", 30, List.of("A", "C", "D"), List.of(20, 20)));
        g.addRoute(new Route("local1", "Local 1", 10, List.of("A", "B"), List.of(10)));
        g.addRoute(new Route("local2", "Local 2", 10, List.of("B", "D"), List.of(10)));
        return g;
    }

    @Test
    void fastestPrefersLessTimeEvenWithAChange() {
        Trip t = new RoutePlanner(smallNetwork()).plan("A", "D", Goal.FASTEST).orElseThrow();
        // locals: 10 + 10 + two waits (16) = 36 min; express: 40 + one wait (8) = 48 min
        assertEquals(36, t.totalMinutes());
        assertEquals(2, t.taxis());
        assertEquals(20, t.totalFare());
    }

    @Test
    void fewestTaxisTakesTheExpress() {
        Trip t = new RoutePlanner(smallNetwork()).plan("A", "D", Goal.FEWEST_TAXIS).orElseThrow();
        assertEquals(1, t.taxis());
        assertEquals("express", t.rides().get(0).routeId());
        assertEquals(List.of("A", "C", "D"), t.rides().get(0).stops());
        assertEquals(48, t.totalMinutes());
    }

    @Test
    void fareIsPaidPerTaxiNotPerStop() {
        Trip t = new RoutePlanner(smallNetwork()).plan("A", "D", Goal.CHEAPEST).orElseThrow();
        assertEquals(20, t.totalFare()); // two locals beat one R30 express, even though express has 2 hops
    }

    @Test
    void ridesGroupConsecutiveHopsOnTheSameRoute() {
        Trip t = new RoutePlanner(smallNetwork()).plan("C", "A", Goal.FASTEST).orElseThrow();
        assertEquals(1, t.rides().size());
        assertEquals(List.of("C", "A"), t.rides().get(0).stops());
    }

    @Test
    void disconnectedStopsHaveNoTrip() {
        assertTrue(new RoutePlanner(smallNetwork()).plan("A", "E", Goal.FASTEST).isEmpty());
    }

    @Test
    void sameStopIsAnEmptyTrip() {
        Trip t = new RoutePlanner(smallNetwork()).plan("B", "B", Goal.FASTEST).orElseThrow();
        assertEquals(0, t.taxis());
    }

    @Test
    void unknownStopsAreRejected() {
        RoutePlanner p = new RoutePlanner(smallNetwork());
        assertThrows(IllegalArgumentException.class, () -> p.plan("A", "nowhere", Goal.FASTEST));
    }

    @Test
    void goalParsing() {
        assertEquals(Goal.CHEAPEST, Goal.parse("cheapest"));
        assertEquals(Goal.FEWEST_TAXIS, Goal.parse("fewest"));
        assertEquals(Goal.FASTEST, Goal.parse(null));
        assertThrows(IllegalArgumentException.class, () -> Goal.parse("teleport"));
    }

    @Test
    void breadthFirstSearchFindsEveryReachableStop() {
        var depth = new RoutePlanner(smallNetwork()).reachable("A");
        assertEquals(4, depth.size()); // A, B, C, D (E is isolated)
        assertEquals(2, depth.get("D"));
        assertFalse(depth.containsKey("E"));
    }

    // ---- the real Cape Town sample network ----

    @Test
    void sampleNetworkLoadsAndIsFullyConnected() {
        TransitGraph g = NetworkLoader.loadDefault();
        assertEquals(26, g.stopCount());
        assertEquals(26, new RoutePlanner(g).reachable("cbd").size());
    }

    @Test
    void bellvilleToMowbrayShowsTheTradeOff() {
        RoutePlanner p = new RoutePlanner(NetworkLoader.loadDefault());
        Trip fastest = p.plan("bellville", "mowbray", Goal.FASTEST).orElseThrow();
        Trip cheapest = p.plan("bellville", "mowbray", Goal.CHEAPEST).orElseThrow();
        assertTrue(fastest.totalMinutes() < cheapest.totalMinutes());
        assertTrue(cheapest.totalFare() < fastest.totalFare());
        assertEquals(66, fastest.totalMinutes());
        assertEquals(36, cheapest.totalFare());
    }

    @Test
    void everyPairOfStopsHasATripWhoseRidesLineUp() {
        TransitGraph g = NetworkLoader.loadDefault();
        RoutePlanner p = new RoutePlanner(g);
        for (Stop a : g.stops()) {
            for (Stop b : g.stops()) {
                for (Goal goal : Goal.values()) {
                    Trip t = p.plan(a.id(), b.id(), goal).orElseThrow();
                    if (a.equals(b)) continue;
                    assertEquals(a.id(), t.rides().get(0).from());
                    assertEquals(b.id(), t.rides().get(t.rides().size() - 1).to());
                    for (int i = 1; i < t.rides().size(); i++) {
                        assertEquals(t.rides().get(i - 1).to(), t.rides().get(i).from(), "rides must connect");
                        assertNotEquals(t.rides().get(i - 1).routeId(), t.rides().get(i).routeId());
                    }
                }
            }
        }
    }

    @Test
    void badRouteDataIsRejected() {
        TransitGraph g = new TransitGraph();
        g.addStop(new Stop("A", "A", "", 0, 0));
        assertThrows(IllegalArgumentException.class, () -> g.addStop(new Stop("A", "A", "", 0, 0)));
        assertThrows(IllegalArgumentException.class,
                () -> g.addRoute(new Route("r", "R", 10, List.of("A", "Z"), List.of(5))));
        assertThrows(IllegalArgumentException.class,
                () -> new Route("r", "R", 10, List.of("A"), List.of()));
    }
}
