import java.util.*;
import java.util.concurrent.*;

public class GraphBuilder {
    // Références aux différentes structures de données du réseau
    private final Map<String, Stop> stops; // Tous les arrêts
    private final Map<String, Trip> trips; // Tous les trajets (liaison entre arrêts)
    private final Map<String, List<StopTime>> schedulesByStop; // Horaires groupés par arrêt
    private final List<StopTime> stopTimes; // Liste brute des horaires
    private final Map<String, Road> roads; // Informations sur les routes utilisées

    // Constructeur de GraphBuilder avec toutes les données nécessaires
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

    // Méthode principale qui construit un graphe hybride (transports + marche)
    public Map<String, List<Edge>> buildGraphHybrid() {
        long startTime = System.currentTimeMillis();

        // Regroupement des horaires par identifiant de trajet
        Map<String, List<StopTime>> tripsGrouped = new ConcurrentHashMap<>(stopTimes.size() / 10);
        stopTimes.parallelStream().forEach(st -> {
            tripsGrouped
                    .computeIfAbsent(st.tripId, k -> Collections.synchronizedList(new ArrayList<>(20)))
                    .add(st);
        });

        // Initialisation du graphe
        Map<String, List<Edge>> localGraph = new ConcurrentHashMap<>(stops.size());

        // Partition des trajets par lots, pour traitement parallèle
        int numThreads = Runtime.getRuntime().availableProcessors();
        List<Map.Entry<String, List<StopTime>>> entries = new ArrayList<>(tripsGrouped.entrySet());
        int batchSize = Math.max(1, entries.size() / numThreads);

        List<List<Map.Entry<String, List<StopTime>>>> batches = new ArrayList<>();
        for (int i = 0; i < entries.size(); i += batchSize) {
            batches.add(entries.subList(i, Math.min(i + batchSize, entries.size())));
        }

        // Lancement des threads pour traiter chaque lot de trajets
        CountDownLatch latch = new CountDownLatch(batches.size());
        for (List<Map.Entry<String, List<StopTime>>> batch : batches) {
            new Thread(() -> {
                try {
                    processTripBatch(batch, localGraph); // ajoute les arêtes transport
                } finally {
                    latch.countDown(); // signal de fin de traitement
                }
            }).start();
        }

        // Attente de la fin de tous les threads
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // Tri des horaires par heure de départ pour chaque arrêt
        schedulesByStop.entrySet().parallelStream().forEach(entry -> {
            entry.getValue().sort(Comparator.comparingInt(st -> st.departureSeconds));
        });

        // Création des arêtes "temporelles" reliant deux arrêts consécutifs
        schedulesByStop.entrySet().parallelStream().forEach(entry -> {
            List<StopTime> schedules = entry.getValue();
            for (int i = 0; i < schedules.size() - 1; i++) {
                StopTime from = schedules.get(i);
                StopTime to = schedules.get(i + 1);
                int waitTime = to.departureSeconds - from.departureSeconds;

                // Ajout d'une arête seulement si le temps d'attente est raisonnable
                if (waitTime > 0 && waitTime <= 3600) {
                    synchronized (localGraph) {
                        List<Edge> edges = localGraph
                                .computeIfAbsent(from.stopId, k -> Collections.synchronizedList(new ArrayList<>()));
                        edges.add(new Edge(from.stopId, to.stopId, waitTime, ""));
                    }
                }
            }
        });

        // Ajout des arêtes de marche à pied entre arrêts proches
        addWalkingEdges(localGraph, 50); // 50 mètres maximum

        return localGraph; // Retour du graphe final
    }

    // Méthode qui traite un lot de trajets pour construire les arêtes entre arrêts consécutifs
    private void processTripBatch(List<Map.Entry<String, List<StopTime>>> batch, Map<String, List<Edge>> graph) {
        for (Map.Entry<String, List<StopTime>> entry : batch) {
            List<StopTime> tripStopTimes = entry.getValue();
            tripStopTimes.sort(Comparator.comparingInt(st -> st.stopSequence));

            for (int i = 0; i < tripStopTimes.size() - 1; i++) {
                StopTime current = tripStopTimes.get(i);
                StopTime next = tripStopTimes.get(i + 1);
                int travelTime = next.departureSeconds - current.departureSeconds;

                if (travelTime >= 0 && travelTime <= 1800) { // maximum 30 minutes
                    Trip trip = trips.get(String.valueOf(current.tripId.hashCode()));
                    if (trip != null) {
                        if (trip.roadId == null) continue;
                        Road road = roads.get(trip.roadId.hashCode() + "");
                        if (road == null) continue;

                        // Vérifie que ce mode de transport n'est pas interdit
                        if (Config.FORBIDDEN_TYPES.contains(road.type.toUpperCase())) continue;

                        // Application du coefficient de coût du mode
                        double coeff = Config.MODE_COST_COEFF.getOrDefault(road.type.toUpperCase(), 1.0);
                        int adjustedTime = (int)(travelTime * coeff);

                        // Création et ajout de l'arête dans le graphe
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

    // Ajoute des arêtes entre arrêts proches géographiquement pour simuler la marche
    private void addWalkingEdges(Map<String, List<Edge>> graph, double maxDistanceMeters) {
        final double DEG_LAT_PER_METER = 1.0 / 111320.0;
        final double cellSizeDegrees = maxDistanceMeters * DEG_LAT_PER_METER;

        // Regroupement spatial des arrêts dans une grille pour limiter les comparaisons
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
                        double distance = Utils.haversine(stopA.latitude, stopA.longitude,
                                stopB.latitude, stopB.longitude);
                        if (distance <= maxDistanceMeters) {
                            int walkingTime = (int) (distance / 1.39); // vitesse moyenne de marche ~1.39 m/s
                            int walkingCost = (int) (walkingTime * Config.WALKING_PENALTY);
                            graph.computeIfAbsent(stopA.id, k -> new ArrayList<>())
                                    .add(new Edge(stopA.id, stopB.id, walkingCost, "WALK"));
                            added++;
                        }
                    }
                }
            }
        }
    }

    // Génère une clé de cellule pour la grille spatiale à partir des coordonnées
    private String gridKey(double lat, double lon, double cellSizeDegrees) {
        int x = (int) (lat / cellSizeDegrees);
        int y = (int) (lon / cellSizeDegrees);
        return x + "_" + y;
    }
}
