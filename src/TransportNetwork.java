import java.util.*;
import java.io.*;

public class TransportNetwork {

    static class Stop {
        int idHash;
        String name;
        double latitude;
        double longitude;

        public Stop(String id, String name, double lat, double lon) {
            this.idHash = id.hashCode();
            this.name = name;
            this.latitude = lat;
            this.longitude = lon;
        }
    }

    static class Route {
        int idHash;
        String shortName;
        String longName;
        String type;

        public Route(String id, String shortName, String longName, String type) {
            this.idHash = id.hashCode();
            this.shortName = shortName;
            this.longName = longName;
            this.type = type;
        }
    }

    static class Trip {
        int idHash;
        int routeIdHash;

        public Trip(String id, String routeId) {
            this.idHash = id.hashCode();
            this.routeIdHash = routeId.hashCode();
        }
    }

    class Node {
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

    class Edge {
        Node from;
        Node to;
        int cost;

        public Edge(Node from, Node to, int cost) {
            this.from = from;
            this.to = to;
            this.cost = cost;
        }
    }


    static class StopTime {
        int tripIdHash;
        int stopIdHash;
        int departureSeconds;
        int stopSequence;

        public StopTime(String tripId, String stopId, String departureTime, int stopSequence) {
            this.tripIdHash = tripId.hashCode();
            this.stopIdHash = stopId.hashCode();
            this.departureSeconds = parseTimeToSeconds(departureTime);
            this.stopSequence = stopSequence;
        }

        private int parseTimeToSeconds(String time) {
            String[] parts = time.split(":");
            int h = Integer.parseInt(parts[0]);
            int m = Integer.parseInt(parts[1]);
            int s = Integer.parseInt(parts[2]);
            return h * 3600 + m * 60 + s;
        }
    }

    Map<Integer, Stop> stops = new HashMap<>();
    Map<Integer, Route> routes = new HashMap<>();
    Map<Integer, Trip> trips = new HashMap<>();
    List<StopTime> stopTimes = new ArrayList<>(10_000_000);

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
                    stops.put(stop.idHash, stop);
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
                routes.put(route.idHash, route);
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
                trips.put(trip.idHash, trip);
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
                    stopTimes.add(new StopTime(parts[0], parts[2], parts[1], Integer.parseInt(parts[3])));
                } catch (Exception ignored) {}
            }
            reader.close();
        }
    }

    private String[] fastSplit(String line) {
        line = line.replace("\"", "");
        return line.split(",", -1);
    }

    Map<Node, List<Edge>> graph = new HashMap<>();

    public void buildGraph() {
        // 1. Grouper les StopTimes par tripIdHash
        Map<Integer, List<StopTime>> tripMap = new HashMap<>();
        for (StopTime st : stopTimes) {
            tripMap.computeIfAbsent(st.tripIdHash, k -> new ArrayList<>()).add(st);
        }

        // 2. Pour chaque trip, trier les StopTimes par stopSequence
        for (List<StopTime> tripStopTimes : tripMap.values()) {
            tripStopTimes.sort(Comparator.comparingInt(st -> st.stopSequence));

            // 3. Construire les arêtes entre les arrêts successifs dans un trip
            for (int i = 0; i < tripStopTimes.size() - 1; i++) {
                StopTime current = tripStopTimes.get(i);
                StopTime next = tripStopTimes.get(i + 1);

                Node from = new Node(current.stopIdHash, current.departureSeconds);
                Node to = new Node(next.stopIdHash, next.departureSeconds);
                int cost = next.departureSeconds - current.departureSeconds;

                if (cost >= 0 && cost <= 3600) { // max 1 heure de trajet
                    graph.computeIfAbsent(from, k -> new ArrayList<>()).add(new Edge(from, to, cost));
                }
            }
        }
        // 4. Ajouter des arêtes d'attente au même arrêt (attendre un prochain départ)
        Map<Integer, List<Node>> stopNodesMap = new HashMap<>();
        for (Node node : graph.keySet()) {
            stopNodesMap.computeIfAbsent(node.stopIdHash, k -> new ArrayList<>()).add(node);
        }

        // Trier les horaires et relier les horaires successifs au même arrêt
        for (List<Node> nodeList : stopNodesMap.values()) {
            nodeList.sort(Comparator.comparingInt(n -> n.timeInSeconds));
            for (int i = 0; i < nodeList.size() - 1; i++) {
                Node from = nodeList.get(i);
                Node to = nodeList.get(i + 1);
                int cost = to.timeInSeconds - from.timeInSeconds;
                if (cost > 0 && cost <= 3600) { // max 1 heure d'attente
                    graph.computeIfAbsent(from, k -> new ArrayList<>()).add(new Edge(from, to, cost));
                }
            }
        }
    }

    Map<String, List<Stop>> spatialGrid = new HashMap<>();
    double gridSizeDegrees = 0.01; // 0.01 degré ≈ 1 km

    private String getGridKey(double lat, double lon) {
        int x = (int) (lat / gridSizeDegrees);
        int y = (int) (lon / gridSizeDegrees);
        return x + "_" + y;
    }

    public void buildSpatialGrid() {
        for (Stop stop : stops.values()) {
            String key = getGridKey(stop.latitude, stop.longitude);
            spatialGrid.computeIfAbsent(key, k -> new ArrayList<>()).add(stop);
        }
    }

    public List<Stop> findNearbyStops(int stopIdHash, double maxDistanceMeters) {
        List<Stop> result = new ArrayList<>();
        Stop center = stops.get(stopIdHash);
        if (center == null) return result;

        String centerKey = getGridKey(center.latitude, center.longitude);

        for (String neighborKey : getNeighborKeys(centerKey)) {
            List<Stop> nearby = spatialGrid.getOrDefault(neighborKey, Collections.emptyList());
            for (Stop stop : nearby) {
                if (stop.idHash != stopIdHash) {
                    double dist = haversine(center.latitude, center.longitude, stop.latitude, stop.longitude);
                    if (dist <= maxDistanceMeters) {
                        result.add(stop);
                    }
                }
            }
        }
        return result;
    }

    private List<String> getNeighborKeys(String key) {
        List<String> neighbors = new ArrayList<>();
        String[] parts = key.split("_");
        int x = Integer.parseInt(parts[0]);
        int y = Integer.parseInt(parts[1]);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                neighbors.add((x + dx) + "_" + (y + dy));
            }
        }
        return neighbors;
    }




    public Integer findStopIdHashByName(String stopName) {
        for (Stop stop : stops.values()) {
            if (stop.name.equalsIgnoreCase(stopName)) {
                return stop.idHash;
            }
        }
        return null;
    }

    private int heuristic(int stopIdHash, int targetStopIdHash) {
        Stop from = stops.get(stopIdHash);
        Stop to = stops.get(targetStopIdHash);
        if (from == null || to == null) return 0;
        double distance = haversine(from.latitude, from.longitude, to.latitude, to.longitude);
        return (int)(distance / 1.39); // Estimation du temps de marche
    }




    public List<Node> findShortestPath(int startStopHash, int targetStopHash, int departureTimeSeconds) {
        final int MAX_NODES_EXPLORED = 500_000;
        final int MAX_SEARCH_TIME_MS = 30_000;
        final int WALKING_PENALTY_SECONDS = 1200;
        final double MAX_WALKING_DISTANCE_METERS = 100.0;

        Map<Integer, Node> bestArrivalAtStop = new HashMap<>();
        PriorityQueue<Node> queue = new PriorityQueue<>(Comparator.comparingInt(n -> n.timeInSeconds + heuristic(n.stopIdHash, targetStopHash)));
        Map<Node, Node> previous = new HashMap<>();
        Set<Node> visited = new HashSet<>();

        Node startNode = findEarliestAvailableNode(startStopHash, departureTimeSeconds);
        if (startNode == null) {
            System.out.println("Erreur : Pas de départ disponible à cette heure !");
            return null;
        }

        System.out.println("🔵 Départ trouvé : " + startStopHash + " à " + (startNode.timeInSeconds / 3600) + "h" + ((startNode.timeInSeconds % 3600) / 60));

        queue.add(startNode);
        bestArrivalAtStop.put(startNode.stopIdHash, startNode);

        int nodesExplored = 0;
        long searchStartTime = System.currentTimeMillis();

        while (!queue.isEmpty()) {
            if (System.currentTimeMillis() - searchStartTime > MAX_SEARCH_TIME_MS) {
                System.out.println("⏳ Temps de recherche dépassé (" + MAX_SEARCH_TIME_MS + " ms)");
                System.out.println("🔵 Nombre de nœuds explorés avant timeout : " + nodesExplored);
                return null;
            }


            Node current = queue.poll();
            if (visited.contains(current)) continue;
            visited.add(current);

            nodesExplored++;
            if (nodesExplored % 5000 == 0) {
                System.out.println("🔵 Nodes explorés : " + nodesExplored + ", Arrêt actuel : " + current.stopIdHash);
            }

            if (nodesExplored > MAX_NODES_EXPLORED) {
                System.out.println("🚫 Limite de noeuds explorés atteinte (" + MAX_NODES_EXPLORED + ")");
                System.out.println("🔵 Nombre de nœuds explorés avant arrêt : " + nodesExplored);
                return null;
            }


            if (current.stopIdHash == targetStopHash) {
                System.out.println("✅ Destination atteinte !");
                List<Node> path = new ArrayList<>();
                Node step = current;
                while (step != null) {
                    path.add(step);
                    step = previous.get(step);
                }
                Collections.reverse(path);
                return path;
            }

            // Explorer transport
            List<Edge> edges = graph.getOrDefault(current, Collections.emptyList());
            boolean moved = false;

            for (Edge edge : edges) {
                Node neighbor = edge.to;
                int newTime = current.timeInSeconds + edge.cost;

                Node bestAtNeighbor = bestArrivalAtStop.get(neighbor.stopIdHash);
                if (bestAtNeighbor == null || newTime < bestAtNeighbor.timeInSeconds) {
                    bestArrivalAtStop.put(neighbor.stopIdHash, neighbor);
                    previous.put(neighbor, current);
                    queue.add(neighbor);
                    moved = true;

                    //System.out.println("🚍 Transport : de " + current.stopIdHash + " à " + neighbor.stopIdHash + " à " + (neighbor.timeInSeconds / 3600) + "h" + ((neighbor.timeInSeconds % 3600) / 60));
                }
            }

            // Explorer marche uniquement si bloqué
            if (!moved) {
                List<Stop> nearby = findNearbyStops(current.stopIdHash, MAX_WALKING_DISTANCE_METERS);
                for (Stop stopB : nearby) {
                    if (stopB.idHash == current.stopIdHash) continue;

                    Node neighbor = findEarliestAvailableNode(stopB.idHash, current.timeInSeconds);
                    if (neighbor != null) {
                        double distanceMeters = haversine(
                                stops.get(current.stopIdHash).latitude, stops.get(current.stopIdHash).longitude,
                                stopB.latitude, stopB.longitude
                        );
                        int walkTime = (int) (distanceMeters / 1.39);
                        int totalTime = current.timeInSeconds + walkTime + WALKING_PENALTY_SECONDS;

                        if (neighbor.timeInSeconds >= current.timeInSeconds + walkTime) {
                            Node bestAtNeighbor = bestArrivalAtStop.get(neighbor.stopIdHash);
                            if (bestAtNeighbor == null || totalTime < bestAtNeighbor.timeInSeconds) {
                                bestArrivalAtStop.put(neighbor.stopIdHash, neighbor);
                                previous.put(neighbor, current);
                                queue.add(neighbor);

                                //System.out.println("🚶 MARCHE : de " + current.stopIdHash + " vers " + stopB.idHash + " (" + (int)distanceMeters + "m)");
                            }
                        }
                    }
                }
            }
        }

        System.out.println("⚠️ Fin sans trouver de chemin.");
        return null;
    }



    public void testShortestPath(String startStopName, String endStopName, String departureTimeStr) {
        Integer startHash = findStopIdHashByName(startStopName);
        Integer endHash = findStopIdHashByName(endStopName);

        if (startHash == null || endHash == null) {
            System.out.println("Erreur : arrêt(s) non trouvé(s)");
            return;
        }

        int departureSeconds = parseTimeToSeconds(departureTimeStr);

        List<Node> path = findShortestPath(startHash, endHash, departureSeconds);

        if (path != null) {
            printPath(path);  // ✅ UTILISER printPath ici
        } else {
            System.out.println("❌ Pas de chemin trouvé...");
        }
    }


    private int parseTimeToSeconds(String time) {
        String[] parts = time.split(":");
        int h = Integer.parseInt(parts[0]);
        int m = Integer.parseInt(parts[1]);
        int s = Integer.parseInt(parts.length > 2 ? parts[2] : "0");
        return h * 3600 + m * 60 + s;
    }

    public Node findEarliestAvailableNode(int startStopHash, int departureTimeSeconds) {
        Node best = null;
        int minDelta = Integer.MAX_VALUE;

        for (Node node : graph.keySet()) {
            if (node.stopIdHash == startStopHash && node.timeInSeconds >= departureTimeSeconds) {
                int delta = node.timeInSeconds - departureTimeSeconds;
                if (delta < minDelta) {
                    minDelta = delta;
                    best = node;
                }
            }
        }

        // 🚀 Si aucun départ trouvé, accepter un départ dans la prochaine 30 minutes
        if (best == null) {
            for (Node node : graph.keySet()) {
                if (node.stopIdHash == startStopHash && node.timeInSeconds >= departureTimeSeconds - 1800) { // 1800s = 30min
                    int delta = node.timeInSeconds - departureTimeSeconds;
                    if (delta >= 0 && delta < minDelta) {
                        minDelta = delta;
                        best = node;
                    }
                }
            }
        }

        return best;
    }


    public static double haversine(double lat1, double lon1, double lat2, double lon2) {
        final int R = 6371000; // rayon Terre en mètres
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                        Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return R * c;
    }

    public void printPath(List<Node> path) {
        if (path == null || path.size() < 2) {
            System.out.println("❌ Aucun chemin trouvé !");
            return;
        }

        System.out.println("\n🛤️ Trajet détaillé :\n");

        double totalWalkingMeters = 0;

        for (int i = 0; i < path.size() - 1; i++) {
            Node current = path.get(i);
            Node next = path.get(i + 1);

            String currentName = stops.containsKey(current.stopIdHash) ? stops.get(current.stopIdHash).name : "Inconnu";
            String nextName = stops.containsKey(next.stopIdHash) ? stops.get(next.stopIdHash).name : "Inconnu";

            int hourCurrent = current.timeInSeconds / 3600;
            int minCurrent = (current.timeInSeconds % 3600) / 60;
            int hourNext = next.timeInSeconds / 3600;
            int minNext = (next.timeInSeconds % 3600) / 60;

            if (current.stopIdHash == next.stopIdHash) {
                // 🚶 Marche (même arrêt, temps différent)
                int walkTime = next.timeInSeconds - current.timeInSeconds;
                double distance = walkTime * 1.39; // vitesse moyenne marche humaine
                totalWalkingMeters += distance;
                System.out.printf("🚶 Marcher %.0f mètres à %s (%02dh%02d ➔ %02dh%02d)\n",
                        distance, currentName, hourCurrent, minCurrent, hourNext, minNext);
            } else {
                // 🚍 Transport normal
                System.out.printf("🚍 Transport de %s (%02dh%02d) à %s (%02dh%02d)\n",
                        currentName, hourCurrent, minCurrent, nextName, hourNext, minNext);
            }
        }

        Node start = path.get(0);
        Node end = path.get(path.size() - 1);

        System.out.println("\n📏 Durée totale : " + (end.timeInSeconds - start.timeInSeconds) / 60 + " minutes");
        System.out.println("🚏 Nombre d'étapes : " + (path.size() - 1));
        System.out.printf("🚶‍♂️ Distance totale à pied : %.0f mètres\n", totalWalkingMeters);
    }




    public static void main(String[] args) {
        long startTime = System.currentTimeMillis();

        TransportNetwork network = new TransportNetwork();
        try {
            network.loadStops("GTFS");
            network.loadRoutes("GTFS");
            network.loadTrips("GTFS");
            network.loadStopTimes("GTFS");
            network.buildSpatialGrid();


            network.buildGraph();


            System.out.println("Chargement et construction du graphe terminé !");
            System.out.println("Nombre d'arrêts : " + network.stops.size());
            System.out.println("Nombre de lignes : " + network.routes.size());
            System.out.println("Nombre de trips : " + network.trips.size());
            System.out.println("Nombre d'arrêts programmés : " + network.stopTimes.size());
            System.out.println("Nombre de sommets dans le graphe : " + network.graph.size());

            //network.testShortestPath("Alveringem Doornboom", "Aubange", "10:30:00");
            //network.testShortestPath("HANKAR", "DELTA", "12:30:00"); // <1 arret
            network.testShortestPath("TRONE", "SCHUMAN", "04:29:00");
            network.testShortestPath("MICHEL-ANGE", "SCHUMAN", "04:29:00"); // 1 arret




        } catch (IOException e) {
            e.printStackTrace();
        }

        long endTime = System.currentTimeMillis();
        System.out.println("Temps d'exécution total : " + (endTime - startTime) + " ms");
    }
}











