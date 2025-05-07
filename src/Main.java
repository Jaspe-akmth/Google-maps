import java.io.IOException;

public class Main {
    public static void main(String[] args) {
        long overallStartTime = System.currentTimeMillis(); // Start total execution timer

        TransportNetwork network = new TransportNetwork();

        try {
            // 1. Measure time for loading files
            String[] files = {"stops.csv", "routes.csv", "trips.csv", "stop_times.csv"};
            String[] agencies = {"DELIJN", "SNCB", "STIB", "TEC"};
            long loadFilesStartTime = System.currentTimeMillis();

            for (String agency : agencies) {
                for (String file : files) {
                    // Use loadFile method to process each file
                    network.loadFile("GTFS", agency, file);
                }
            }

            long loadFilesEndTime = System.currentTimeMillis();
            System.out.println("⏱️ Files loaded in " + (loadFilesEndTime - loadFilesStartTime) + " ms");

            // 2. Measure time for building the graph
            long buildGraphStartTime = System.currentTimeMillis();
            network.buildGraphHybrid();
            long buildGraphEndTime = System.currentTimeMillis();
            System.out.println("⏱️ Graph built in " + (buildGraphEndTime - buildGraphStartTime) + " ms");

            System.out.println("Chargement et construction du graphe terminé !");

            // 3. Measure time for pathfinding/testing
            long pathTestStartTime = System.currentTimeMillis();
            network.test("Alveringem Doornboom", "Aubange", "10:30:00");
            long pathTestEndTime = System.currentTimeMillis();
            System.out.println("⏱️ Path testing completed in " + (pathTestEndTime - pathTestStartTime) + " ms");

        } catch (IOException e) {
            e.printStackTrace();
        }

        // 4. Print total execution time
        long overallEndTime = System.currentTimeMillis();
        System.out.println("⏱️ Total execution time: " + (overallEndTime - overallStartTime) + " ms");
    }
}
