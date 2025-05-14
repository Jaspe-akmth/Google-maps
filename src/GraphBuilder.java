import java.util.*;
import java.util.concurrent.*;

public class GraphBuilder {
    private final Map<String, Stop> stops;
    private final Map<String, Trip> trips;
    private final Map<String, List<StopTime>> schedulesByStop;
    private final List<StopTime> stopTimes;
    private final Map<String, Road> roads;

    public GraphBuilder(Map<String, Stop> stops,
                        Map<String, Trip> trips,
                        Map<String, List<StopTime>> schedulesByStop,
                        List<StopTime> stopTimes,
                        Map<String, Road> roads) {
        this.stops = stops;
        this.trips = trips;
        this.schedulesByStop = schedulesByStop;
        this.stopTimes = stopTimes;
        this.roads = roads;
    }

    public Map<String, List<Edge>> buildGraphHybrid() {
        long startTime = System.currentTimeMillis();
        Map<String, List<StopTime>> tripsGrouped = new ConcurrentHashMap<>(stopTimes.size() / 10);
        stopTimes.parallelStream().forEach(st -> {
            tripsGrouped.computeIfAbsent(st.tripId, k -> Collections.synchronizedList(new ArrayList<>(20))).add(st);
        });
        System.out.println("⏱️ Grouping trips completed in " + (System.currentTimeMillis() - startTime) + " ms");

        Map<String, List<Edge>> localGraph = new ConcurrentHashMap<>(stops.size());

        int numThreads = Runtime.getRuntime().availableProcessors();
        List<Map.Entry<String, List<StopTime>>> entries = new ArrayList<>(tripsGrouped.entrySet());
        int batchSize = Math.max(1, entries.size() / numThreads);

        List<List<Map.Entry<String, List<StopTime>>>> batches = new ArrayList<>();
        for (int i = 0; i < entries.size(); i += batchSize) {
            batches.add(entries.subList(i, Math.min(i + batchSize, entries.size())));
        }

        CountDownLatch latch = new CountDownLatch(batches.size());
        for (List<Map.Entry<String, List<StopTime>>> batch : batches) {
            new Thread(() -> {
                try {
                    processTripBatch(batch, localGraph);
                } finally {
                    latch.countDown();
                }
            }).start();
        }

        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        schedulesByStop.entrySet().parallelStream().forEach(entry -> {
            entry.getValue().sort(Comparator.comparingInt(st -> st.departureSeconds));
        });

        schedulesByStop.entrySet().parallelStream().forEach(entry -> {
            List<StopTime> horaires = entry.getValue();
            for (int i = 0; i < horaires.size() - 1; i++) {
                StopTime from = horaires.get(i);
                StopTime to = horaires.get(i + 1);
                int waitTime = to.departureSeconds - from.departureSeconds;

                if (waitTime > 0 && waitTime <= 3600) {
                    synchronized (localGraph) {
                        List<Edge> edges = localGraph.computeIfAbsent(from.stopId, k -> Collections.synchronizedList(new ArrayList<>()));
                        edges.add(new Edge(from.stopId, to.stopId, waitTime, ""));
                    }
                }
            }
        });

        addWalkingEdges(localGraph, 50);

        System.out.println("⏱️ Total buildGraphHybrid() completed in " + (System.currentTimeMillis() - startTime) + " ms");
        return localGraph;
    }

    private void processTripBatch(List<Map.Entry<String, List<StopTime>>> batch, Map<String, List<Edge>> graph) {
        for (Map.Entry<String, List<StopTime>> entry : batch) {
            List<StopTime> tripStopTimes = entry.getValue();
            tripStopTimes.sort(Comparator.comparingInt(st -> st.stopSequence));

            for (int i = 0; i < tripStopTimes.size() - 1; i++) {
                StopTime current = tripStopTimes.get(i);
                StopTime next = tripStopTimes.get(i + 1);
                int travelTime = next.departureSeconds - current.departureSeconds;

                if (travelTime >= 0 && travelTime <= 1800) {
                    Trip trip = trips.get(String.valueOf(current.tripId.hashCode()));
                    if (trip != null) {
                    if (trip.roadId == null) continue;
                    Road road = roads.get(trip.roadId.hashCode() + "");
                    if (road == null) continue;
                    if (Config.FORBIDDEN_TYPES.contains(road.type.toUpperCase())) continue;
                    double coeff = Config.MODE_COST_COEFF.getOrDefault(road.type.toUpperCase(), 1.0);
                    int adjustedTime = (int)(travelTime * coeff);
                        Edge edge = new Edge(current.stopId, next.stopId, adjustedTime, trip.roadId);
                        graph.compute(current.stopId, (k, v) -> {
                            if (v == null) {
                                List<Edge> edges = new ArrayList<>();
                                edges.add(edge);
                                return edges;
                            } else {
                                v.add(edge);
                                return v;
                            }
                        });
                    }
                }
            }
        }
    }

    private void addWalkingEdges(Map<String, List<Edge>> graph, double maxDistanceMeters) {
        final double DEG_LAT_PER_METER = 1.0 / 111320.0;
        final double cellSizeDegrees = maxDistanceMeters * DEG_LAT_PER_METER;

        Map<String, List<Stop>> grid = new HashMap<>();
        for (Stop stop : stops.values()) {
            String key = gridKey(stop.latitude, stop.longitude, cellSizeDegrees);
            grid.computeIfAbsent(key, k -> new ArrayList<>()).add(stop);
        }

        int added = 0;
        for (Stop stopA : stops.values()) {
            String key = gridKey(stopA.latitude, stopA.longitude, cellSizeDegrees);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    String neighborKey = gridKey(stopA.latitude + dx * cellSizeDegrees, stopA.longitude + dy * cellSizeDegrees, cellSizeDegrees);
                    List<Stop> candidates = grid.getOrDefault(neighborKey, Collections.emptyList());
                    for (Stop stopB : candidates) {
                        if (stopA.id.equals(stopB.id)) continue;
                        double distance = Utils.haversine(stopA.latitude, stopA.longitude, stopB.latitude, stopB.longitude);
                        if (distance <= maxDistanceMeters) {
                            int walkingTime = (int) (distance / 1.39);
                            int walkingCost = (int) (walkingTime * Config.WALKING_PENALTY);
                            graph.computeIfAbsent(stopA.id, k -> new ArrayList<>())
                                    .add(new Edge(stopA.id, stopB.id, walkingCost, "WALK"));
                            added++;
                        }
                    }
                }
            }
        }
        System.out.println("🚶 Arêtes de marche ajoutées : " + added);
    }

    private String gridKey(double lat, double lon, double cellSizeDegrees) {
        int x = (int) (lat / cellSizeDegrees);
        int y = (int) (lon / cellSizeDegrees);
        return x + "_" + y;
    }
}
