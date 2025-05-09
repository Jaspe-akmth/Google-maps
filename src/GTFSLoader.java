import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public class GTFSLoader {
    private final Map<String, Stop> stops;
    private final Map<String, Route> routes;
    private final Map<String, Trip> trips;
    private final List<StopTime> stopTimes;
    private final Map<String, List<StopTime>> horairesParArret;

    public GTFSLoader(Map<String, Stop> stops,
                      Map<String, Route> routes,
                      Map<String, Trip> trips,
                      List<StopTime> stopTimes,
                      Map<String, List<StopTime>> horairesParArret) {
        this.stops = stops;
        this.routes = routes;
        this.trips = trips;
        this.stopTimes = stopTimes;
        this.horairesParArret = horairesParArret;
    }

    private String[] fastSplit(String line) {
        line = line.replace("\"", "");
        return line.split(",", -1);
    }

    public void loadFile(String baseFolderPath, String agency, String fileName) throws IOException {
        String filePath = baseFolderPath + "/" + agency + "/" + fileName;

        // Choose optimal thread pool size based on logical processors
        int numThreads = Runtime.getRuntime().availableProcessors();
        ExecutorService executorService = Executors.newFixedThreadPool(numThreads);

        List<Future<Void>> tasks = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(filePath), 32 * 1024)) { // Large 32 KB buffer
            reader.readLine(); // Skip header
            List<String> batch = new ArrayList<>(10_000); // Batch for parallel processing

            String line;
            while ((line = reader.readLine()) != null) {
                batch.add(line);
                if (batch.size() >= 10_000) { // Process in batches
                    List<String> linesToProcess = new ArrayList<>(batch);
                    tasks.add(executorService.submit(() -> {
                        processBatch(linesToProcess, fileName);
                        return null; // Void callable
                    }));
                    batch.clear();
                }
            }

            // Process remaining lines
            if (!batch.isEmpty()) {
                List<String> linesToProcess = new ArrayList<>(batch);
                tasks.add(executorService.submit(() -> {
                    processBatch(linesToProcess, fileName);
                    return null;
                }));
            }

            // Wait for all tasks to complete
            for (Future<Void> task : tasks) {
                try {
                    task.get(); // Block until task is complete
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        } finally {
            executorService.shutdown();
        }
    }


    private void processBatch(List<String> batch, String fileName) {
        for (String line : batch) {
            String[] parts = fastSplit(line); // Fast splitting
            try {
                switch (fileName) {
                    case "stops.csv" -> {
                        if (parts.length >= 4) {
                            Stop stop = new Stop(
                                    parts[0],                // Stop ID
                                    parts[1],                // Stop name
                                    Double.parseDouble(parts[2]), // Latitude
                                    Double.parseDouble(parts[3])  // Longitude
                            );
                            synchronized (stops) { // Thread-safe update for shared resource
                                stops.put(stop.id, stop);
                            }
                        }
                    }
                    case "routes.csv" -> {
                        if (parts.length >= 4) {
                            Route route = new Route(
                                    parts[0], parts[1],
                                    parts[2], parts[3]
                            );
                            synchronized (routes) { // Thread-safe update for shared resource
                                routes.put(String.valueOf(route.id.hashCode()), route);
                            }
                        }
                    }
                    case "trips.csv" -> {
                        if (parts.length >= 2) {
                            Trip trip = new Trip(parts[0], parts[1]);
                            synchronized (trips) { // Thread-safe update for shared resource
                                trips.put(String.valueOf(trip.id.hashCode()), trip);
                            }
                        }
                    }
                    case "stop_times.csv" -> {
                        if (parts.length >= 4) {
                            StopTime stopTime = new StopTime(
                                    parts[0],                // Trip ID
                                    parts[2],                // Stop ID
                                    parts[1],                // Departure time
                                    Integer.parseInt(parts[3]) // Stop sequence
                            );

                            if (!stops.containsKey(stopTime.stopId)) continue; // Skip invalid stop

                            synchronized (stopTimes) { // Thread-safe update for stopTimes list
                                stopTimes.add(stopTime);
                            }
                            synchronized (horairesParArret) { // Thread-safe update for horairesParArret
                                horairesParArret
                                        .computeIfAbsent(stopTime.stopId, k -> new ArrayList<>())
                                        .add(stopTime);
                            }
                        }
                    }
                }
            } catch (Exception e) {
                // Skip invalid rows
            }
        }
    }

}
