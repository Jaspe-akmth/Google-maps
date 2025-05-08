public class Utils {
    public static int parseTimeToSeconds(String time) {
        String[] parts = time.split(":");
        int h = Integer.parseInt(parts[0]);
        int m = Integer.parseInt(parts[1]);
        int s = parts.length > 2 ? Integer.parseInt(parts[2]) : 0;
        return h * 3600 + m * 60 + s;
    }

    public static double haversine(double lat1, double lon1, double lat2, double lon2) {
        final int R = 6371000;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                        Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return R * c;
    }

    public static String formatTime(int seconds) {
        int h = seconds / 3600;
        int m = (seconds % 3600) / 60;
        int s = seconds % 60;
        return String.format("%02d:%02d:%02d", h, m, s);
    }

    public static String formatLine(String routeId, String transport, String emoji, String from, int startSec, String to, int endSec) {
        String startTime = formatTime(startSec);
        String endTime = formatTime(endSec);
        if ("WALK".equals(transport)) {
            return String.format("Walk %s from %s (%s) to %s (%s)", emoji, from, startTime, to, endTime);
        } else {
            String agency = routeId != null ? routeId.split("-")[0] : "UNKNOWN";
            String vehicle = transport != null ? transport.toUpperCase() : "TRANSPORT";
            String line = "?";
            return String.format("Take %s %s %s %s from %s (%s) to %s (%s)", agency, vehicle, line, emoji, from, startTime, to, endTime);
        }
    }

    public static String getTransportEmoji(String transport) {
        if (transport == null) return "❓";
        return switch (transport.toUpperCase()) {
            case "METRO" -> "🚇";
            case "TRAM" -> "🚊";
            case "BUS" -> "🚌";
            case "TRAIN" -> "🚆";
            case "WALK" -> "🚶";
            default -> "🚍";
        };
    }
}
