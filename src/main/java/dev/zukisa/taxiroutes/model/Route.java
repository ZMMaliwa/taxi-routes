package dev.zukisa.taxiroutes.model;

import java.util.List;

/**
 * A minibus-taxi route: an ordered list of stops with travel minutes between
 * neighbours, and one fare paid per boarding (as with real minibus taxis, where
 * you pay once per taxi, not per stop).
 *
 * @param minutes minutes[i] is the travel time from stops[i] to stops[i + 1]
 */
public record Route(String id, String name, int fareRands, List<String> stops, List<Integer> minutes) {
    public Route {
        if (stops.size() < 2) throw new IllegalArgumentException(id + ": a route needs at least two stops");
        if (minutes.size() != stops.size() - 1) throw new IllegalArgumentException(id + ": need one time per hop");
        stops = List.copyOf(stops);
        minutes = List.copyOf(minutes);
    }
}
