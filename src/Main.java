import java.io.IOException;
import java.util.List;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        long globalStart = System.currentTimeMillis();

        TransportNetwork network = new TransportNetwork();
        try {
            long t;

            t = System.currentTimeMillis();
            network.loadStops("GTFS");
            System.out.println("✅ loadStops terminé en " + (System.currentTimeMillis() - t) + " ms");

            t = System.currentTimeMillis();
            network.loadRoutes("GTFS");
            System.out.println("✅ loadRoutes terminé en " + (System.currentTimeMillis() - t) + " ms");

            t = System.currentTimeMillis();
            network.loadTrips("GTFS");
            System.out.println("✅ loadTrips terminé en " + (System.currentTimeMillis() - t) + " ms");

            t = System.currentTimeMillis();
            network.loadStopTimes("GTFS");
            System.out.println("✅ loadStopTimes terminé en " + (System.currentTimeMillis() - t) + " ms");

            t = System.currentTimeMillis();
            network.buildGraphHybrid();
            System.out.println("✅ buildGraphHybrid terminé en " + (System.currentTimeMillis() - t) + " ms");

            System.out.println("✅ Chargement et construction du graphe terminé !");
            System.out.println("📍 Nombre d'arrêts disponibles : " + network.stops.size());

            // Boucle interactive
            Scanner scanner = new Scanner(System.in);
            while (true) {
                System.out.println("\n🔎 Entrez une requête (ou tapez 'exit' pour quitter) :");

                System.out.print("Départ : ");
                String fromStop = scanner.nextLine().trim();
                if (fromStop.equalsIgnoreCase("exit")) break;

                System.out.print("Destination : ");
                String toStop = scanner.nextLine().trim();
                if (toStop.equalsIgnoreCase("exit")) break;

                System.out.print("Heure de départ (HH:MM:SS) : ");
                String departureTime = scanner.nextLine().trim();
                if (departureTime.equalsIgnoreCase("exit")) break;

                List<String> fromIds = network.getAllStopIdsByName(fromStop);
                List<String> toIds = network.getAllStopIdsByName(toStop);

                if (!fromIds.isEmpty() && !toIds.isEmpty()) {
                    long queryStart = System.currentTimeMillis();
                    network.test(fromStop, toStop, departureTime);
                    long queryEnd = System.currentTimeMillis();
                    System.out.println("⏱️ Temps de calcul de l'itinéraire : " + (queryEnd - queryStart) + " ms");
                } else {
                    System.err.println("❌ Impossible de trouver un ou les deux arrêts !");
                }
            }

        } catch (IOException e) {
            e.printStackTrace();
        }

        long globalEnd = System.currentTimeMillis();
        System.out.println("\n🕒 Temps d'exécution total : " + (globalEnd - globalStart) + " ms");
    }
}
