import java.util.Objects;

public class Node {
    public int stopIdHash;
    public int timeInSeconds;

    public Node(int stopIdHash, int timeInSeconds) {
        this.stopIdHash = stopIdHash;
        this.timeInSeconds = timeInSeconds;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Node)) return false;
        Node node = (Node) o;
        return stopIdHash == node.stopIdHash && timeInSeconds == node.timeInSeconds;
    }

    @Override
    public int hashCode() {
        return Objects.hash(stopIdHash, timeInSeconds);
    }
}
