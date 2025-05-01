import java.util.*;
import java.io.*;

public class TransportNetwork {

    static class Stop {
        String id;
        int idHash;
        String name;
        double latitude;
        double longitude;

        public Stop(String id, String name, double lat, double lon) {
            this.id = id;
            this.idHash = id.hashCode();
            this.name = name;
            this.latitude = lat;
            this.longitude = lon;
        }
    }

    public static class StopInfo {
        String stopId;
        int availableTime;

        public StopInfo(String stopId, int availableTime) {
            this.stopId = stopId;
            this.availableTime = availableTime;
        }

        public String getStopId() {
            return stopId;
        }

        public int getAvailableTime() {
            return availableTime;
        }
    }

    static class Route {
        String id;
        String shortName;
        String longName;
        String type;

        public Route(String id, String shortName, String longName, String type) {
            this.id = id;
            this.shortName = shortName;
            this.longName = longName;
            this.type = type;
        }
    }

    static class Trip {
        String id;
        String routeId;

        public Trip(String id, String routeId) {
            this.id = id;
            this.routeId = routeId;
        }
    }

    static class Node {
        int stopIdHash;
        int timeInSeconds;

        public Node(int stopIdHash, int timeInSeconds) {
            this.stopIdHash = stopIdHash;
            this.timeInSeconds = timeInSeconds;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Node)) return false;
            Node node = (Node) o;
            return stopIdHash == node.stopIdHash && timeInSeconds == node.timeInSeconds;
        }

        @Override
        public int hashCode() {
            return Objects.hash(stopIdHash, timeInSeconds);
        }
    }

    static class StopTime {
        String tripId;
        String stopId;
        int departureSeconds;
        int stopSequence;

        public StopTime(String tripId, String stopId, String departureTime, int stopSequence) {
            this.tripId = tripId;
            this.stopId = stopId;
            this.departureSeconds = parseTimeToSeconds(departureTime);
            this.stopSequence = stopSequence;
        }
    }

    static class Edge {
        String fromStopId;
        String toStopId;
        int travelTime;
        String routeId;

        public Edge(String from, String to, int travelTime, String routeId) {
            this.fromStopId = from;
            this.toStopId = to;
            this.travelTime = travelTime;
            this.routeId = routeId;
        }
    }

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
            BufferedReader reader = new BufferedReader(new FileReader(baseFolderPath + "/" + agency + "/stops.csv"));
            reader.readLine();
            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = fastSplit(line);
                if (parts.length < 4) continue;
                try {
                    Stop stop = new Stop(parts[0], parts[1], Double.parseDouble(parts[2]), Double.parseDouble(parts[3]));
                    stops.put(stop.id, stop);
                } catch (Exception ignored) {}
            }
            reader.close();
        }
    }

    public void loadRoutes(String baseFolderPath) throws IOException {
        String[] agencies = {"DELIJN", "SNCB", "STIB", "TEC"};
        for (String agency : agencies) {
            BufferedReader reader = new BufferedReader(new FileReader(baseFolderPath + "/" + agency + "/routes.csv"));
            reader.readLine();
            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = fastSplit(line);
                if (parts.length < 4) continue;
                Route route = new Route(parts[0], parts[1], parts[2], parts[3]);
                routes.put(String.valueOf(route.id.hashCode()), route); // ✅ comme dans ta version d'origine
            }
            reader.close();
        }
    }

    public void loadTrips(String baseFolderPath) throws IOException {
        String[] agencies = {"DELIJN", "SNCB", "STIB", "TEC"};
        for (String agency : agencies) {
            BufferedReader reader = new BufferedReader(new FileReader(baseFolderPath + "/" + agency + "/trips.csv"));
            reader.readLine();
            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = fastSplit(line);
                if (parts.length < 2) continue;
                Trip trip = new Trip(parts[0], parts[1]);
                trips.put(String.valueOf(trip.id.hashCode()), trip); // ✅ comme dans ta version d'origine
            }
            reader.close();
        }
    }

    public void loadStopTimes(String baseFolderPath) throws IOException {
        String[] agencies = {"DELIJN", "SNCB", "STIB", "TEC"};
        for (String agency : agencies) {
            BufferedReader reader = new BufferedReader(new FileReader(baseFolderPath + "/" + agency + "/stop_times.csv"));
            reader.readLine();
            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = fastSplit(line);
                if (parts.length < 4) continue;
                try {
                    StopTime st = new StopTime(parts[0], parts[2], parts[1], Integer.parseInt(parts[3]));
                    if (!stops.containsKey(st.stopId)) continue; // filtre ici
                    stopTimes.add(st);
                    horairesParArret.computeIfAbsent(st.stopId, k -> new ArrayList<>()).add(st); // Ajout correctif
                } catch (Exception ignored) {}
            }
            reader.close();
        }
    }

    public void addWalkingEdges(double maxDistanceMeters) {
        final double DEG_LAT_PER_METER = 1.0 / 111320.0; // ~111.32 km par degré latitude
        final double cellSizeDegrees = maxDistanceMeters * DEG_LAT_PER_METER;

        // Indexer les arrêts par cellule de grille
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

                        double distance = haversine(stopA.latitude, stopA.longitude, stopB.latitude, stopB.longitude);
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



    public static double haversine(double lat1, double lon1, double lat2, double lon2) {
        final int R = 6371000; // Rayon de la Terre en mètres
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                        Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return R * c;
    }



    public void buildGraphHybrid() {
        Map<String, List<StopTime>> tripsGrouped = new HashMap<>();
        for (StopTime st : stopTimes) {
            tripsGrouped.computeIfAbsent(st.tripId, k -> new ArrayList<>()).add(st);
        }

        for (List<StopTime> tripStopTimes : tripsGrouped.values()) {
            tripStopTimes.sort(Comparator.comparingInt(st -> st.stopSequence));

            for (int i = 0; i < tripStopTimes.size() - 1; i++) {
                StopTime current = tripStopTimes.get(i);
                StopTime next = tripStopTimes.get(i + 1);
                int travelTime = next.departureSeconds - current.departureSeconds;

                if (travelTime >= 0 && travelTime <= 3600) {
                    Trip trip = trips.get(String.valueOf(current.tripId.hashCode())); // ✅ cohérence assurée
                    if (trip != null) {
                        graph.computeIfAbsent(current.stopId, k -> new ArrayList<>()).add(new Edge(current.stopId, next.stopId, travelTime, trip.routeId));
                    }
                }
            }
        }

        for (List<StopTime> horaires : horairesParArret.values()) {
            horaires.sort(Comparator.comparingInt(st -> st.departureSeconds));
        }

        for (List<StopTime> horaires : horairesParArret.values()) {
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
        // ✅ Statistiques
        int totalEdges = graph.values().stream().mapToInt(List::size).sum();
        addWalkingEdges(50); // ← tu peux augmenter à 150 ou 300 si besoin


    }


    private static int parseTimeToSeconds(String time) {
        String[] parts = time.split(":");
        int h = Integer.parseInt(parts[0]);
        int m = Integer.parseInt(parts[1]);
        int s = parts.length > 2 ? Integer.parseInt(parts[2]) : 0;
        return h * 3600 + m * 60 + s;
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

        for (int i = 0; i < path.size(); i++) {
            String stopId = path.get(i);
            Stop stop = stops.get(stopId);
            String stopName = (stop != null) ? stop.name : stopId;
            int timeInSec = distances.get(stopId);
            String timeFormatted = String.format("%02dh%02d", timeInSec / 3600, (timeInSec % 3600) / 60);

            System.out.print("🅿️  " + stopName + " (" + stopId + ") à " + timeFormatted);

            if (i < path.size() - 1) {
                int nextTime = distances.get(path.get(i + 1));
                int duration = (nextTime - timeInSec) / 60;
                System.out.println("  ➡️  " + duration + " min ➡️");
            } else {
                System.out.println("  🛑 Arrivée");
            }
        }

        int totalDuration = (distances.get(destinationStop) - distances.get(path.get(0))) / 60;
        System.out.println("\n🕒 Durée totale estimée : " + totalDuration + " minutes");
    }


    public Map<String, Stop> getStops() {
        return this.stops;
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


    public PathResult  findShortestPathHybrid(String startStopId, String endStopId, String departureTimeStr) {
        int departureTime = parseTimeToSeconds(departureTimeStr);
        PriorityQueue<StopInfo> queue = new PriorityQueue<>(Comparator.comparingInt(s -> s.availableTime));
        Map<String, Integer> distances = new HashMap<>();
        Map<String, String> previous = new HashMap<>();



        Integer startAvailable = findNextAvailableTime(startStopId, departureTime);
        if (startAvailable == null) {
            System.out.println("Pas de départ disponible à " + startStopId);
            return null;
        }

        queue.add(new StopInfo(startStopId, startAvailable));
        distances.put(startStopId, startAvailable);

        int nodesExplored = 0;

        while (!queue.isEmpty()) {
            StopInfo current = queue.poll();
            String currentStop = current.stopId;
            int currentTime = current.availableTime;
            nodesExplored++;

            if (!stops.containsKey(currentStop)) {
                System.out.println("⚠️ Stop ID inconnu dans stops : " + currentStop);
            }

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

        int tested = 0;
        int successful = 0;
        int bestDuration = Integer.MAX_VALUE;
        PathResult bestPath = null;

        for (String sid : startIds) {
            for (String eid : endIds) {
                if (sid.equals(eid)) continue;
                tested++;

                Integer available = findNextAvailableTime(sid, parseTimeToSeconds(departureTimeStr));
                if (available != null) {
                    PathResult result = findShortestPathHybrid(sid, eid, departureTimeStr);
                    if (result != null) {
                        successful++;
                        if (result.totalDuration < bestDuration) {
                            bestDuration = result.totalDuration;
                            bestPath = result;
                        }
                    }
                }
            }
        }


        if (bestPath != null) {
            printPath(bestPath.destinationStop, bestPath.previous, bestPath.distances);
        } else {
            System.out.println("❌ Aucun chemin valide trouvé.");
        }
    }





    public static void main(String[] args) {
        long startTime = System.currentTimeMillis();

        TransportNetwork network = new TransportNetwork();
        try {
            network.loadStops("GTFS");
            network.loadRoutes("GTFS");
            network.loadTrips("GTFS");
            network.loadStopTimes("GTFS");

            //System.out.println("Nombre stops : " + network.stops.size());
            //System.out.println("Nombre de routes : " + network.routes.size());
            //System.out.println("Nombre de trips : " + network.trips.size());
            //System.out.println("Nombre stoptime programmés : " + network.stopTimes.size());

            network.buildGraphHybrid();

            System.out.println("Chargement et construction du graphe terminé !");


            //network.test("MICHEL-ANGE", "SCHUMAN", "04:29:00");
            //network.test("MEISER", "DA VINCI", "12:29:00");
            //network.test("TRONE", "SCHUMAN", "12:29:00");

            network.test("Alveringem Doornboom", "Aubange", "10:30:00");

        } catch (IOException e) {
            e.printStackTrace();
        }

        long endTime = System.currentTimeMillis();
        System.out.println("Temps d'exécution total : " + (endTime - startTime) + " ms");
    }
}














