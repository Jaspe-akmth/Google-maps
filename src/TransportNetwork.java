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

    public static void main(String[] args) {
        long startTime = System.currentTimeMillis();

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

        long endTime = System.currentTimeMillis();
        System.out.println("Temps d'exécution total : " + (endTime - startTime) + " ms");
    }
}











