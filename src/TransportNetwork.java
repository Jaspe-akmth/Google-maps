import java.util.*;   // Importation des utilitaires Java (Map, HashMap, List, etc.)
import java.io.*;     // Pour lire des fichiers
import com.opencsv.CSVReader;
import com.opencsv.exceptions.CsvException;  // Ajoute l'import en haut du fichier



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
    public void loadStops(String filePath) throws IOException, CsvException {
        CSVReader reader = new CSVReader(new FileReader(filePath));
        List<String[]> allLines = reader.readAll();

        // Ignorer la première ligne (en-tête)
        for (int i = 1; i < allLines.size(); i++) {
            String[] parts = allLines.get(i);

            if (parts.length < 4) continue;

            String id = parts[0];
            String name = parts[1];
            double lat = Double.parseDouble(parts[2]);
            double lon = Double.parseDouble(parts[3]);

            stops.put(id, new Stop(id, name, lat, lon));
        }

        reader.close();
    }

    // ============================
    // Nouvelle méthode : charger tous les stops.csv des 4 agences
    // ============================
    public void loadAllStops(String baseFolderPath) throws IOException, CsvException {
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
        } catch (IOException | CsvException e) {
            e.printStackTrace(); // Affiche l'erreur en cas de problème
        }
    }
}



