public class Main {
    public static void main(String[] args) {
        long overallStartTime = System.currentTimeMillis();

        TransportNetwork network = new TransportNetwork();

        try {
            String[] files = {"stops.csv", "routes.csv", "trips.csv", "stop_times.csv"};
            String[] agencies = {"DELIJN", "SNCB", "STIB", "TEC"};

            long loadStart = System.currentTimeMillis();
            network.loadAllAgencies("GTFS", agencies, files);
            long loadEnd = System.currentTimeMillis();
            System.out.println("⏱️ Files loaded in " + (loadEnd - loadStart) + " ms");

            network.cleanUpSchedules();


            long graphStart = System.currentTimeMillis();
            network.buildGraph();
            long graphEnd = System.currentTimeMillis();
            System.out.println("⏱️ Graph built in " + (graphEnd - graphStart) + " ms");

            //Test
            String from = "tubize";
            String to = "Brussels Airport-Zaventem";

            String time = "10:30:00";

            network.test(from, to, time);

        } catch (Exception e) {
            e.printStackTrace();
        }

        long overallEndTime = System.currentTimeMillis();
        System.out.println("⏱️ Total execution time: " + (overallEndTime - overallStartTime) + " ms");
    }
}
