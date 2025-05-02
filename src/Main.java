import java.io.IOException;

public class Main {
    public static void main(String[] args) {
        long startTime = System.currentTimeMillis();

        TransportNetwork network = new TransportNetwork();
        try {
            network.loadStops("GTFS");
            network.loadRoutes("GTFS");
            network.loadTrips("GTFS");
            network.loadStopTimes("GTFS");

            //System.out.println("Nombre stops : " + network.stops.size());
            //System.out.println("Nombre de routes : " + network.routes.size());
            //System.out.println("Nombre de trips : " + network.trips.size());
            //System.out.println("Nombre stoptime programmés : " + network.stopTimes.size());

            network.buildGraphHybrid();

            System.out.println("Chargement et construction du graphe terminé !");

            //network.test("MICHEL-ANGE", "SCHUMAN", "04:29:00");
            //network.test("MEISER", "DA VINCI", "12:29:00");
            //network.test("TRONE", "SCHUMAN", "12:29:00");
            network.test("Alveringem Doornboom", "Aubange", "10:30:00");

        } catch (IOException e) {
            e.printStackTrace();
        }

        long endTime = System.currentTimeMillis();
        System.out.println("Temps d'exécution total : " + (endTime - startTime) + " ms");
    }
}
