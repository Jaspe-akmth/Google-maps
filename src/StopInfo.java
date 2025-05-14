public class StopInfo {
    public String stopId;
    public int availableTime;

    public StopInfo(String stopId, int availableTime) {
        this.stopId = stopId;
        this.availableTime = availableTime;
    }

    public int getAvailableTime() {
        return availableTime;
    }
}
