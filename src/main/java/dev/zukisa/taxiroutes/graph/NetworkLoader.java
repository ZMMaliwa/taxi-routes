package dev.zukisa.taxiroutes.graph;

import dev.zukisa.taxiroutes.model.Route;
import dev.zukisa.taxiroutes.model.Stop;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Reads stops.csv and routes.csv (from the classpath) into a {@link TransitGraph}. */
public final class NetworkLoader {

    private NetworkLoader() {}

    public static TransitGraph loadDefault() {
        return load(resource("/data/stops.csv"), resource("/data/routes.csv"));
    }

    private static InputStream resource(String path) {
        InputStream in = NetworkLoader.class.getResourceAsStream(path);
        if (in == null) throw new IllegalStateException("Missing resource " + path);
        return in;
    }

    public static TransitGraph load(InputStream stopsCsv, InputStream routesCsv) {
        TransitGraph graph = new TransitGraph();
        for (String[] f : rows(stopsCsv, 5)) {
            graph.addStop(new Stop(f[0], f[1], f[2], Double.parseDouble(f[3]), Double.parseDouble(f[4])));
        }
        for (String[] f : rows(routesCsv, 4)) {
            List<String> stops = new ArrayList<>();
            List<Integer> minutes = new ArrayList<>();
            String[] hops = f[3].split("\\|");
            for (int i = 0; i < hops.length; i++) {
                String[] parts = hops[i].split(":");
                stops.add(parts[0].trim());
                if (i > 0) minutes.add(Integer.parseInt(parts[1].trim()));
            }
            graph.addRoute(new Route(f[0], f[1], Integer.parseInt(f[2]), stops, minutes));
        }
        return graph;
    }

    /** Non-empty, non-comment lines split on commas into exactly {@code columns} fields. */
    private static List<String[]> rows(InputStream in, int columns) {
        List<String[]> out = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            int n = 0;
            while ((line = r.readLine()) != null) {
                n++;
                line = line.strip();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] fields = line.split(",", columns);
                if (fields.length != columns) {
                    throw new IllegalArgumentException("Line " + n + ": expected " + columns + " fields: " + line);
                }
                for (int i = 0; i < fields.length; i++) fields[i] = fields[i].strip();
                out.add(fields);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out;
    }
}
