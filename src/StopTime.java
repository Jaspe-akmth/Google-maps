public class StopTime {
    // Identifiant du trajet (trip) auquel cet horaire appartient
    public String tripId;

    // Identifiant de l'arrêt concerné par ce passage
    public String stopId;

    // Heure de départ à cet arrêt, convertie en secondes depuis minuit
    public int departureSeconds;

    // Ordre de passage dans le trajet (important pour reconstituer les étapes d’un trajet)
    public int stopSequence;

    // Constructeur d’un horaire d’arrêt
    public StopTime(String tripId, String stopId, String departureTime, int stopSequence) {
        this.tripId = tripId;
        this.stopId = stopId;
        this.departureSeconds = Utils.parseTimeToSeconds(departureTime); // conversion "HH:MM:SS" → secondes
        this.stopSequence = stopSequence;
    }
}
