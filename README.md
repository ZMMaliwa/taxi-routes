# Cape Town Taxi Route Planner

A minibus-taxi route planner in **Java 21** built on **hand-written data structures**: a hash table, an LRU cache (hash table + doubly linked list), an indexed binary min-heap, a weighted graph and a trie. There are **no third-party runtime libraries**; even the web server is the JDK's built-in `com.sun.net.httpserver`.

Trips are planned in a **dashboard**:
- **Summary cards:** stops, routes, connections, trips planned and cache hit rate
- **Plan a trip:** autocomplete for stop names, with the **fastest**, **cheapest** and **fewest-taxis** options compared side by side
- **Network map** with the selected trip drawn ride by ride, plus **step-by-step trip details**
- **Recent searches**, read from the LRU cache's recency order and clickable to re-plan
- **Routes table:** click a route to highlight it on the map
- **Live data-structures panel**

**Live demo:** https://taxi-routes.onrender.com (free hosting, so the first load after a quiet spell can take ~50 seconds)

![Dashboard comparing the three options for Bellville to Mowbray](docs/screenshot.png)

> The network is **sample data** (26 stops, 16 routes) for demonstration. Stops are real places, but travel times and fares are illustrative, not official.

## Data structures

| Structure | File | Used for | Key operations |
|---|---|---|---|
| **Hash table** (separate chaining, power-of-two buckets, resize at 0.75 load) | `ds/HashTable.java` | Graph adjacency, Dijkstra bookkeeping, heap positions, trie children | get / put / remove **O(1)** average |
| **LRU cache** (hash table + doubly linked list with sentinels) | `ds/LruCache.java` | Caching planned trips | get / put / evict **O(1)** |
| **Indexed binary min-heap** | `ds/MinHeap.java` | Dijkstra's priority queue, with `decreaseKey` | push / pop / decreaseKey **O(log n)** |
| **Graph** (directed multigraph, adjacency lists) | `graph/TransitGraph.java` | Stops as vertices, one edge per route per hop | neighbours **O(1)**, memory **O(V + E)** |
| **Trie** (prefix tree, hash-table children) | `ds/Trie.java` | Stop autocomplete by any word ("cbd", "flats", "khay") | insert **O(L)**, prefix search **O(P + M)** |

## Algorithms

- **Dijkstra's shortest path over (stop, current taxi) states** (`graph/RoutePlanner.java`).
  Minibus taxis charge per taxi you board, not per stop, and changing taxis means waiting at a rank. So a step's cost depends on whether you stay in the same taxi. Searching over `(stop, route)` pairs captures that:
  - staying on the same route costs the travel minutes only
  - boarding a new taxi also adds an 8-minute wait and a new fare

  The goal sets the cost, with the other measures as tie-breakers:

  | Goal | Minimises |
  |---|---|
  | Fastest | minutes, then fare |
  | Cheapest | fare, then minutes |
  | Fewest taxis | boardings, then minutes |

  Example from the sample network, **Bellville → Mowbray**:

  | Goal | Time | Fare | Taxis |
  |---|---|---|---|
  | Fastest | 66 min | R49 | 3 |
  | Cheapest | 70 min | R36 | 2 |

- **Breadth-first search** (`RoutePlanner.reachable`): which stops are reachable and in how many hops. A test uses it to prove the sample network is connected.

## API

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/stops?q=khay&limit=8` | Autocomplete (trie) |
| `GET` | `/api/route?from=bellville&to=mowbray&goal=cheapest` | Plan a trip (`fastest`, `cheapest` or `fewest`); repeated questions come from the LRU cache |
| `GET` | `/api/compare?from=bellville&to=mowbray` | All three options at once, for the dashboard comparison |
| `GET` | `/api/recent?limit=6` | Recent searches, most recent first (from the LRU cache's linked list) |
| `GET` | `/api/network` | All stops and routes, with each route's end-to-end time (for the map and routes table) |
| `GET` | `/api/stats` | Graph size, trie keys, trips planned, cache hits, misses and evictions |
| `GET` | `/api/health` | Health check |

## Tests

43 JUnit 5 tests cover:
- **Data structures:** collisions, resizing, eviction order, heap order against a sort of 2,000 random numbers, decrease-key, prefix search
- **The planner:** goal trade-offs on a hand-made network, fares charged per taxi, disconnected stops, and every pair of the 26 stops × 3 goals checked for consistent rides
- **The JSON writer** (escaping)
- **The HTTP API:** a real server on a random port, cache hits, the comparison and recent-searches endpoints, and error codes

```bash
mvn verify
```

CI (GitHub Actions) runs the tests, smoke-tests the packaged jar, and builds the Docker image.

## Run it locally

```bash
git clone https://github.com/ZMMaliwa/taxi-routes.git
cd taxi-routes
mvn package
java -jar target/taxi-routes.jar      # http://localhost:8080
```

Or with Docker: `docker build -t taxi-routes . && docker run -p 8080:8080 taxi-routes`

## Project structure

```
src/main/java/dev/zukisa/taxiroutes/
├── ds/          HashTable, LruCache, MinHeap, Trie
├── graph/       TransitGraph, RoutePlanner (Dijkstra + BFS), NetworkLoader (CSV)
├── model/       Stop, Route (records)
├── web/         Server (JDK HttpServer), RouteService, Json
└── App.java
src/main/resources/data/   stops.csv, routes.csv
src/main/resources/static/ index.html (dashboard: vanilla JS + SVG map)
```

## Deploy (Render)

`render.yaml` builds the `Dockerfile` on Render's free plan: **New → Blueprint**, then pick this repo.

## Ideas for what's next

- Time-of-day travel times (peak-hour traffic) with a time-dependent Dijkstra
- A* search with a straight-line-distance heuristic, compared against Dijkstra
- K shortest trips (Yen's algorithm), to offer alternatives
- Walking transfers between nearby ranks
