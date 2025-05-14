public class Edge {
    public String fromStopId;
    public String toStopId;
    public int travelTime;
    public String roadId;

    public Edge(String from, String to, int travelTime, String routeId) {
        this.fromStopId = from;
        this.toStopId = to;
        this.travelTime = travelTime;
        this.roadId = routeId;
    }
}
