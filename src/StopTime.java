public class StopTime {
    public String tripId;
    public String stopId;
    public int departureSeconds;
    public int stopSequence;

    public StopTime(String tripId, String stopId, String departureTime, int stopSequence) {
        this.tripId = tripId;
        this.stopId = stopId;
        this.departureSeconds = Utils.parseTimeToSeconds(departureTime);
        this.stopSequence = stopSequence;
    }
}
