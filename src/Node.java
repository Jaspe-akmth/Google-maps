import java.util.Objects;

public class Node {
    // Hash de l'identifiant de l'arrêt (pour économiser de la mémoire et accélérer les comparaisons)
    public int stopIdHash;

    // Heure d'arrivée ou de passage à l’arrêt, exprimée en secondes depuis minuit
    public int timeInSeconds;

    // Constructeur d’un nœud du graphe
    public Node(int stopIdHash, int timeInSeconds) {
        this.stopIdHash = stopIdHash;
        this.timeInSeconds = timeInSeconds;
    }

    // Méthode pour comparer deux nœuds : ils sont égaux si même arrêt ET même heure
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Node)) return false;
        Node node = (Node) o;
        return stopIdHash == node.stopIdHash && timeInSeconds == node.timeInSeconds;
    }

    // Génère un code de hachage basé sur les deux attributs (utilisé par les structures comme HashMap ou HashSet)
    @Override
    public int hashCode() {
        return Objects.hash(stopIdHash, timeInSeconds);
    }
}
