import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

public class PathFinder {
    private final Map<String, List<Edge>> graph;
    private final Map<String, List<StopTime>> horairesParArret;
    private final Map<String, Route> routes;
    private final Map<String, Stop> stops;
    private final Map<String, Trip> trips;
    private final Map<String, Map<Integer, Integer>> nextTimeMemo = new ConcurrentHashMap<>();

    public PathFinder(Map<String, List<Edge>> graph,
                      Map<String, List<StopTime>> horairesParArret,
                      Map<String, Route> routes,
                      Map<String, Stop> stops,
                      Map<String, Trip> trips) {
        this.graph = graph;
        this.horairesParArret = horairesParArret;
        this.routes = routes;
        this.stops = stops;
        this.trips = trips;
    }

    public static class PathResult {
        public final String destinationStop;
        public final Map<String, String> previous;
        public final Map<String, Integer> distances;
        public final int totalDuration;

        public PathResult(String dest, Map<String, String> prev, Map<String, Integer> dist, int duration) {
            this.destinationStop = dest;
            this.previous = prev;
            this.distances = dist;
            this.totalDuration = duration;
        }
    }

    public PathResult findShortestPathHybrid(String startStopId, String endStopId, String departureTimeStr) {
        int departureTime = Utils.parseTimeToSeconds(departureTimeStr);
        PriorityQueue<StopInfo> queue = new PriorityQueue<>(Comparator.comparingInt(StopInfo::getAvailableTime));
        Map<String, Integer> distances = new HashMap<>();
        Map<String, String> previous = new HashMap<>();

        Integer startAvailable = memoizedNextAvailable(startStopId, departureTime);
        if (startAvailable == null) return null;

        queue.add(new StopInfo(startStopId, startAvailable));
        distances.put(startStopId, startAvailable);

        while (!queue.isEmpty()) {
            StopInfo current = queue.poll();
            String currentStop = current.stopId;
            int currentTime = current.availableTime;

            System.out.println("🚏 [PATHFINDING] Arrêt actuel : " + currentStop + " | Heure d'arrivée : " + secondsToTimeFormat(currentTime));

            if (currentStop.equals(endStopId)) {
                int totalDuration = (distances.get(currentStop) - distances.get(startStopId)) / 60;
                return new PathResult(currentStop, previous, distances, totalDuration);
            }

            for (Edge edge : graph.getOrDefault(currentStop, Collections.emptyList())) {
                int candidateTime = currentTime + edge.travelTime;
                System.out.println("🔄 [TRAVEL] Vers : " + edge.toStopId + " | Temps de trajet : " + edge.travelTime + " sec | Heure estimée : " + secondsToTimeFormat(candidateTime));

                Integer nextAvailable = memoizedNextAvailable(edge.toStopId, candidateTime);

                if (nextAvailable != null && (!distances.containsKey(edge.toStopId) || nextAvailable < distances.get(edge.toStopId))) {
                    distances.put(edge.toStopId, nextAvailable);
                    previous.put(edge.toStopId, currentStop);
                    queue.add(new StopInfo(edge.toStopId, nextAvailable));
                    System.out.println("✅ [PATH] Chemin validé vers " + edge.toStopId + " | Heure d'arrivée : " + secondsToTimeFormat(nextAvailable));
                } else {
                    System.out.println("❌ [PATH] Aucun départ trouvé vers " + edge.toStopId + " après " + secondsToTimeFormat(candidateTime));
                }
            }


        }

        return null;
    }


    // Ajout d'un compteur de tentatives pour éviter les boucles infinies
    // Ajout d'un compteur de tentatives pour éviter les boucles infinies
    private final Map<String, Integer> retryCounter = new ConcurrentHashMap<>();

    // Ajout d'un compteur de tentatives pour éviter les boucles infinies

    // Ajout d'un compteur de tentatives pour éviter les boucles infinies

    // Ajout d'un compteur de tentatives pour éviter les boucles infinies

    private Integer memoizedNextAvailable(String stopId, int afterTime) {
        Map<Integer, Integer> cacheForStop = nextTimeMemo.computeIfAbsent(stopId, k -> new ConcurrentHashMap<>());
        Integer cachedTime = cacheForStop.get(afterTime);

        // 🔄 Incrémentation du compteur
        retryCounter.put(stopId, retryCounter.getOrDefault(stopId, 0) + 1);

        // 🚫 Si on dépasse 5 tentatives sur le même arrêt, on force le recalcul
        if (retryCounter.get(stopId) > 5) {
            System.out.println("⚠️ [FORCE RECALCUL] Trop de tentatives sur " + stopId + ". Recalcul forcé.");
            cacheForStop.clear(); // 🔥 On vide complètement le cache pour cet arrêt
            retryCounter.put(stopId, 0); // On réinitialise le compteur

            Integer recalculatedTime = findNextAvailableTime(stopId, afterTime);

            if (recalculatedTime != null) {
                int recalculatedDifference = recalculatedTime - afterTime;

                // ✅ On accepte les horaires entre 5 et 15 minutes
                if (recalculatedDifference >= 300 && recalculatedDifference <= 900) {
                    cacheForStop.put(afterTime, recalculatedTime);
                    System.out.println("🔄 [RECALCUL] Nouveau départ trouvé pour " + stopId + " : " + secondsToTimeFormat(recalculatedTime));
                    return recalculatedTime;
                } else {
                    System.out.println("❌ [RECALCUL REJETÉ] Départ trop proche ou trop loin pour " + stopId);
                }
            }
            return null;
        }

        if (cachedTime != null) {
            int difference = cachedTime - afterTime;

            // 🚨 Vérification stricte
            if (difference < 300 || difference > 900) {
                System.out.println("🚫 [CACHE INVALIDATION] Départ invalide pour " + stopId + ", recalcul nécessaire.");
                cacheForStop.remove(afterTime); // 🔥 Supprimer définitivement si le recalcul échoue
                retryCounter.put(stopId, 0);  // 🔄 Réinitialisation du compteur
                return null;
            } else {
                System.out.println("✅ [CACHE HIT] " + stopId);
                return cachedTime;
            }
        }

        // 🔍 Log minimal lors de l'arrivée à l'arrêt
        System.out.println("⌚ [ARRIVÉE] à l'arrêt " + stopId);

        Integer nextTime = findNextAvailableTime(stopId, afterTime);
        if (nextTime != null) {
            int difference = nextTime - afterTime;

            // ✅ On n'insère dans le cache que si le départ respecte l'attente de 5 à 15 minutes (strictement)
            if (difference >= 300 && difference <= 900) {
                cacheForStop.put(afterTime, nextTime);
                System.out.println("✅ [CACHE INSERT] " + stopId);
            } else {
                System.out.println("❌ [INSERT REJETÉ] " + stopId + " | Départ trop proche ou trop loin.");
                cacheForStop.remove(afterTime); // 🔥 Supprimer définitivement si l'insertion échoue
            }
        } else {
            System.out.println("❌ [CACHE MISS] " + stopId + " | Aucun départ trouvé.");
        }
        return nextTime;
    }





















    private String secondsToTimeFormat(int seconds) {
        int h = seconds / 3600;
        int m = (seconds % 3600) / 60;
        int s = seconds % 60;
        return String.format("%02d:%02d:%02d", h, m, s);
    }


    private Integer findNextAvailableTime(String stopId, int afterTime) {
        List<StopTime> horaires = horairesParArret.get(stopId);
        if (horaires == null) {
            System.out.println("❌ [ERREUR] Aucun horaire trouvé pour l'arrêt : " + stopId);
            return null;
        }

        horaires.sort(Comparator.comparingInt(st -> st.departureSeconds));

        // On parcourt les horaires à partir de "afterTime"
        for (StopTime st : horaires) {
            if (st.departureSeconds >= afterTime) {
                int diff = st.departureSeconds - afterTime;

                if (diff >= 300 && diff <= 900) {
                    System.out.println("✅ [DÉPART VALIDE] Prochain départ trouvé pour " + stopId + " : " + secondsToTimeFormat(st.departureSeconds));
                    return st.departureSeconds;
                } else {
                    System.out.println("❌ [DÉPART REJETÉ] Le départ est à " + secondsToTimeFormat(st.departureSeconds) + " mais il ne respecte pas l'attente de 5 à 15 minutes.");
                }
            }
        }

        System.out.println("❌ [AUCUN DÉPART] Aucun départ trouvé pour " + stopId + " après " + secondsToTimeFormat(afterTime));
        return null;
    }
















    public List<String> getAllStopIdsByName(String name) {
        List<String> result = new ArrayList<>();
        for (Stop stop : stops.values()) {
            if (stop.name.equalsIgnoreCase(name)) {
                if (horairesParArret.containsKey(stop.id) && !horairesParArret.get(stop.id).isEmpty()) {
                    result.add(stop.id);
                }
            }
        }
        return result;
    }

    public void test(String startStopName, String endStopName, String departureTimeStr) {
        List<String> startIds = getAllStopIdsByName(startStopName);
        List<String> endIds = getAllStopIdsByName(endStopName);

        if (startIds.isEmpty() || endIds.isEmpty()) {
            System.out.println("❌ Aucun arrêt valide trouvé.");
            return;
        }

        ExecutorService executor = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());
        List<Callable<Void>> tasks = new ArrayList<>();
        AtomicInteger bestDuration = new AtomicInteger(Integer.MAX_VALUE);
        AtomicReference<PathResult> bestPath = new AtomicReference<>();
        AtomicInteger totalTests = new AtomicInteger(0);
        long globalStart = System.currentTimeMillis();

        for (String sid : startIds) {
            for (String eid : endIds) {
                if (sid.equals(eid)) continue;

                String source = sid;
                String target = eid;

                tasks.add(() -> {
                    long startTime = System.currentTimeMillis();
                    PathResult result = findShortestPathHybrid(source, target, departureTimeStr);
                    long elapsed = System.currentTimeMillis() - startTime;

                    totalTests.incrementAndGet();

                    if (result != null) {
                        System.out.println("✅ " + source + " → " + target + " : " + result.totalDuration + " min [" + elapsed + " ms]");
                        synchronized (bestPath) {
                            if (result.totalDuration < bestDuration.get()) {
                                bestDuration.set(result.totalDuration);
                                bestPath.set(result);
                            }
                        }
                    } else {
                        System.out.println("❌ " + source + " → " + target + " : chemin introuvable [" + elapsed + " ms]");
                    }

                    return null;
                });
            }
        }

        try {
            executor.invokeAll(tasks);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            executor.shutdown();
        }

        System.out.println("📝 " + totalTests.get() + " chemins testés en " + (System.currentTimeMillis() - globalStart) + " ms");

        if (bestPath.get() != null) {
            printPath(bestPath.get().destinationStop, bestPath.get().previous, bestPath.get().distances);
        } else {
            System.out.println("❌ Aucun chemin valide trouvé.");
        }
    }

    private String getStopName(String stopId) {
        Stop stop = stops.get(stopId);
        return stop != null ? stop.name : stopId;
    }


    private String formatTime(int seconds) {
        int h = seconds / 3600;
        int m = (seconds % 3600) / 60;
        int s = seconds % 60;
        return String.format("%02d:%02d:%02d", h, m, s);
    }

    private String formatLine(String routeId, String transport, String emoji, String from, int startSec, String to, int endSec) {
        String startTime = formatTime(startSec);
        String endTime = formatTime(endSec);
        if ("WALK".equals(transport)) {
            return String.format("Walk %s from %s (%s) to %s (%s)", emoji, from, startTime, to, endTime);
        } else {
            Route route = routeId != null ? routes.getOrDefault(routeId.hashCode() + "", null) : null;
            String agency = routeId != null ? routeId.split("-")[0] : "UNKNOWN";
            String vehicle = (route != null) ? route.type.toUpperCase() : "TRANSPORT";
            String line = (route != null) ? route.shortName : "?";
            return String.format("Take %s %s %s %s from %s (%s) to %s (%s)", agency, vehicle, line, emoji, from, startTime, to, endTime);
        }
    }



    private String getTransportEmoji(String transport) {
        if (transport == null) return "❓";
        switch (transport.toUpperCase()) {
            case "METRO": return "🚇";
            case "TRAM": return "🚊";
            case "BUS": return "🚌";
            case "TRAIN": return "🚆";
            case "WALK": return "🚶";
            default: return "🚍";
        }
    }



    public void printPath(String destinationStop, Map<String, String> previous, Map<String, Integer> distances) {
        List<String> path = new ArrayList<>();
        String step = destinationStop;
        while (step != null) {
            path.add(step);
            step = previous.get(step);
        }
        Collections.reverse(path);

        System.out.println("\n🧭 Itinéraire détaillé :");

        String previousTransport = null;
        String previousRouteId = null;
        String startStopId = path.get(0);
        int startTime = distances.get(startStopId);

        for (int i = 1; i < path.size(); i++) {
            String fromId = path.get(i - 1);
            String toId = path.get(i);

            List<Edge> edges = graph.getOrDefault(fromId, Collections.emptyList());
            Edge edgeUsed = null;
            for (Edge edge : edges) {
                if (edge.toStopId.equals(toId)) {
                    edgeUsed = edge;
                    break;
                }
            }

            if (edgeUsed == null) continue;

            String currentRouteId = edgeUsed.routeId;
            String currentTransportType = (currentRouteId == null || currentRouteId.equals("WALK")) ? "WALK" : routes.getOrDefault(currentRouteId.hashCode() + "", new Route("", "", "", "")).type;
            String emoji = getTransportEmoji(currentTransportType);

            boolean isNewSegment = !Objects.equals(currentRouteId, previousRouteId) || currentRouteId == null;

            if (isNewSegment) {
                if (previousRouteId != null) {
                    String endStopName = getStopName(fromId);
                    int endTime = distances.get(fromId);
                    System.out.println(formatLine(previousRouteId, previousTransport, emoji, getStopName(startStopId), startTime, endStopName, endTime));
                }
                startStopId = fromId;
                startTime = distances.get(fromId);
                previousTransport = currentTransportType;
                previousRouteId = currentRouteId;
            }
        }

        // Dernier segment
        int endTime = distances.get(destinationStop);
        String endStopName = getStopName(destinationStop);
        System.out.println(formatLine(previousRouteId, previousTransport, getTransportEmoji(previousTransport), getStopName(startStopId), startTime, endStopName, endTime));

        int totalDuration = (endTime - distances.get(path.get(0))) / 60;
        System.out.println("\n🕒 Durée totale estimée : " + totalDuration + " minutes");
    }


}
