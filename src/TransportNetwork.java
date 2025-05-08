import java.util.*;
import java.io.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;



public class TransportNetwork {

    Map<String, Stop> stops = new HashMap<>();
    Map<String, Route> routes = new HashMap<>();
    Map<String, Trip> trips = new HashMap<>();
    List<StopTime> stopTimes = new ArrayList<>();
    Map<String, List<Edge>> graph = new HashMap<>();
    Map<String, List<StopTime>> horairesParArret = new HashMap<>();

    private String[] fastSplit(String line) {
        line = line.replace("\"", "");
        return line.split(",", -1);
    }


    public void loadFile(String baseFolderPath, String agency, String fileName) throws IOException {
        String filePath = baseFolderPath + "/" + agency + "/" + fileName;

        // Choose optimal thread pool size based on logical processors
        int numThreads = Runtime.getRuntime().availableProcessors();
        ExecutorService executorService = Executors.newFixedThreadPool(numThreads);

        List<Future<Void>> tasks = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(filePath), 32 * 1024)) { // Large 32 KB buffer
            reader.readLine(); // Skip header
            List<String> batch = new ArrayList<>(10_000); // Batch for parallel processing

            String line;
            while ((line = reader.readLine()) != null) {
                batch.add(line);
                if (batch.size() >= 10_000) { // Process in batches
                    List<String> linesToProcess = new ArrayList<>(batch);
                    tasks.add(executorService.submit(() -> {
                        processBatch(linesToProcess, fileName);
                        return null; // Void callable
                    }));
                    batch.clear();
                }
            }

            // Process remaining lines
            if (!batch.isEmpty()) {
                List<String> linesToProcess = new ArrayList<>(batch);
                tasks.add(executorService.submit(() -> {
                    processBatch(linesToProcess, fileName);
                    return null;
                }));
            }

            // Wait for all tasks to complete
            for (Future<Void> task : tasks) {
                try {
                    task.get(); // Block until task is complete
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        } finally {
            executorService.shutdown();
        }
    }

    private void processBatch(List<String> batch, String fileName) {
        for (String line : batch) {
            String[] parts = fastSplit(line); // Fast splitting
            try {
                switch (fileName) {
                    case "stops.csv" -> {
                        if (parts.length >= 4) {
                            Stop stop = new Stop(
                                    parts[0],                // Stop ID
                                    parts[1],                // Stop name
                                    Double.parseDouble(parts[2]), // Latitude
                                    Double.parseDouble(parts[3])  // Longitude
                            );
                            synchronized (stops) { // Thread-safe update for shared resource
                                stops.put(stop.id, stop);
                            }
                        }
                    }
                    case "routes.csv" -> {
                        if (parts.length >= 4) {
                            Route route = new Route(
                                    parts[0], parts[1],
                                    parts[2], parts[3]
                            );
                            synchronized (routes) { // Thread-safe update for shared resource
                                routes.put(String.valueOf(route.id.hashCode()), route);
                            }
                        }
                    }
                    case "trips.csv" -> {
                        if (parts.length >= 2) {
                            Trip trip = new Trip(parts[0], parts[1]);
                            synchronized (trips) { // Thread-safe update for shared resource
                                trips.put(String.valueOf(trip.id.hashCode()), trip);
                            }
                        }
                    }
                    case "stop_times.csv" -> {
                        if (parts.length >= 4) {
                            StopTime stopTime = new StopTime(
                                    parts[0],                // Trip ID
                                    parts[2],                // Stop ID
                                    parts[1],                // Departure time
                                    Integer.parseInt(parts[3]) // Stop sequence
                            );

                            if (!stops.containsKey(stopTime.stopId)) continue; // Skip invalid stop

                            synchronized (stopTimes) { // Thread-safe update for stopTimes list
                                stopTimes.add(stopTime);
                            }
                            synchronized (horairesParArret) { // Thread-safe update for horairesParArret
                                horairesParArret
                                        .computeIfAbsent(stopTime.stopId, k -> new ArrayList<>())
                                        .add(stopTime);
                            }
                        }
                    }
                }
            } catch (Exception e) {
                // Skip invalid rows
            }
        }
    }



    public void addWalkingEdges(double maxDistanceMeters) {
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
                    String neighborKey = gridKey(stopA.latitude + dx * cellSizeDegrees,
                            stopA.longitude + dy * cellSizeDegrees,
                            cellSizeDegrees);
                    List<Stop> candidates = grid.getOrDefault(neighborKey, Collections.emptyList());
                    for (Stop stopB : candidates) {
                        if (stopA.id.equals(stopB.id)) continue;
                        double distance = Utils.haversine(stopA.latitude, stopA.longitude, stopB.latitude, stopB.longitude);
                        if (distance <= maxDistanceMeters) {
                            int walkingTime = (int) (distance / 1.39);
                            graph.computeIfAbsent(stopA.id, k -> new ArrayList<>())
                                    .add(new Edge(stopA.id, stopB.id, walkingTime, "WALK"));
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



    public void buildGraphHybrid() {
        long startTime = System.currentTimeMillis();

        // 1. Group stop times by trip ID using parallel processing
        Map<String, List<StopTime>> tripsGrouped = new ConcurrentHashMap<>(stopTimes.size() / 10);
        stopTimes.parallelStream().forEach(st -> {
            tripsGrouped.computeIfAbsent(st.tripId, k ->
                    Collections.synchronizedList(new ArrayList<>(20))).add(st);
        });
        System.out.println("⏱️ Grouping trips completed in " + (System.currentTimeMillis() - startTime) + " ms");

        // 2. Process trip edges - use partitioning for better performance
        long tripEdgesStart = System.currentTimeMillis();
        Map<String, List<Edge>> localGraph = new ConcurrentHashMap<>(stops.size());

        // Partition entries for parallel processing
        int numThreads = Runtime.getRuntime().availableProcessors();
        List<Map.Entry<String, List<StopTime>>> entries = new ArrayList<>(tripsGrouped.entrySet());
        int batchSize = Math.max(1, entries.size() / numThreads);

        List<List<Map.Entry<String, List<StopTime>>>> batches = new ArrayList<>();
        for (int i = 0; i < entries.size(); i += batchSize) {
            batches.add(entries.subList(i, Math.min(i + batchSize, entries.size())));
        }

        // Process each batch in parallel
        CountDownLatch latch = new CountDownLatch(batches.size());
        for (List<Map.Entry<String, List<StopTime>>> batch : batches) {
            Thread thread = new Thread(() -> {
                try {
                    processTripBatch(batch, localGraph);
                } finally {
                    latch.countDown();
                }
            });
            thread.start();
        }

        try {
            latch.await(); // Wait for all batches to complete
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        System.out.println("⏱️ Trip edges added in " + (System.currentTimeMillis() - tripEdgesStart) + " ms");

        // 4. Sort schedule times by departure time
        long horairesSortStart = System.currentTimeMillis();
        horairesParArret.entrySet().parallelStream().forEach(entry -> {
            entry.getValue().sort(Comparator.comparingInt(st -> st.departureSeconds));
        });
        System.out.println("⏱️ Horaires sorted in " + (System.currentTimeMillis() - horairesSortStart) + " ms");

        // 4. Process waiting edges using similar batching approach
        // 5. Add waiting time edges
        long waitEdgesStart = System.currentTimeMillis();
        horairesParArret.entrySet().parallelStream().forEach(entry -> {
            List<StopTime> horaires = entry.getValue();
            for (int i = 0; i < horaires.size() - 1; i++) {
                StopTime from = horaires.get(i);
                StopTime to = horaires.get(i + 1);
                int waitTime = to.departureSeconds - from.departureSeconds;

                if (waitTime > 0 && waitTime <= 3600) {
                    synchronized (localGraph) {
                        List<Edge> edges = localGraph.computeIfAbsent(from.stopId,
                                k -> Collections.synchronizedList(new ArrayList<>()));

                        Edge edge = new Edge(from.stopId, to.stopId, waitTime, "");
                        edges.add(edge);
                    }
                }
            }
        });
        System.out.println("⏱️ Wait edges added in " + (System.currentTimeMillis() - waitEdgesStart) + " ms");

        // 5. Set the main graph
        this.graph = localGraph;

        // 6. Add walking edges
        long walkEdgesStart = System.currentTimeMillis();
        addWalkingEdges(50);
        System.out.println("⏱️ Walking edges added in " + (System.currentTimeMillis() - walkEdgesStart) + " ms");

        System.out.println("⏱️ Total buildGraphHybrid() completed in " + (System.currentTimeMillis() - startTime) + " ms");
    }

    // Helper method to process a batch of trips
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
                        Edge edge = new Edge(current.stopId, next.stopId, travelTime, trip.routeId);

                        // Thread-safe add to the graph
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

    // Helper method to process a batch of wait times
    private void processWaitBatch(List<Map.Entry<String, List<StopTime>>> batch, Map<String, List<Edge>> graph) {
        for (Map.Entry<String, List<StopTime>> entry : batch) {
            List<StopTime> horaires = entry.getValue();

            for (int i = 0; i < horaires.size() - 1; i++) {
                StopTime from = horaires.get(i);
                StopTime to = horaires.get(i + 1);
                int waitTime = to.departureSeconds - from.departureSeconds;

                if (waitTime > 0 && waitTime <= 3600) {
                    Edge edge = new Edge(from.stopId, to.stopId, waitTime, "");

                    // Thread-safe add to the graph
                    graph.compute(from.stopId, (k, v) -> {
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

    public Integer findNextAvailableTime(String stopId, int afterTime) {
        List<StopTime> horaires = horairesParArret.get(stopId);
        if (horaires == null) return null;
        for (StopTime st : horaires) {
            if (st.departureSeconds >= afterTime) return st.departureSeconds;
        }
        return null;
    }
    private String getStopName(String stopId) {
        Stop stop = stops.get(stopId);
        return stop != null ? stop.name : stopId;
    }


    public String findStopByHash(int hash) {
        for (String stopId : stops.keySet()) {
            if (stopId.hashCode() == hash) return stopId;
        }
        return null;
    }

    private String formatTime(int seconds) {
        int h = seconds / 3600;
        int m = (seconds % 3600) / 60;
        int s = seconds % 60;
        return String.format("%02d:%02d:%02d", h, m, s);
    }

    private String formatLine(String routeId, String transport, String emoji, String from, int startSec, String to, int endSec) {
        String startTime = formatTime(startSec);
        String endTime = formatTime(endSec);
        if ("WALK".equals(transport)) {
            return String.format("Walk %s from %s (%s) to %s (%s)", emoji, from, startTime, to, endTime);
        } else {
            Route route = routeId != null ? routes.getOrDefault(routeId.hashCode() + "", null) : null;
            String agency = routeId != null ? routeId.split("-")[0] : "UNKNOWN";
            String vehicle = (route != null) ? route.type.toUpperCase() : "TRANSPORT";
            String line = (route != null) ? route.shortName : "?";
            return String.format("Take %s %s %s %s from %s (%s) to %s (%s)", agency, vehicle, line, emoji, from, startTime, to, endTime);
        }
    }

    private String getTransportEmoji(String transport) {
        if (transport == null) return "❓";
        switch (transport.toUpperCase()) {
            case "METRO": return "🚇";
            case "TRAM": return "🚊";
            case "BUS": return "🚌";
            case "TRAIN": return "🚆";
            case "WALK": return "🚶";
            default: return "🚍";
        }
    }



    public void printPath(String destinationStop, Map<String, String> previous, Map<String, Integer> distances) {
        List<String> path = new ArrayList<>();
        String step = destinationStop;
        while (step != null) {
            path.add(step);
            step = previous.get(step);
        }
        Collections.reverse(path);

        System.out.println("\n🧭 Itinéraire détaillé :");

        String previousTransport = null;
        String previousRouteId = null;
        String startStopId = path.get(0);
        int startTime = distances.get(startStopId);

        for (int i = 1; i < path.size(); i++) {
            String fromId = path.get(i - 1);
            String toId = path.get(i);

            List<Edge> edges = graph.getOrDefault(fromId, Collections.emptyList());
            Edge edgeUsed = null;
            for (Edge edge : edges) {
                if (edge.toStopId.equals(toId)) {
                    edgeUsed = edge;
                    break;
                }
            }

            if (edgeUsed == null) continue;

            String currentRouteId = edgeUsed.routeId;
            String currentTransportType = (currentRouteId == null || currentRouteId.equals("WALK")) ? "WALK" : routes.getOrDefault(currentRouteId.hashCode() + "", new Route("", "", "", "")).type;
            String emoji = getTransportEmoji(currentTransportType);

            boolean isNewSegment = !Objects.equals(currentRouteId, previousRouteId) || currentRouteId == null;

            if (isNewSegment) {
                if (previousRouteId != null) {
                    String endStopName = getStopName(fromId);
                    int endTime = distances.get(fromId);
                    System.out.println(formatLine(previousRouteId, previousTransport, emoji, getStopName(startStopId), startTime, endStopName, endTime));
                }
                startStopId = fromId;
                startTime = distances.get(fromId);
                previousTransport = currentTransportType;
                previousRouteId = currentRouteId;
            }
        }

        // Dernier segment
        int endTime = distances.get(destinationStop);
        String endStopName = getStopName(destinationStop);
        System.out.println(formatLine(previousRouteId, previousTransport, getTransportEmoji(previousTransport), getStopName(startStopId), startTime, endStopName, endTime));

        int totalDuration = (endTime - distances.get(path.get(0))) / 60;
        System.out.println("\n🕒 Durée totale estimée : " + totalDuration + " minutes");
    }


    public static class PathResult {
        String destinationStop;
        Map<String, String> previous;
        Map<String, Integer> distances;
        int totalDuration;

        public PathResult(String dest, Map<String, String> prev, Map<String, Integer> dist, int duration) {
            this.destinationStop = dest;
            this.previous = prev;
            this.distances = dist;
            this.totalDuration = duration;
        }
    }

    private final Map<String, Map<Integer, Integer>> nextTimeMemo = new ConcurrentHashMap<>();

    private Integer memoizedNextAvailable(String stopId, int afterTime) {
        return nextTimeMemo
                .computeIfAbsent(stopId, k -> new ConcurrentHashMap<>())
                .computeIfAbsent(afterTime, t -> findNextAvailableTime(stopId, t));
    }

    public PathResult findShortestPathHybrid(String startStopId, String endStopId, String departureTimeStr) {
        int departureTime = Utils.parseTimeToSeconds(departureTimeStr);
        PriorityQueue<StopInfo> queue = new PriorityQueue<>(Comparator.comparingInt(StopInfo::getAvailableTime));
        Map<String, Integer> distances = new HashMap<>();
        Map<String, String> previous = new HashMap<>();

        Integer startAvailable = memoizedNextAvailable(startStopId, departureTime);
        if (startAvailable == null) return null;

        queue.add(new StopInfo(startStopId, startAvailable));
        distances.put(startStopId, startAvailable);

        while (!queue.isEmpty()) {
            StopInfo current = queue.poll();
            String currentStop = current.stopId;
            int currentTime = current.availableTime;

            if (currentStop.equals(endStopId)) {
                int totalDuration = (distances.get(currentStop) - distances.get(startStopId)) / 60;
                return new PathResult(currentStop, previous, distances, totalDuration);
            }

            for (Edge edge : graph.getOrDefault(currentStop, Collections.emptyList())) {
                int candidateTime = currentTime + edge.travelTime;
                Integer nextAvailable = memoizedNextAvailable(edge.toStopId, candidateTime);

                if (nextAvailable != null && (!distances.containsKey(edge.toStopId) || nextAvailable < distances.get(edge.toStopId))) {
                    distances.put(edge.toStopId, nextAvailable);
                    previous.put(edge.toStopId, currentStop);
                    queue.add(new StopInfo(edge.toStopId, nextAvailable));
                }
            }
        }

        return null;
    }

    public List<String> getAllStopIdsByName(String name) {
        List<String> result = new ArrayList<>();
        for (Stop stop : stops.values()) {
            if (stop.name.equalsIgnoreCase(name)) {
                if (horairesParArret.containsKey(stop.id) && !horairesParArret.get(stop.id).isEmpty()) {
                    result.add(stop.id);
                }
            }
        }
        return result;
    }
    public void test(String startStopName, String endStopName, String departureTimeStr) {
        List<String> startIds = getAllStopIdsByName(startStopName);
        List<String> endIds = getAllStopIdsByName(endStopName);

        if (startIds.isEmpty() || endIds.isEmpty()) {
            System.out.println("❌ Aucun arrêt valide trouvé.");
            return;
        }

        ExecutorService executor = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());
        List<Callable<Void>> tasks = new ArrayList<>();
        AtomicInteger bestDuration = new AtomicInteger(Integer.MAX_VALUE);
        AtomicReference<PathResult> bestPath = new AtomicReference<>();
        AtomicInteger totalTests = new AtomicInteger(0);
        long globalStart = System.currentTimeMillis();

        for (String sid : startIds) {
            for (String eid : endIds) {
                if (sid.equals(eid)) continue;

                String source = sid;
                String target = eid;

                tasks.add(() -> {
                    long startTime = System.currentTimeMillis();
                    PathResult result = findShortestPathHybrid(source, target, departureTimeStr);
                    long elapsed = System.currentTimeMillis() - startTime;

                    totalTests.incrementAndGet();

                    if (result != null) {
                        System.out.println("✅ " + source + " → " + target + " : " + result.totalDuration + " min [" + elapsed + " ms]");
                        synchronized (bestPath) {
                            if (result.totalDuration < bestDuration.get()) {
                                bestDuration.set(result.totalDuration);
                                bestPath.set(result);
                            }
                        }
                    } else {
                        System.out.println("❌ " + source + " → " + target + " : chemin introuvable [" + elapsed + " ms]");
                    }

                    return null;
                });
            }
        }

        try {
            executor.invokeAll(tasks);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            executor.shutdown();
        }

        System.out.println("📝 " + totalTests.get() + " chemins testés en " + (System.currentTimeMillis() - globalStart) + " ms");

        if (bestPath.get() != null) {
            printPath(bestPath.get().destinationStop, bestPath.get().previous, bestPath.get().distances);
        } else {
            System.out.println("❌ Aucun chemin valide trouvé.");
        }
    }


}
