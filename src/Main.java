import java.io.IOException;
import java.util.List;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        long startTime = System.currentTimeMillis();

        TransportNetwork network = new TransportNetwork();
        try {
            network.loadStops("GTFS");
            network.loadRoutes("GTFS");
            network.loadTrips("GTFS");
            network.loadStopTimes("GTFS");

            network.buildGraphHybrid();

            System.out.println("✅ Chargement et construction du graphe terminé !");
            System.out.println("📍 Nombre d'arrêts disponibles : " + network.stops.size());

            // Boucle interactive pour requêtes utilisateur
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
                    network.test(fromStop, toStop, departureTime);
                } else {
                    System.err.println("❌ Impossible de trouver un ou les deux arrêts !");
                }
            }

        } catch (IOException e) {
            e.printStackTrace();
        }

        long endTime = System.currentTimeMillis();
        System.out.println("\n🕒 Temps d'exécution total : " + (endTime - startTime) + " ms");
    }
}
