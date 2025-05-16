public class Road {
    // Identifiant unique de la ligne ou route (ex. : ligne de bus, de train, etc.)
    public String id;

    // Nom court de la ligne (ex. : "95" pour un bus, ou "S5" pour un train)
    public String shortName;

    // Nom complet de la ligne (ex. : "Gare Centrale - Delta")
    public String longName;

    // Type de transport (ex. : "BUS", "TRAM", "TRAIN", "METRO", etc.)
    public String type;

    // Constructeur de la classe Road
    public Road(String id, String shortName, String longName, String type) {
        this.id = id;
        this.shortName = shortName;
        this.longName = longName;
        this.type = type;
    }
}
