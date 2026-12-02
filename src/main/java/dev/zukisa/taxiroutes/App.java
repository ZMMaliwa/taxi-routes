package dev.zukisa.taxiroutes;

import dev.zukisa.taxiroutes.graph.NetworkLoader;
import dev.zukisa.taxiroutes.graph.TransitGraph;
import dev.zukisa.taxiroutes.web.RouteService;
import dev.zukisa.taxiroutes.web.Server;

/** Entry point: load the network and start the web server on $PORT (default 8080). */
public final class App {

    private App() {}

    public static void main(String[] args) throws Exception {
        TransitGraph graph = NetworkLoader.loadDefault();
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        Server server = new Server(new RouteService(graph, 256), port);
        server.start();
        System.out.printf("Loaded %d stops and %d routes. Listening on http://localhost:%d%n",
                graph.stopCount(), graph.routes().size(), server.port());
    }
}
