public class Stop {
    public String id;
    public int idHash;
    public String name;
    public double latitude;
    public double longitude;

    public Stop(String id, String name, double lat, double lon) {
        this.id = id;
        this.idHash = id.hashCode();
        this.name = name;
        this.latitude = lat;
        this.longitude = lon;
    }
}
