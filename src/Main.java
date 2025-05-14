import java.io.IOException;
import java.util.List;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Config.loadDefaults();
        Config.applyArgs(args);
        if (args.length == 0) {
            System.out.println("ℹ️  Utilisation par défaut. Vous pouvez personnaliser avec :");
            System.out.println("    --walk=COEFF           (ex: 3.0 pour pénaliser la marche)");
            System.out.println("    --transfer=SECONDES    (ex: 600 pour pénaliser les changements)");
            System.out.println("    --avoid=TYPE1,TYPE2    (ex: TRAM,BUS pour les exclure)");
            System.out.println("    --costs=TYPE:COEFF,... (ex: BUS:2.0,TRAM:2.5)");
            System.out.println();
        }
    
        long overallStartTime = System.currentTimeMillis();

        TransportNetwork network = new TransportNetwork();

        try {
            String[] files = {"stops.csv", "routes.csv", "trips.csv", "stop_times.csv"};
            String[] agencies = {"DELIJN", "SNCB", "STIB", "TEC"};

            long loadFilesStartTime = System.currentTimeMillis();
            network.loadAllAgencies("GTFS", agencies, files);
            long loadFilesEndTime = System.currentTimeMillis();
            System.out.println("⏱️ Files loaded in " + (loadFilesEndTime - loadFilesStartTime) + " ms");

            long buildGraphStartTime = System.currentTimeMillis();
            network.buildGraph();
            long buildGraphEndTime = System.currentTimeMillis();
            System.out.println("⏱️ Graph built in " + (buildGraphEndTime - buildGraphStartTime) + " ms");

            System.out.println("✅ Chargement et construction du graphe terminé !");
            System.out.println("📍 Nombre d'arrêts disponibles : " + network.stops.size());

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
                    long pathTestStartTime = System.currentTimeMillis();
                    network.test(fromStop, toStop, departureTime);
                    long pathTestEndTime = System.currentTimeMillis();
                    System.out.println("⏱️ Recherche effectuée en " + (pathTestEndTime - pathTestStartTime) + " ms");
                } else {
                    System.err.println("❌ Impossible de trouver un ou les deux arrêts !");
                }
            }

        } catch (IOException e) {
            e.printStackTrace();
        }

        long overallEndTime = System.currentTimeMillis();
        System.out.println("⏱️ Temps total d'exécution : " + (overallEndTime - overallStartTime) + " ms");
    }
}
