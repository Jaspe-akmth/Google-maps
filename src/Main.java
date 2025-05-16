import java.io.IOException;
import java.util.List;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        // Chargement des valeurs de configuration par défaut
        Config.loadDefaults();

        // Application des arguments de la ligne de commande pour modifier la configuration
        Config.applyArgs(args);

        // Création du réseau de transport
        TransportNetwork network = new TransportNetwork();

        try {
            // Noms des fichiers GTFS à charger pour chaque agence
            String[] files = {"stops.csv", "routes.csv", "trips.csv", "stop_times.csv"};
            // Liste des agences de transport concernées
            String[] agencies = {"DELIJN", "SNCB", "STIB", "TEC"};

            // Mesure du temps de chargement des fichiers
            long loadFilesStartTime = System.currentTimeMillis();
            // Chargement des fichiers GTFS pour toutes les agences
            network.loadAllAgencies("GTFS", agencies, files);
            long loadFilesEndTime = System.currentTimeMillis();
            System.out.println("⏱️ Fichiers chargés en " + (loadFilesEndTime - loadFilesStartTime) + " ms");
            network.cleanUpSchedules();

            // Mesure du temps de construction du graphe
            long buildGraphStartTime = System.currentTimeMillis();
            // Construction du graphe multimodal à partir des données chargées
            network.buildGraph();
            long buildGraphEndTime = System.currentTimeMillis();
            System.out.println("⏱️ Graphe construit en " + (buildGraphEndTime - buildGraphStartTime) + " ms");

            // Scanner pour lire les requêtes utilisateur depuis la console
            Scanner scanner = new Scanner(System.in);
            while (true) {
                System.out.println("\n🔎 Entrez une requête (ou tapez 'exit' pour quitter) :");

                // Lecture du nom de l'arrêt de départ
                System.out.print("Départ : ");
                String fromStop = scanner.nextLine().trim();
                if (fromStop.equalsIgnoreCase("exit")) break;

                // Lecture du nom de l'arrêt d'arrivée
                System.out.print("Destination : ");
                String toStop = scanner.nextLine().trim();
                if (toStop.equalsIgnoreCase("exit")) break;

                // Lecture de l'heure de départ souhaitée
                System.out.print("Heure de départ (HH:MM:SS) : ");
                String departureTime = scanner.nextLine().trim();
                if (departureTime.equalsIgnoreCase("exit")) break;

                // Recherche des identifiants correspondant aux noms des arrêts
                List<String> fromIds = network.getAllStopIdsByName(fromStop);
                List<String> toIds = network.getAllStopIdsByName(toStop);

                // Vérification que les arrêts existent
                if (!fromIds.isEmpty() && !toIds.isEmpty()) {
                    // Mesure du temps de recherche de chemin
                    long pathTestStartTime = System.currentTimeMillis();
                    // Exécution de la recherche de plus court chemin
                    network.test(fromStop, toStop, departureTime);
                    long pathTestEndTime = System.currentTimeMillis();
                    System.out.println("⏱️ Recherche effectuée en " + (pathTestEndTime - pathTestStartTime) + " ms");
                } else {
                    // Affichage d’un message d’erreur si un arrêt n’est pas reconnu
                    System.err.println("❌ Impossible de trouver un ou les deux arrêts !");
                }
            }

        } catch (IOException e) {
            // Affichage des erreurs d'entrée/sortie
            e.printStackTrace();
        }

    }
}
