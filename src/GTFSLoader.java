import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public class GTFSLoader {
    // Structures partagées dans lesquelles seront stockées les données chargées
    private final Map<String, Stop> stops;
    private final Map<String, Road> roads;
    private final Map<String, Trip> trips;
    private final List<StopTime> stopTimes;
    private final Map<String, List<StopTime>> schedulesByStop;

    // Constructeur de GTFSLoader prenant les références des structures de données à remplir
    public GTFSLoader(Map<String, Stop> stops,
                      Map<String, Road> roads,
                      Map<String, Trip> trips,
                      List<StopTime> stopTimes,
                      Map<String, List<StopTime>> schedulesByStop) {
        this.stops = stops;
        this.roads = roads;
        this.trips = trips;
        this.stopTimes = stopTimes;
        this.schedulesByStop = schedulesByStop;
    }

    // Méthode d’utilitaire pour séparer rapidement une ligne CSV (sans guillemets)
    private String[] fastSplit(String line) {
        line = line.replace("\"", ""); // Suppression des guillemets
        return line.split(",", -1);   // Découpage CSV (avec champs vides)
    }

    // Charge un fichier GTFS (stops.csv, routes.csv, etc.) pour une agence donnée
    public void loadFile(String baseFolderPath, String agency, String fileName) throws IOException {
        String filePath = baseFolderPath + "/" + agency + "/" + fileName;

        // Création d’un pool de threads basé sur le nombre de cœurs du processeur
        int numThreads = Runtime.getRuntime().availableProcessors();
        ExecutorService executorService = Executors.newFixedThreadPool(numThreads);

        List<Future<Void>> tasks = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(new FileReader(filePath), 32 * 1024)) { // buffer 32 KB
            reader.readLine(); // Ignore l'en-tête CSV
            List<String> batch = new ArrayList<>(10_000); // Lot de 10 000 lignes à traiter en parallèle

            String line;
            while ((line = reader.readLine()) != null) {
                batch.add(line);
                // Dès qu’on atteint la taille de lot, on traite en tâche parallèle
                if (batch.size() >= 10_000) {
                    List<String> linesToProcess = new ArrayList<>(batch); // copie du lot
                    tasks.add(executorService.submit(() -> {
                        processBatch(linesToProcess, fileName);
                        return null;
                    }));
                    batch.clear(); // On recommence un nouveau lot
                }
            }

            // Traitement du dernier lot, s’il reste des lignes
            if (!batch.isEmpty()) {
                List<String> linesToProcess = new ArrayList<>(batch);
                tasks.add(executorService.submit(() -> {
                    processBatch(linesToProcess, fileName);
                    return null;
                }));
            }

            // Attente de la fin de toutes les tâches
            for (Future<Void> task : tasks) {
                try {
                    task.get(); // Bloque jusqu'à la fin du traitement
                } catch (Exception e) {
                    e.printStackTrace(); // Affiche l’erreur si une tâche échoue
                }
            }
        } finally {
            executorService.shutdown(); // Libération des threads
        }
    }

    // Méthode appelée pour traiter un lot de lignes (selon le fichier concerné)
    private void processBatch(List<String> batch, String fileName) {
        for (String line : batch) {
            String[] parts = fastSplit(line); // Découpage rapide CSV

            try {
                switch (fileName) {
                    // Traitement de stops.csv
                    case "stops.csv" -> {
                        if (parts.length >= 4) {
                            Stop stop = new Stop(
                                    parts[0],                         // stop_id
                                    parts[1],                         // stop_name
                                    Double.parseDouble(parts[2]),     // latitude
                                    Double.parseDouble(parts[3])      // longitude
                            );
                            synchronized (stops) {
                                stops.put(stop.id, stop); // Ajout thread-safe
                            }
                        }
                    }

                    // Traitement de routes.csv
                    case "routes.csv" -> {
                        if (parts.length >= 4) {
                            Road route = new Road(
                                    parts[0], parts[1], parts[2], parts[3]
                            );
                            synchronized (roads) {
                                roads.put(String.valueOf(route.id.hashCode()), route); // Utilise hashCode comme clé
                            }
                        }
                    }

                    // Traitement de trips.csv
                    case "trips.csv" -> {
                        if (parts.length >= 2) {
                            Trip trip = new Trip(parts[0], parts[1]);
                            synchronized (trips) {
                                trips.put(String.valueOf(trip.id.hashCode()), trip);
                            }
                        }
                    }

                    // Traitement de stop_times.csv
                    case "stop_times.csv" -> {
                        if (parts.length >= 4) {
                            StopTime stopTime = new StopTime(
                                    parts[0],                // trip_id
                                    parts[2],                // stop_id
                                    parts[1],                // departure_time
                                    Integer.parseInt(parts[3]) // stop_sequence
                            );

                            // On ignore les stop_times associés à un arrêt inconnu
                            if (!stops.containsKey(stopTime.stopId)) continue;

                            synchronized (stopTimes) {
                                stopTimes.add(stopTime); // Ajout à la liste globale
                            }

                            synchronized (schedulesByStop) {
                                schedulesByStop
                                        .computeIfAbsent(stopTime.stopId, k -> new ArrayList<>())
                                        .add(stopTime); // Ajout dans les horaires par arrêt
                            }
                        }
                    }
                }
            } catch (Exception e) {
                // Silencieusement ignorer les lignes mal formées ou corrompues
            }
        }
    }
}
