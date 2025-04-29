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

    public class StopInfo {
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
                routes.put(String.valueOf(route.id.hashCode()), route);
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
                trips.put(String.valueOf(trip.id.hashCode()), trip);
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


    public void buildGraphHybrid() {
        // 1. Grouper les StopTimes par tripId (en utilisant tripId comme clé)
        Map<String, List<StopTime>> tripsGrouped = new HashMap<>();
        for (StopTime st : stopTimes) {
            tripsGrouped.computeIfAbsent(st.tripId, k -> new ArrayList<>()).add(st);
        }

        // 2. Pour chaque trip, trier les StopTimes par stopSequence
        for (List<StopTime> tripStopTimes : tripsGrouped.values()) {
            tripStopTimes.sort(Comparator.comparingInt(st -> st.stopSequence));

            // 3. Construire les arêtes entre les arrêts successifs dans un trip
            for (int i = 0; i < tripStopTimes.size() - 1; i++) {
                StopTime current = tripStopTimes.get(i);
                StopTime next = tripStopTimes.get(i + 1);
                int travelTime = next.departureSeconds - current.departureSeconds;

                // Si le temps de trajet est valide (pas plus d'une heure)
                if (travelTime >= 0 && travelTime <= 3600) {
                    Trip trip = trips.get(current.tripId);
                    if (trip != null) {
                        // Ajouter l'arête au graphe avec des String pour les stopId
                        graph.computeIfAbsent(current.stopId, k -> new ArrayList<>())
                                .add(new Edge(current.stopId, next.stopId, travelTime, trip.routeId));
                        System.out.println("Arête ajoutée de " + current.stopId + " à " + next.stopId);
                    }
                }
            }
        }


// Trier les horaires pour chaque arrêt (par heure croissante)
        // Trier les horaires pour chaque arrêt (par heure croissante)
        for (List<StopTime> horaires : horairesParArret.values()) {
            horaires.sort(Comparator.comparingInt(st -> st.departureSeconds));
        }

// 5. Relier les horaires successifs au même arrêt (attente entre départs)
        for (List<StopTime> horaires : horairesParArret.values()) {
            for (int i = 0; i < horaires.size() - 1; i++) {
                StopTime from = horaires.get(i);
                StopTime to = horaires.get(i + 1);
                int waitTime = to.departureSeconds - from.departureSeconds;

                // Si le temps d'attente est valide (pas plus d'une heure)
                if (waitTime > 0 && waitTime <= 3600) {
                    // Ajouter l'arête d'attente entre deux horaires successifs au même arrêt
                    // Ici, on s'assure que la clé est un String (on convertit les temps en String)
                    graph.computeIfAbsent(String.valueOf(from.departureSeconds), k -> new ArrayList<>())
                            .add(new Edge(String.valueOf(from.departureSeconds), String.valueOf(to.departureSeconds), waitTime, ""));
                    //System.out.println("Arête d'attente ajoutée entre " + from.departureSeconds + " et " + to.departureSeconds);
                }
            }
        }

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

        System.out.println("\nTrajet trouvé :");
        for (String stopId : path) {
            Stop stop = stops.get(stopId);
            if (stop != null) {
                System.out.println("- " + stop.name);
            }
        }
        System.out.println("Durée estimée : " + (distances.get(destinationStop) / 60) + " min");
    }

    public Map<String, Stop> getStops() {
        return this.stops;
    }




    public void findShortestPathHybrid(String startStopId, String endStopId, String departureTimeStr) {
        int departureTime = parseTimeToSeconds(departureTimeStr);

        // PriorityQueue triée par availableTime croissant
        PriorityQueue<StopInfo> queue = new PriorityQueue<>(Comparator.comparingInt(s -> s.availableTime));
        Map<String, Integer> distances = new HashMap<>();
        Map<String, String> previous = new HashMap<>();
        System.out.println("📍 Vérification des horaires disponibles pour " + startStopId);
        List<StopTime> horaires = horairesParArret.get(startStopId);
        List<Integer> horairesInSeconds = new ArrayList<>();        if (horaires == null) {
            System.out.println("❌ Aucun horaire trouvé dans horairesParArret pour l'arrêt : " + startStopId);
        } else {
            System.out.println("✔️ Horaires trouvés (" + horaires.size() + ") :");
            for (int i = 0; i < Math.min(10, horaires.size()); i++) {
                StopTime st = horaires.get(i);  // Récupérer un StopTime
                int seconds = st.departureSeconds;  // Accéder à l'attribut 'departureSeconds'
                System.out.println(" - " + seconds + " sec = " + (seconds / 3600) + "h" + ((seconds % 3600) / 60));
            }

        }


        Integer startAvailable = findNextAvailableTime(startStopId, departureTime);
        if (startAvailable == null) {
            System.out.println("Pas de départ disponible à " + startStopId);
            return;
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
                printPath(currentStop, previous, distances);
                System.out.println("Noeuds explorés : " + nodesExplored);
                return;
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

        System.out.println("Pas de chemin trouvé.");
        System.out.println("Noeuds explorés : " + nodesExplored);
    }



    public void test(String startStopId, String endStopId, String departureTimeStr) {
        findShortestPathHybrid(startStopId, endStopId, departureTimeStr);
    }


    public static void main(String[] args) {
        long startTime = System.currentTimeMillis();

        TransportNetwork network = new TransportNetwork();
        try {
            network.loadStops("GTFS");
            network.loadRoutes("GTFS");
            network.loadTrips("GTFS");
            network.loadStopTimes("GTFS");
            network.buildGraphHybrid();

            System.out.println("Chargement et construction du graphe terminé !");
            System.out.println("Nombre d'arrêts : " + network.stops.size());
            System.out.println("Nombre de lignes : " + network.routes.size());
            System.out.println("Nombre de trips : " + network.trips.size());
            System.out.println("Nombre d'arrêts programmés : " + network.stopTimes.size());

            System.out.println("📍 Vérification des horaires disponibles pour MICHEL-ANGE");

            // Exemple de Map (supposé comme un dictionnaire d'arrêts)
            // Exemple de Map (supposé comme un dictionnaire d'arrêts)
// On récupère un Map<String, Stop> au lieu d'un Map<Integer, Stop>
            Map<String, Stop> stopMap = network.getStops();

// Itérer sur les arrêts et récupérer leurs horaires
            for (Map.Entry<String, Stop> entry : stopMap.entrySet()) {
                Integer stopId = entry.getKey();
                Stop stop = entry.getValue();

                // Traiter les horaires pour chaque stop
                List<StopTime> horaires = network.horairesParArret.get(stopId);
                if (horaires != null) {
                    System.out.println("✅ Horaires disponibles pour " + stop.name + " (ID: " + stopId + ") : " + horaires.size() + " horaires");
                    for (int i = 0; i < Math.min(10, horaires.size()); i++) {
                        int seconds = horaires.get(i).departureSeconds;
                        System.out.println(" - " + seconds + " sec = " + (seconds / 3600) + "h" + ((seconds % 3600) / 60));
                    }
                }
            }





            //public static List<StopTime> stopTimes = new ArrayList<>();

            System.out.println("📦 Horaires pour STIB-1234 : " + network.horairesParArret.get("STIB-1234"));

            network.test("MICHEL-ANGE", "SCHUMAN", "04:29:00");
            //network.test("TRONE", "SCHUMAN", "04:29:00");



        } catch (IOException e) {
            e.printStackTrace();
        }

        long endTime = System.currentTimeMillis();
        System.out.println("Temps d'exécution total : " + (endTime - startTime) + " ms");
    }
}












