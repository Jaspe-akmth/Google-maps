public class Trip {
    // Identifiant du trajet (par exemple une course spécifique d'une ligne)
    public String id;

    // Identifiant de la ligne (route) à laquelle ce trajet appartient
    public String roadId;

    // Constructeur de la classe Trip
    public Trip(String id, String roadId) {
        this.id = id;
        this.roadId = roadId;
    }
}
