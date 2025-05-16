public class Edge {
    // Identifiant de l'arrêt de départ (sommet source de l’arête)
    public String fromStopId;

    // Identifiant de l'arrêt d'arrivée (sommet destination de l’arête)
    public String toStopId;

    // Temps de trajet entre les deux arrêts (en secondes)
    public int travelTime;

    // Identifiant de la ligne ou du trajet emprunté (ex: ID de route ou type de lien "WALK")
    public String roadId;

    // Constructeur de l’arête
    public Edge(String from, String to, int travelTime, String routeId) {
        this.fromStopId = from;
        this.toStopId = to;
        this.travelTime = travelTime;
        this.roadId = routeId;
    }
}
