import java.io.IOException;
import java.util.*;

public class TransportNetwork {
    public final Map<String, Stop> stops = new HashMap<>();
    public final Map<String, Route> routes = new HashMap<>();
    public final Map<String, Trip> trips = new HashMap<>();
    public final List<StopTime> stopTimes = new ArrayList<>();
    public final Map<String, List<Edge>> graph = new HashMap<>();
    public final Map<String, List<StopTime>> horairesParArret = new HashMap<>();

    private final GTFSLoader loader;
    private final PathFinder pathFinder;
    private final GraphBuilder graphBuilder;

    public TransportNetwork() {
        this.loader = new GTFSLoader(stops, routes, trips, stopTimes, horairesParArret);
        this.graphBuilder = new GraphBuilder(stops, trips, horairesParArret, stopTimes, routes);
        this.pathFinder = new PathFinder(graph, horairesParArret, routes, stops, trips);
    }

    public void loadAllAgencies(String baseFolderPath, String[] agencies, String[] files) throws IOException {
        for (String agency : agencies) {
            for (String file : files) {
                loader.loadFile(baseFolderPath, agency, file);
            }
        }
    }

    public void cleanUpSchedules() {
        System.out.println("🧹 Nettoyage des horaires pour éviter les doublons...");

        for (Map.Entry<String, List<StopTime>> entry : horairesParArret.entrySet()) {
            String stopId = entry.getKey();
            List<StopTime> horaires = entry.getValue();

            // Utilisation d'un Set pour éviter les doublons
            Set<Integer> seenTimes = new HashSet<>();
            horaires.removeIf(st -> !seenTimes.add(st.departureSeconds));
        }

        System.out.println("✅ Nettoyage terminé.");
    }


    public void buildGraph() {
        Map<String, List<Edge>> builtGraph = graphBuilder.buildGraphHybrid();
        graph.clear();
        graph.putAll(builtGraph);
    }

    public void test(String fromStop, String toStop, String departureTime) {
        pathFinder.test(fromStop, toStop, departureTime);
    }

    public List<String> getAllStopIdsByName(String name) {
        return pathFinder.getAllStopIdsByName(name);
    }
}
