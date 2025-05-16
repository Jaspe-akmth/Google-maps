import java.util.*;

public class Utils {

    // Références aux données du graphe et aux objets utiles pour l'affichage
    private final Map<String, List<Edge>> graph;
    private final Map<String, Road> roads;
    private final Map<String, Stop> stops;

    // Constructeur
    public Utils(Map<String, List<Edge>> graph,
                 Map<String, Road> roads,
                 Map<String, Stop> stops) {
        this.graph = graph;
        this.roads = roads;
        this.stops = stops;
    }

    // Convertit un horaire de type "HH:MM:SS" en secondes depuis minuit
    public static int parseTimeToSeconds(String time) {
        String[] parts = time.split(":");
        int h = Integer.parseInt(parts[0]);
        int m = Integer.parseInt(parts[1]);
        int s = parts.length > 2 ? Integer.parseInt(parts[2]) : 0;
        return h * 3600 + m * 60 + s;
    }

    // Calcule la distance en mètres entre deux points géographiques (formule de Haversine)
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

    // Formate un temps (en secondes depuis minuit) en chaîne "HH:MM:SS"
    private String formatTime(int seconds) {
        int h = seconds / 3600;
        int m = (seconds % 3600) / 60;
        int s = seconds % 60;
        return String.format("%02d:%02d:%02d", h, m, s);
    }

    // Formate une ligne d’itinéraire lisible à l’écran (affichage d’un segment de trajet)
    public String formatLine(String routeId, String transport, String emoji, String from, int startSec, String to, int endSec) {
        String startTime = formatTime(startSec);
        String endTime = formatTime(endSec);

        if ("WALK".equals(transport)) {
            emoji = "🚶";
            return String.format("Walk %s from %s (%s) to %s (%s)", emoji, from, startTime, to, endTime);
        } else {
            Road road = routeId != null ? roads.getOrDefault(routeId.hashCode() + "", null) : null;
            String agency = routeId != null ? routeId.split("-")[0] : "UNKNOWN";
            String vehicle = (road != null) ? road.type.toUpperCase() : "TRANSPORT";
            String line = (road != null) ? road.shortName : "?";

            // Sélection d’un emoji selon le type de transport
            if ("BUS".equals(vehicle)) {
                emoji = "🚌";
            } else if ("TRAIN".equals(vehicle)) {
                emoji = "🚆";
            } else if ("TRAM".equals(vehicle)) {
                emoji = "🚊";
            } else if ("METRO".equals(vehicle)) {
                emoji = "🚇";
            }

            return String.format("Take %s %s %s %s from %s (%s) to %s (%s)",
                    agency, vehicle, line, emoji, from, startTime, to, endTime);
        }
    }

    // Retourne l’emoji associé à un mode de transport
    private String getTransportEmoji(String transport) {
        if (transport == null) return "❓";

        switch (transport.toUpperCase()) {
            case "METRO": return "🚇";
            case "TRAM": return "🚊";
            case "BUS": return "🚌";
            case "TRAIN": return "🚆";
            case "WALK": return "🚶";
            default: return "🚍"; // Transport inconnu ou autre
        }
    }

    // Retourne le nom d’un arrêt à partir de son identifiant
    private String getStopName(String stopId) {
        Stop stop = stops.get(stopId);
        return stop != null ? stop.name : stopId;
    }

    // Affiche l’itinéraire complet à partir des résultats de plus court chemin
    public void printPath(String destinationStop,
                          Map<String, String> previous,
                          Map<String, Integer> distances) {
        // Reconstitution du chemin en partant de la destination
        List<String> path = new ArrayList<>();
        String step = destinationStop;
        while (step != null) {
            path.add(step);
            step = previous.get(step);
        }
        Collections.reverse(path);

        System.out.println("\n🧭 Itinéraire détaillé :");

        String previousTransport = null;
        String previousRoadId = null;
        String startStopId = path.get(0);
        int startTime = distances.get(startStopId);

        // Parcours des arrêts successifs pour identifier les segments de trajet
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

            String currentRoadId = edgeUsed.roadId;
            String currentTransportType = (currentRoadId == null || currentRoadId.equals("WALK"))
                    ? "WALK"
                    : roads.getOrDefault(currentRoadId.hashCode() + "", new Road("", "", "", "")).type;

            String emoji = getTransportEmoji(currentTransportType);

            // Nouveau segment si changement de ligne ou de mode de transport
            boolean isNewSegment = !Objects.equals(currentRoadId, previousRoadId) || currentRoadId == null;

            if (isNewSegment) {
                if (previousRoadId != null) {
                    String endStopName = getStopName(fromId);
                    int endTime = distances.get(fromId);
                    System.out.println(formatLine(previousRoadId, previousTransport, emoji,
                            getStopName(startStopId), startTime, endStopName, endTime));
                }
                // Initialisation du nouveau segment
                startStopId = fromId;
                startTime = distances.get(fromId);
                previousTransport = currentTransportType;
                previousRoadId = currentRoadId;
            }
        }

        // Dernier segment jusqu’à la destination finale
        int endTime = distances.get(destinationStop);
        String endStopName = getStopName(destinationStop);
        System.out.println(formatLine(previousRoadId, previousTransport, getTransportEmoji(previousTransport),
                getStopName(startStopId), startTime, endStopName, endTime));

        // Affichage de la durée totale du trajet
        int totalDuration = (endTime - distances.get(path.get(0))) / 60;
        System.out.println("\n🕒 Durée totale estimée : " + totalDuration + " minutes");
    }
}
