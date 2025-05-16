public class StopInfo {
    // Identifiant de l'arrêt (ex. : "STOP_1234")
    public String stopId;

    // Heure à laquelle on peut repartir de cet arrêt (en secondes depuis minuit)
    public int availableTime;

    // Constructeur de la classe StopInfo
    public StopInfo(String stopId, int availableTime) {
        this.stopId = stopId;
        this.availableTime = availableTime;
    }

    // Getter utilisé pour comparer les horaires dans les files de priorité
    public int getAvailableTime() {
        return availableTime;
    }
}
