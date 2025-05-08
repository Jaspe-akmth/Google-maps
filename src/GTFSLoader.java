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

    public void loadFile(String baseFolderPath, String agency, String fileName) throws IOException {
        String filePath = baseFolderPath + "/" + agency + "/" + fileName;
        int numThreads = Runtime.getRuntime().availableProcessors();
        ExecutorService executorService = Executors.newFixedThreadPool(numThreads);
        List<Future<Void>> tasks = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(new FileReader(filePath), 32 * 1024)) {
            reader.readLine(); // skip header
            List<String> batch = new ArrayList<>(10_000);
            String line;
            while ((line = reader.readLine()) != null) {
                batch.add(line);
                if (batch.size() >= 10_000) {
                    List<String> linesToProcess = new ArrayList<>(batch);
                    tasks.add(executorService.submit(() -> {
                        processBatch(linesToProcess, fileName);
                        return null;
                    }));
                    batch.clear();
                }
            }

            if (!batch.isEmpty()) {
                List<String> linesToProcess = new ArrayList<>(batch);
                tasks.add(executorService.submit(() -> {
                    processBatch(linesToProcess, fileName);
                    return null;
                }));
            }

            for (Future<Void> task : tasks) {
                try {
                    task.get();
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
            String[] parts = fastSplit(line);
            try {
                switch (fileName) {
                    case "stops.csv" -> {
                        if (parts.length >= 4) {
                            Stop stop = new Stop(parts[0], parts[1], Double.parseDouble(parts[2]), Double.parseDouble(parts[3]));
                            synchronized (stops) {
                                stops.put(stop.id, stop);
                            }
                        }
                    }
                    case "routes.csv" -> {
                        if (parts.length >= 4) {
                            Route route = new Route(parts[0], parts[1], parts[2], parts[3]);
                            synchronized (routes) {
                                routes.put(String.valueOf(route.id.hashCode()), route);
                            }
                        }
                    }
                    case "trips.csv" -> {
                        if (parts.length >= 2) {
                            Trip trip = new Trip(parts[0], parts[1]);
                            synchronized (trips) {
                                trips.put(String.valueOf(trip.id.hashCode()), trip);
                            }
                        }
                    }
                    case "stop_times.csv" -> {
                        if (parts.length >= 4) {
                            StopTime stopTime = new StopTime(parts[0], parts[2], parts[1], Integer.parseInt(parts[3]));
                            if (!stops.containsKey(stopTime.stopId)) continue;

                            synchronized (stopTimes) {
                                stopTimes.add(stopTime);
                            }
                            synchronized (horairesParArret) {
                                horairesParArret.computeIfAbsent(stopTime.stopId, k -> new ArrayList<>()).add(stopTime);
                            }
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }
    }

    private String[] fastSplit(String line) {
        line = line.replace("\"", "");
        return line.split(",", -1);
    }
}
