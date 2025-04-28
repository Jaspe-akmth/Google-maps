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


    public Integer findStopIdHashByName(String stopName) {
        for (Stop stop : stops.values()) {
            if (stop.name.equalsIgnoreCase(stopName)) {
                return stop.idHash;
            }
        }
        return null;
    }


    public List<Node> findShortestPath(int startStopHash, int targetStopHash, int departureTimeSeconds) {
        PriorityQueue<Node> queue = new PriorityQueue<>(Comparator.comparingInt(n -> n.timeInSeconds));
        Map<Node, Integer> distances = new HashMap<>();
        Map<Node, Node> previous = new HashMap<>();
        Set<Node> visited = new HashSet<>();

        Node startNode = findEarliestAvailableNode(startStopHash, departureTimeSeconds);
        if (startNode == null) {
            System.out.println("Aucun départ disponible après l'heure donnée depuis cet arrêt !");
            return null;
        }

        queue.add(startNode);
        distances.put(startNode, startNode.timeInSeconds);

        while (!queue.isEmpty()) {
            Node current = queue.poll();
            if (visited.contains(current)) continue;
            visited.add(current);

            if (current.stopIdHash == targetStopHash) {
                List<Node> path = new ArrayList<>();
                Node step = current;
                while (step != null) {
                    path.add(step);
                    step = previous.get(step);
                }
                Collections.reverse(path);
                return path;
            }

            List<Edge> edges = graph.getOrDefault(current, Collections.emptyList());
            for (Edge edge : edges) {
                Node neighbor = edge.to;
                int newTime = current.timeInSeconds + edge.cost;

                if (!distances.containsKey(neighbor) || newTime < distances.get(neighbor)) {
                    distances.put(neighbor, newTime);
                    previous.put(neighbor, current);
                    queue.add(new Node(neighbor.stopIdHash, newTime));
                }
            }
        }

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
            System.out.println("Trajet trouvé !");
            for (Node n : path) {
                int hours = n.timeInSeconds / 3600;
                int minutes = (n.timeInSeconds % 3600) / 60;
                System.out.printf("Arrêt ID: %d à %02d:%02d\n", n.stopIdHash, hours, minutes);
            }
            Node start = path.get(0);
            Node end = path.get(path.size() - 1);
            System.out.println("Durée totale : " + (end.timeInSeconds - start.timeInSeconds) / 60 + " minutes");
            System.out.println("Nombre d'arrêts traversés : " + (path.size() - 1));
        } else {
            System.out.println("Pas de chemin trouvé...");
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
        return best;
    }







    public static void main(String[] args) {
        long startTime = System.currentTimeMillis();

        TransportNetwork network = new TransportNetwork();
        try {
            network.loadStops("GTFS");
            network.loadRoutes("GTFS");
            network.loadTrips("GTFS");
            network.loadStopTimes("GTFS");

            network.buildGraph(); // 🔥 CONSTRUIRE LE GRAPHE !


            System.out.println("Chargement et construction du graphe terminé !");
            System.out.println("Nombre d'arrêts : " + network.stops.size());
            System.out.println("Nombre de lignes : " + network.routes.size());
            System.out.println("Nombre de trips : " + network.trips.size());
            System.out.println("Nombre d'arrêts programmés : " + network.stopTimes.size());
            System.out.println("Nombre de sommets dans le graphe : " + network.graph.size());

            network.testShortestPath("TRONE", "SCHUMAN", "04:29:00");


        } catch (IOException e) {
            e.printStackTrace();
        }

        long endTime = System.currentTimeMillis();
        System.out.println("Temps d'exécution total : " + (endTime - startTime) + " ms");
    }
}











