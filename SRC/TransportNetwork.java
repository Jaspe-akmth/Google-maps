import java.util.*;   // Importation des utilitaires Java (Map, HashMap, List, etc.)
import java.io.*;     // Pour lire des fichiers

// Déclaration de la classe principale
public class TransportNetwork {

    // ============================
    // Classe interne : Stop
    // Représente un arrêt de transport
    // ============================
    static class Stop {
        String id;          // ID unique de l'arrêt (ex: "STIB1234")
        String name;        // Nom humain de l'arrêt (ex: "BASCULE")
        double latitude;    // Latitude GPS
        double longitude;   // Longitude GPS

        // Constructeur de Stop
        public Stop(String id, String name, double lat, double lon) {
            this.id = id;
            this.name = name;
            this.latitude = lat;
            this.longitude = lon;
        }
    }

    // ============================
    // Attribut principal : une Map qui associe un ID à un objet Stop
    // ============================
    Map<String, Stop> stops = new HashMap<>();

    // ============================
    // Méthode pour charger un fichier stops.csv donné
    // ============================
    public void loadStops(String filePath) throws IOException {
        BufferedReader reader = new BufferedReader(new FileReader(filePath)); // Ouvre le fichier en lecture
        String line;

        reader.readLine(); // Ignore la première ligne (les titres des colonnes)

        while ((line = reader.readLine()) != null) {
            String[] parts = line.split(","); // Découpe la ligne par les virgules

            // Attention : vérifier qu'il y a au moins 4 colonnes
            if (parts.length < 4) continue;

            String id = parts[0];
            String name = parts[1];
            double lat = Double.parseDouble(parts[2]);
            double lon = Double.parseDouble(parts[3]);

            stops.put(id, new Stop(id, name, lat, lon)); // Ajoute le Stop à la map
        }

        reader.close(); // Ferme le fichier
    }

    // ============================
    // Nouvelle méthode : charger tous les stops.csv des 4 agences
    // ============================
    public void loadAllStops(String baseFolderPath) throws IOException {
        // Liste des agences disponibles
        String[] agencies = {"DELIJN", "SNCB", "STIB", "TEC"};

        // Pour chaque agence, on charge son fichier stops.csv
        for (String agency : agencies) {
            String fullPath = baseFolderPath + "/" + agency + "/stops.csv"; // Exemple: "GTFS/STIB/stops.csv"
            loadStops(fullPath);
        }
    }

    // ============================
    // Méthode pour afficher tous les arrêts chargés
    // ============================
    public void printStops() {
        for (Stop stop : stops.values()) {
            System.out.println(stop.id + " - " + stop.name + " (" + stop.latitude + ", " + stop.longitude + ")");
        }
    }

    // ============================
    // Le main() : point de départ de l'application
    // ============================
    public static void main(String[] args) {
        TransportNetwork network = new TransportNetwork(); // Crée un nouveau réseau de transport

        try {
            // Charge tous les stops des différentes agences
            network.loadAllStops("GTFS"); // Ici, "GTFS" est le dossier principal non zippé
            network.printStops();          // Affiche tous les arrêts chargés
        } catch (IOException e) {
            e.printStackTrace(); // Affiche l'erreur en cas de problème
        }
    }
}

}

