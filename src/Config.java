import java.util.*;

public class Config {
    // Coefficient de pénalité pour les trajets à pied (plus il est élevé, moins on favorise la marche)
    public static double WALKING_PENALTY = 2.0;

    // Pénalité temporelle appliquée lors des correspondances entre trajets (en secondes)
    public static int TRANSFER_PENALTY_SECONDS = 300;

    // Types de transport à éviter (ex. : BUS, TRAM, etc.)
    public static Set<String> FORBIDDEN_TYPES = new HashSet<>();

    // Coefficients de coût pour chaque mode de transport
    public static Map<String, Double> MODE_COST_COEFF = new HashMap<>();

    // Méthode pour initialiser les valeurs par défaut
    public static void loadDefaults() {
        WALKING_PENALTY = 2.0;
        TRANSFER_PENALTY_SECONDS = 300;
        FORBIDDEN_TYPES = new HashSet<>();
        // Définition des coefficients de coût pour chaque mode
        MODE_COST_COEFF = Map.of(
                "TRAIN", 1.0,
                "METRO", 1.2,
                "TRAM", 1.5,
                "BUS", 1.3,
                "WALK", 2.0
        );
    }

    // Méthode pour appliquer les arguments passés via la ligne de commande
    public static void applyArgs(String[] args) {
        for (String arg : args) {
            // Si l'on souhaite désactiver toutes les pénalités (marche et correspondances)
            if (arg.equals("--no-penalty")) {
                WALKING_PENALTY = 1.0;
                TRANSFER_PENALTY_SECONDS = 0;
                // Tous les modes ont un coût identique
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

            // Spécification d'un nouveau coefficient de marche
            if (arg.startsWith("--walk=")) {
                WALKING_PENALTY = Double.parseDouble(arg.substring(7));
            }
            // Spécification d'une nouvelle pénalité de correspondance
            else if (arg.startsWith("--transfer=")) {
                TRANSFER_PENALTY_SECONDS = Integer.parseInt(arg.substring(11));
            }
            // Exclusion de certains modes de transport (séparés par des virgules)
            else if (arg.startsWith("--avoid=")) {
                String[] types = arg.substring(8).split(",");
                FORBIDDEN_TYPES = new HashSet<>(Arrays.asList(types));
            }
            // Redéfinition des coefficients de coût pour chaque mode (ex: BUS:2.0,METRO:1.1)
            else if (arg.startsWith("--costs=")) {
                String[] pairs = arg.substring(8).split(",");
                for (String pair : pairs) {
                    String[] kv = pair.split(":");
                    if (kv.length == 2) {
                        // Mise à jour ou ajout du coefficient pour un mode de transport
                        MODE_COST_COEFF.put(kv[0].toUpperCase(), Double.parseDouble(kv[1]));
                    }
                }
            }
        }
    }
}
