import java.io.IOException;
import java.util.*;

public class TransportNetwork {
    // Structures de données principales du réseau
    public final Map<String, Stop> stops = new HashMap<>();                // Tous les arrêts
    public final Map<String, Road> roads = new HashMap<>();                // Toutes les lignes de transport
    public final Map<String, Trip> trips = new HashMap<>();                // Tous les trajets (courses)
    public final List<StopTime> stopTimes = new ArrayList<>();            // Tous les horaires de passage
    public final Map<String, List<Edge>> graph = new HashMap<>();         // Graphe du réseau (arêtes entre arrêts)
    public final Map<String, List<StopTime>> schedulesByStop = new HashMap<>(); // Horaires groupés par arrêt

    // Composants internes responsables du chargement, de la construction du graphe et de la recherche de chemins
    private final GTFSLoader loader;
    private final PathFinder pathFinder;
    private final GraphBuilder graphBuilder;

    // Constructeur du réseau de transport : initialise les composants avec les structures partagées
    public TransportNetwork() {
        this.loader = new GTFSLoader(stops, roads, trips, stopTimes, schedulesByStop);
        this.graphBuilder = new GraphBuilder(stops, trips, schedulesByStop, stopTimes, roads);
        this.pathFinder = new PathFinder(graph, schedulesByStop, roads, stops, trips);
    }

    public void cleanUpSchedules() {
        for (Map.Entry<String, List<StopTime>> entry : schedulesByStop.entrySet()) {
            List<StopTime> horaires = entry.getValue();
            Set<Integer> seenTimes = new HashSet<>();
            horaires.removeIf(st -> !seenTimes.add(st.departureSeconds));
        }
    }

    // Charge tous les fichiers GTFS (stops, routes, trips, stop_times) pour chaque agence donnée
    public void loadAllAgencies(String baseFolderPath, String[] agencies, String[] files) throws IOException {
        for (String agency : agencies) {
            for (String file : files) {
                loader.loadFile(baseFolderPath, agency, file);
            }
        }
    }

    // Construit le graphe multimodal du réseau (trajets + connexions à pied)
    public void buildGraph() {
        Map<String, List<Edge>> builtGraph = graphBuilder.buildGraphHybrid();
        graph.clear();
        graph.putAll(builtGraph);
    }

    // Exécute une recherche de plus court chemin entre deux noms d’arrêt à une heure donnée
    public void test(String fromStop, String toStop, String departureTime) {
        pathFinder.test(fromStop, toStop, departureTime);
    }

    // Retourne tous les identifiants d’arrêts correspondant à un nom (pour gérer les doublons)
    public List<String> getAllStopIdsByName(String name) {
        return pathFinder.getAllStopIdsByName(name);
    }
}
