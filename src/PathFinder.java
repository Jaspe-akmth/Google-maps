import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

public class PathFinder {
    // Références aux données du graphe et des horaires
    private final Map<String, List<Edge>> graph; // Graphe orienté pondéré
    private final Map<String, List<StopTime>> schedulesByStop; // Horaires par arrêt
    private final Map<String, Road> roads; // Informations sur les routes
    private final Map<String, Stop> stops; // Informations sur les arrêts
    private final Map<String, Trip> trips; // Informations sur les trajets

    // Cache des prochains horaires disponibles pour chaque arrêt
    private final Map<String, Map<Integer, Integer>> nextTimeMemo = new ConcurrentHashMap<>();

    // Constructeur du PathFinder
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

    // Structure de résultat d’un chemin trouvé
    public static class PathResult {
        public final String destinationStop;
        public final Map<String, String> previous;  // arrêt précédent
        public final Map<String, Integer> distances; // heure d’arrivée par arrêt
        public final int totalDuration; // durée totale en minutes

        public PathResult(String dest, Map<String, String> prev, Map<String, Integer> dist, int duration) {
            this.destinationStop = dest;
            this.previous = prev;
            this.distances = dist;
            this.totalDuration = duration;
        }
    }

    // Algorithme de plus court chemin dépendant du temps (Dijkstra adapté)
    public PathResult findShortestPathHybrid(String startStopId, String endStopId, String departureTimeStr) {
        int departureTime = Utils.parseTimeToSeconds(departureTimeStr); // conversion HH:MM:SS -> secondes

        // File de priorité selon l’heure d’arrivée estimée
        PriorityQueue<StopInfo> queue = new PriorityQueue<>(Comparator.comparingInt(StopInfo::getAvailableTime));

        // Maps pour mémoriser la distance (heure d’arrivée) et le chemin suivi
        Map<String, Integer> distances = new HashMap<>();
        Map<String, String> previousRoadId = new HashMap<>();
        Map<String, String> previous = new HashMap<>();

        // Heure réelle de départ depuis l’arrêt de départ
        Integer startAvailable = memoizedNextAvailable(startStopId, departureTime);
        if (startAvailable == null) return null;

        queue.add(new StopInfo(startStopId, startAvailable));
        distances.put(startStopId, startAvailable);

        while (!queue.isEmpty()) {
            StopInfo current = queue.poll();
            String currentStop = current.stopId;
            int currentTime = current.availableTime;

            // Si on atteint la destination, on termine
            if (currentStop.equals(endStopId)) {
                int totalDuration = (distances.get(currentStop) - distances.get(startStopId)) / 60;
                return new PathResult(currentStop, previous, distances, totalDuration);
            }

            // Exploration des voisins (arcs sortants de l’arrêt courant)
            for (Edge edge : graph.getOrDefault(currentStop, Collections.emptyList())) {
                // Vérifie s’il y a un changement de ligne (donc une pénalité de correspondance)
                boolean isTransfer = !Objects.equals(edge.roadId, previousRoadId.get(currentStop));
                int transferPenalty = Config.TRANSFER_PENALTY_SECONDS;

                // Heure estimée à l’arrivée à l’arrêt suivant
                int candidateTime = currentTime + edge.travelTime + (isTransfer ? transferPenalty : 0);

                // Heure réelle la plus proche possible à cet arrêt après cette estimation
                Integer nextAvailable = memoizedNextAvailable(edge.toStopId, candidateTime);

                // Mise à jour si cette nouvelle arrivée est plus tôt que celle déjà enregistrée
                if (nextAvailable != null && (!distances.containsKey(edge.toStopId) || nextAvailable < distances.get(edge.toStopId))) {
                    distances.put(edge.toStopId, nextAvailable);
                    previous.put(edge.toStopId, currentStop);
                    previousRoadId.put(edge.toStopId, edge.roadId);
                    queue.add(new StopInfo(edge.toStopId, nextAvailable));
                }
            }
        }

        return null; // Aucun chemin trouvé
    }

    // Utilise une mémoire cache pour éviter de recalculer la prochaine heure disponible à un arrêt
    private Integer memoizedNextAvailable(String stopId, int afterTime) {
        return nextTimeMemo
                .computeIfAbsent(stopId, k -> new ConcurrentHashMap<>())
                .computeIfAbsent(afterTime, t -> findNextAvailableTime(stopId, t));
    }

    // Recherche linéaire du prochain horaire après une heure donnée pour un arrêt
    private Integer findNextAvailableTime(String stopId, int afterTime) {
        List<StopTime> horaires = schedulesByStop.get(stopId);
        if (horaires == null) return null;
        for (StopTime st : horaires) {
            if (st.departureSeconds >= afterTime) return st.departureSeconds;
        }
        return null; // Aucun horaire disponible après l’heure donnée
    }

    // Retourne tous les ID d’arrêts correspondant à un nom donné (insensible à la casse)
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

    // Fonction de test qui lance plusieurs recherches entre tous les couples d’arrêts possibles
    public void test(String startStopName, String endStopName, String departureTimeStr) {
        List<String> startIds = getAllStopIdsByName(startStopName);
        List<String> endIds = getAllStopIdsByName(endStopName);

        if (startIds.isEmpty() || endIds.isEmpty()) {
            System.out.println("❌ Aucun arrêt valide trouvé.");
            return;
        }

        // Préparation du traitement parallèle
        ExecutorService executor = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());
        List<Callable<Void>> tasks = new ArrayList<>();
        AtomicInteger bestDuration = new AtomicInteger(Integer.MAX_VALUE);
        AtomicReference<PathResult> bestPath = new AtomicReference<>();
        AtomicInteger totalTests = new AtomicInteger(0);
        long globalStart = System.currentTimeMillis();

        // On teste tous les couples (source, destination) possibles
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
                        synchronized (bestPath) {
                            if (result.totalDuration < bestDuration.get()) {
                                bestDuration.set(result.totalDuration);
                                bestPath.set(result);
                            }
                        }
                    }
                    return null;
                });
            }
        }

        // Exécution parallèle de toutes les recherches
        try {
            executor.invokeAll(tasks);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            executor.shutdown();
        }

        // Affichage du meilleur chemin trouvé
        if (bestPath.get() != null) {
            Utils utils = new Utils(graph, roads, stops);
            utils.printPath(bestPath.get().destinationStop, bestPath.get().previous, bestPath.get().distances);
        } else {
            System.out.println("❌ Aucun chemin valide trouvé.");
        }
    }
}
