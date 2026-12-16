import javafx.application.Platform;
import java.util.*;
import java.util.function.Consumer;

public class DijkstraAlgorithm {
    private final List<Node> nodes;
    private final List<Edge> edges;

    private volatile long stepDelayMs;
    private volatile boolean paused = false;
    private volatile boolean stopped = false;
    private volatile boolean finished = false;
    private Thread workerThread;

    private Node currentNode;
    private final Set<Node> visitedNodes = new HashSet<>();
    private final Set<Edge> exploredEdges = new HashSet<>();
    private final List<Node> shortestPath = new ArrayList<>();

    private Runnable onStepUpdate;
    private Consumer<String> onStatusUpdate;

    public DijkstraAlgorithm(long stepDelayMs, List<Edge> edges, List<Node> nodes) {
        this.stepDelayMs = stepDelayMs;
        this.edges = edges;
        this.nodes = nodes;
    }

    public void setOnStepUpdate(Runnable onStepUpdate) {
        this.onStepUpdate = onStepUpdate;
    }

    public void setOnStatusUpdate(Consumer<String> onStatusUpdate) {
        this.onStatusUpdate = onStatusUpdate;
    }

    public void runDijkstra(Node start, Node end) {
        stopDijkstra();
        stopped = false;
        paused = false;
        finished = false;

        workerThread = new Thread(() -> executeDijkstra(start, end), "Dijkstra-Thread");
        workerThread.setDaemon(true);
        workerThread.start();
    }

    private void executeDijkstra(Node start, Node end) {
        visitedNodes.clear();
        exploredEdges.clear();
        shortestPath.clear();
        currentNode = null;
        finished = false;

        Map<Node, Integer> dist = new HashMap<>();
        Map<Node, Node> previous = new HashMap<>();

        for (Node n : nodes) {
            dist.put(n, Integer.MAX_VALUE);
        }
        dist.put(start, 0);

        PriorityQueue<Node> pq = new PriorityQueue<>(Comparator.comparingInt(dist::get));
        pq.add(start);

        while (!pq.isEmpty() && !stopped) {
            Node u = pq.poll();
            if (visitedNodes.contains(u)) continue;

            currentNode = u;
            visitedNodes.add(u);
            notifyUI("Visiting node '" + u.getName() + "' (Distance: " + dist.get(u) + ")");
            if (!waitStep()) return;

            if (u.equals(end)) break;

            for (Map.Entry<Node, Edge> entry : u.getNeighbors().entrySet()) {
                if (stopped) return;
                Node v = entry.getKey();
                Edge edge = entry.getValue();
                if (visitedNodes.contains(v)) continue;

                exploredEdges.add(edge);

                int alt = dist.get(u) + edge.getWeight();
                if (alt < dist.get(v)) {
                    dist.put(v, alt);
                    previous.put(v, u);
                    pq.remove(v);
                    pq.add(v);
                    notifyUI("Updating '" + v.getName() + "' to distance " + alt);
                    if (!waitStep()) return;
                }
            }
        }

        if (stopped) return;

        // Suche beendet: Zwischenfarben (besuchte Knoten & untersuchte Kanten) zurücksetzen,
        // damit am Ende nur noch der kürzeste Weg (oder bei keinem Weg nur Start & Ziel) übrig bleibt
        currentNode = null;
        visitedNodes.clear();
        exploredEdges.clear();
        finished = true;

        if (dist.get(end) == Integer.MAX_VALUE) {
            notifyUI("No path possible from '" + start.getName() + "' to '" + end.getName() + "'!");
        } else {
            for (Node at = end; at != null; at = previous.get(at)) {
                shortestPath.add(0, at);
            }
            String pathStr = String.join(" -> ", shortestPath.stream().map(Node::getName).toList());
            notifyUI("Shortest path: " + pathStr + " (Total cost: " + dist.get(end) + ")");
        }
    }

    private boolean waitStep() {
        try {
            while (paused && !stopped) {
                Thread.sleep(50);
            }
            if (stopped) return false;
            Thread.sleep(stepDelayMs);
            return !stopped;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private void notifyUI(String statusMessage) {
        Platform.runLater(() -> {
            if (onStatusUpdate != null) onStatusUpdate.accept(statusMessage);
            if (onStepUpdate != null) onStepUpdate.run();
        });
    }

    public void togglePause() {
        this.paused = !this.paused;
    }

    public boolean isPaused() {
        return paused;
    }

    public void stopDijkstra() {
        this.stopped = true;
        if (workerThread != null && workerThread.isAlive()) {
            workerThread.interrupt();
        }
    }

    public void reset() {
        stopDijkstra();
        visitedNodes.clear();
        exploredEdges.clear();
        shortestPath.clear();
        currentNode = null;
        finished = false;
    }

    public void setStepDelayMs(long stepDelayMs) {
        this.stepDelayMs = stepDelayMs;
    }

    public Node getCurrentNode() {
        return currentNode;
    }

    public Set<Node> getVisitedNodes() {
        return visitedNodes;
    }

    public Set<Edge> getExploredEdges() {
        return exploredEdges;
    }

    public List<Node> getShortestPath() {
        return shortestPath;
    }

    public boolean isFinished() {
        return finished;
    }
}