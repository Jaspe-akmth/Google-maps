public class Stop {
    // Identifiant unique de l’arrêt (ex. : "STOP_4567")
    public String id;

    // Valeur de hachage de l'identifiant, utilisée pour des structures de graphe plus compactes
    public int idHash;

    // Nom de l’arrêt (ex. : "Gare Centrale", "Delta", etc.)
    public String name;

    // Latitude géographique de l’arrêt
    public double latitude;

    // Longitude géographique de l’arrêt
    public double longitude;

    // Constructeur d’un arrêt
    public Stop(String id, String name, double lat, double lon) {
        this.id = id;
        this.idHash = id.hashCode(); // Calcul du hash une seule fois pour optimiser les performances
        this.name = name;
        this.latitude = lat;
        this.longitude = lon;
    }
}
