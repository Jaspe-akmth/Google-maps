import java.util.*;
import java.io.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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

    public void loadStops(String baseFolderPath) throws IOException {
        String[] agencies = {"DELIJN", "SNCB", "STIB", "TEC"};
        for (String agency : agencies) {
            try (BufferedReader reader = new BufferedReader(new FileReader(baseFolderPath + "/" + agency + "/stops.csv"))) {
                reader.readLine(); // skip header
                String line;
                while ((line = reader.readLine()) != null) {
                    String[] parts = line.split(",", -1);
                    if (parts.length < 4) continue;

                    double lat, lon;
                    try {
                        lat = Double.parseDouble(parts[2]);
                        lon = Double.parseDouble(parts[3]);
                    } catch (NumberFormatException e) {
                        continue; // skip invalid coordinates
                    }

                    Stop stop = new Stop(parts[0], parts[1], lat, lon);
                    stops.put(stop.id, stop);
                }
            }
        }
    }


    public void loadRoutes(String baseFolderPath) throws IOException {
        String[] agencies = {"DELIJN", "SNCB", "STIB", "TEC"};
        for (String agency : agencies) {
            try (BufferedReader reader = new BufferedReader(new FileReader(baseFolderPath + "/" + agency + "/routes.csv"))) {
                reader.readLine();
                String line;
                while ((line = reader.readLine()) != null) {
                    String[] parts = line.split(",", -1);
                    if (parts.length < 4) continue;

                    Route route = new Route(parts[0], parts[1], parts[2], parts[3]);
                    routes.put(String.valueOf(route.id.hashCode()), route);
                }
            }
        }
    }


    public void loadTrips(String baseFolderPath) throws IOException {
        String[] agencies = {"DELIJN", "SNCB", "STIB", "TEC"};
        for (String agency : agencies) {
            try (BufferedReader reader = new BufferedReader(new FileReader(baseFolderPath + "/" + agency + "/trips.csv"))) {
                reader.readLine();
                String line;
                while ((line = reader.readLine()) != null) {
                    String[] parts = line.split(",", -1);
                    if (parts.length < 2) continue;

                    Trip trip = new Trip(parts[0], parts[1]);
                    trips.put(String.valueOf(trip.id.hashCode()), trip);
                }
            }
        }
    }


    public void loadStopTimes(String baseFolderPath) throws IOException {
        String[] agencies = {"DELIJN", "SNCB", "STIB", "TEC"};
        Set<String> knownStops = new HashSet<>(stops.keySet());

        ExecutorService executor = Executors.newFixedThreadPool(4);
        List<Future<Void>> futures = new ArrayList<>();

        for (String agency : agencies) {
            Future<Void> future = executor.submit(() -> {
                try (BufferedReader reader = new BufferedReader(new FileReader(baseFolderPath + "/" + agency + "/stop_times.csv"))) {
                    reader.readLine(); // skip header
                    String line;
                    while ((line = reader.readLine()) != null) {
                        String[] parts = line.split(",", -1);
                        if (parts.length < 4) continue;

                        String tripId = parts[0];
                        String stopId = parts[2];
                        String departureTime = parts[1];

                        if (!knownStops.contains(stopId)) continue;

                        int stopSequence;
                        try {
                            stopSequence = Integer.parseInt(parts[3]);
                        } catch (NumberFormatException e) {
                            continue;
                        }

                        StopTime st = new StopTime(tripId, stopId, departureTime, stopSequence);

                        synchronized (stopTimes) {
                            stopTimes.add(st);
                        }

                        synchronized (horairesParArret) {
                            horairesParArret.computeIfAbsent(stopId, k -> new ArrayList<>()).add(st);
                        }
                    }
                } catch (IOException ignored) {}
                return null;
            });
            futures.add(future);
        }

        executor.shutdown();
        try {
            executor.awaitTermination(10, TimeUnit.MINUTES);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }

        for (Future<Void> f : futures) {
            try {
                f.get();
            } catch (Exception e) {
                e.printStackTrace();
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
    }

    private String getStopName(String stopId) {
        Stop stop = stops.get(stopId);
        return stop != null ? stop.name : stopId;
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

    private String gridKey(double lat, double lon, double cellSizeDegrees) {
        int x = (int) (lat / cellSizeDegrees);
        int y = (int) (lon / cellSizeDegrees);
        return x + "_" + y;
    }

    public void buildGraphHybrid() {
        // Nouveau : on regroupe les StopTime par tripId, triés automatiquement par stopSequence
        Map<String, TreeMap<Integer, StopTime>> tripsGrouped = new HashMap<>();

        for (StopTime st : stopTimes) {
            tripsGrouped
                    .computeIfAbsent(st.tripId, k -> new TreeMap<>())
                    .put(st.stopSequence, st);
        }

        // Parcours de chaque trip (déjà trié par stopSequence grâce à TreeMap)
        for (TreeMap<Integer, StopTime> tripStops : tripsGrouped.values()) {
            List<StopTime> orderedStops = new ArrayList<>(tripStops.values());

            for (int i = 0; i < orderedStops.size() - 1; i++) {
                StopTime from = orderedStops.get(i);
                StopTime to = orderedStops.get(i + 1);
                int travelTime = to.departureSeconds - from.departureSeconds;

                if (travelTime >= 0 && travelTime <= 3600) {
                    Trip trip = trips.get(String.valueOf(from.tripId.hashCode()));
                    if (trip != null) {
                        graph.computeIfAbsent(from.stopId, k -> new ArrayList<>())
                                .add(new Edge(from.stopId, to.stopId, travelTime, trip.routeId));
                    }
                }
            }
        }

        // Optimisation : tri une seule fois des horaires par stopId
        for (List<StopTime> horaires : horairesParArret.values()) {
            horaires.sort(Comparator.comparingInt(st -> st.departureSeconds));
            for (int i = 0; i < horaires.size() - 1; i++) {
                StopTime from = horaires.get(i);
                StopTime to = horaires.get(i + 1);
                int waitTime = to.departureSeconds - from.departureSeconds;

                if (waitTime > 0 && waitTime <= 3600) {
                    graph.computeIfAbsent(from.stopId, k -> new ArrayList<>())
                            .add(new Edge(from.stopId, to.stopId, waitTime, ""));
                }
            }
        }

        // Arêtes de marche
        addWalkingEdges(50);
    }


    public Integer findNextAvailableTime(String stopId, int afterTime) {
        List<StopTime> horaires = horairesParArret.get(stopId);
        if (horaires == null) return null;
        for (StopTime st : horaires) {
            if (st.departureSeconds >= afterTime) return st.departureSeconds;
        }
        return null;
    }

    public String findStopByHash(int hash) {
        for (String stopId : stops.keySet()) {
            if (stopId.hashCode() == hash) return stopId;
        }
        return null;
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

    public PathResult findShortestPathHybrid(String startStopId, String endStopId, String departureTimeStr) {
        int departureTime = Utils.parseTimeToSeconds(departureTimeStr);
        PriorityQueue<StopInfo> queue = new PriorityQueue<>(Comparator.comparingInt(StopInfo::getAvailableTime));
        Map<String, Integer> distances = new HashMap<>();
        Map<String, String> previous = new HashMap<>();

        Integer startAvailable = findNextAvailableTime(startStopId, departureTime);
        if (startAvailable == null) {
            System.out.println("Pas de départ disponible à " + startStopId);
            return null;
        }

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

            List<Edge> neighbors = graph.getOrDefault(currentStop, Collections.emptyList());
            for (Edge edge : neighbors) {
                Integer nextAvailable = findNextAvailableTime(edge.toStopId, currentTime + edge.travelTime);
                if (nextAvailable != null) {
                    if (!distances.containsKey(edge.toStopId) || nextAvailable < distances.get(edge.toStopId)) {
                        distances.put(edge.toStopId, nextAvailable);
                        previous.put(edge.toStopId, currentStop);
                        queue.add(new StopInfo(edge.toStopId, nextAvailable));
                    }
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

        int bestDuration = Integer.MAX_VALUE;
        PathResult bestPath = null;

        for (String sid : startIds) {
            for (String eid : endIds) {
                if (sid.equals(eid)) continue;

                PathResult result = findShortestPathHybrid(sid, eid, departureTimeStr);
                if (result != null && result.totalDuration < bestDuration) {
                    bestDuration = result.totalDuration;
                    bestPath = result;
                }
            }
        }

        if (bestPath != null) {
            printPath(bestPath.destinationStop, bestPath.previous, bestPath.distances);
        } else {
            System.out.println("❌ Aucun chemin valide trouvé.");
        }
    }
}
