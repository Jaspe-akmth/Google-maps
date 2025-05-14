import java.util.*;

public class Config {
    public static double WALKING_PENALTY = 2.0;
    public static int TRANSFER_PENALTY_SECONDS = 300;
    public static Set<String> FORBIDDEN_TYPES = new HashSet<>();
    public static Map<String, Double> MODE_COST_COEFF = new HashMap<>();

    public static void loadDefaults() {
        WALKING_PENALTY = 2.0;
        TRANSFER_PENALTY_SECONDS = 300;
        FORBIDDEN_TYPES = new HashSet<>();
        MODE_COST_COEFF = Map.of(
            "TRAIN", 1.0,
            "METRO", 1.2,
            "TRAM", 1.5,
            "BUS", 1.3,
            "WALK", 2.0
        );
    }

    public static void applyArgs(String[] args) {
        
        for (String arg : args) {
            if (arg.equals("--no-penalty")) {
                WALKING_PENALTY = 1.0;
                TRANSFER_PENALTY_SECONDS = 0;
                MODE_COST_COEFF = Map.of(
                    "TRAIN", 1.0,
                    "METRO", 1.0,
                    "TRAM", 1.0,
                    "BUS", 1.0,
                    "WALK", 1.0
                );
                FORBIDDEN_TYPES = new HashSet<>();
                continue;
            }

            if (arg.startsWith("--walk=")) {
                WALKING_PENALTY = Double.parseDouble(arg.substring(7));
            } else if (arg.startsWith("--transfer=")) {
                TRANSFER_PENALTY_SECONDS = Integer.parseInt(arg.substring(11));
            } else if (arg.startsWith("--avoid=")) {
                String[] types = arg.substring(8).split(",");
                FORBIDDEN_TYPES = new HashSet<>(Arrays.asList(types));
            } else if (arg.startsWith("--costs=")) {
                String[] pairs = arg.substring(8).split(",");
                for (String pair : pairs) {
                    String[] kv = pair.split(":");
                    if (kv.length == 2) {
                        MODE_COST_COEFF.put(kv[0].toUpperCase(), Double.parseDouble(kv[1]));
                    }
                }
            }
        }
    }
}
