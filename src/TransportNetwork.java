import java.util.*;
import java.io.*;

public class TransportNetwork {

    static class Stop {
        String id;
        String name;
        double latitude;
        double longitude;

        public Stop(String id, String name, double lat, double lon) {
            this.id = id;
            this.name = name;
            this.latitude = lat;
            this.longitude = lon;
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

    Map<String, Stop> stops = new HashMap<>();
    Map<String, Route> routes = new HashMap<>();
    Map<String, Trip> trips = new HashMap<>();
    List<StopTime> stopTimes = new ArrayList<>(10_000_000); // 🔥 pré-allocation

    public void loadStops(String baseFolderPath) throws IOException {
        String[] agencies = {"DELIJN", "SNCB", "STIB", "TEC"};
        for (String agency : agencies) {
            BufferedReader reader = new BufferedReader(new FileReader(baseFolderPath + "/" + agency + "/stops.csv"));
            reader.readLine(); // skip header
            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = fastSplit(line);
                if (parts.length < 4) continue;
                try {
                    stops.put(parts[0], new Stop(parts[0], parts[1], Double.parseDouble(parts[2]), Double.parseDouble(parts[3])));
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
                routes.put(parts[0], new Route(parts[0], parts[1], parts[2], parts[3]));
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
                trips.put(parts[0], new Trip(parts[0], parts[1]));
            }
            reader.close();
        }
    }

    public void loadStopTimes(String baseFolderPath) throws IOException {
        String[] agencies = {"DELIJN", "SNCB", "STIB", "TEC"};
        for (String agency : agencies) {
            BufferedReader reader = new BufferedReader(new FileReader(baseFolderPath + "/" + agency + "/stop_times.csv"));
            reader.readLine(); // skip header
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

    public static void main(String[] args) {
        TransportNetwork network = new TransportNetwork();
        try {
            network.loadStops("GTFS");
            network.loadRoutes("GTFS");
            network.loadTrips("GTFS");
            network.loadStopTimes("GTFS");

            System.out.println("Chargement des données terminé !");
            System.out.println("Nombre d'arrêts : " + network.stops.size());
            System.out.println("Nombre de lignes : " + network.routes.size());
            System.out.println("Nombre de trips : " + network.trips.size());
            System.out.println("Nombre d'arrêts programmés : " + network.stopTimes.size());
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}










