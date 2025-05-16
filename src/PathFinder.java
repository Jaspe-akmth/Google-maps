import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;


public class PathFinder {
    private final Map<String, List<Edge>> graph;
    private final Map<String, List<StopTime>> schedulesByStop;
    private final Map<String, Road> roads;
    private final Map<String, Stop> stops;
    private final Map<String, Trip> trips;
    private final Map<String, Map<Integer, Integer>> nextTimeMemo = new ConcurrentHashMap<>();

    public PathFinder(Map<String, List<Edge>> graph,
                      Map<String, List<StopTime>> schedulesByStop,
                      Map<String, Road> roads,
                      Map<String, Stop> stops,
                      Map<String, Trip> trips) {
        this.graph = graph;
        this.schedulesByStop = schedulesByStop;
        this.roads = roads;
        this.stops = stops;
        this.trips = trips;
    }

    public static class PathResult {
        public final String destinationStop;
        public final Map<String, String> previous;
        public final Map<String, Integer> distances;
        public final int totalDuration;

        public PathResult(String dest, Map<String, String> prev, Map<String, Integer> dist, int duration) {
            this.destinationStop = dest;
            this.previous = prev;
            this.distances = dist;
            this.totalDuration = duration;
        }
    }

    public PathResult findShortestPathHybrid(String startStopId, String endStopId, String departureTimeStr) {
        int departureTime = Utils.parseTimeToSeconds(departureTimeStr);
        PriorityQueue<StopInfo> queue = new PriorityQueue<>(Comparator.comparingInt(StopInfo::getAvailableTime));
        Map<String, Integer> distances = new HashMap<>();
        Map<String, String> previousRoadId = new HashMap<>();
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
                boolean isTransfer = !Objects.equals(edge.roadId, previousRoadId.get(currentStop));
                int transferPenalty = Config.TRANSFER_PENALTY_SECONDS;
                int candidateTime = currentTime + edge.travelTime + (isTransfer ? transferPenalty : 0);
                Integer nextAvailable = memoizedNextAvailable(edge.toStopId, candidateTime);

                if (nextAvailable != null && (!distances.containsKey(edge.toStopId) || nextAvailable < distances.get(edge.toStopId))) {
                    distances.put(edge.toStopId, nextAvailable);
                    previous.put(edge.toStopId, currentStop);
                    previousRoadId.put(edge.toStopId, edge.roadId);
                    queue.add(new StopInfo(edge.toStopId, nextAvailable));
                }
            }
        }

        return null;
    }

    private Integer memoizedNextAvailable(String stopId, int afterTime) {
        return nextTimeMemo
                .computeIfAbsent(stopId, k -> new ConcurrentHashMap<>())
                .computeIfAbsent(afterTime, t -> findNextAvailableTime(stopId, t));
    }

    private Integer findNextAvailableTime(String stopId, int afterTime) {
        List<StopTime> horaires = schedulesByStop.get(stopId);
        if (horaires == null) return null;
        for (StopTime st : horaires) {
            if (st.departureSeconds >= afterTime) return st.departureSeconds;
        }
        return null;
    }

    public List<String> getAllStopIdsByName(String name) {
        List<String> result = new ArrayList<>();
        for (Stop stop : stops.values()) {
            if (stop.name.equalsIgnoreCase(name)) {
                if (schedulesByStop.containsKey(stop.id) && !schedulesByStop.get(stop.id).isEmpty()) {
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
            Utils utils = new Utils(graph, roads, stops);
            utils.printPath(bestPath.get().destinationStop, bestPath.get().previous, bestPath.get().distances);
        } else {
            System.out.println("❌ Aucun chemin valide trouvé.");
        }
    }





}
