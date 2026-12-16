package de.leandro.dijkstra.algorithm;

import javafx.application.Platform;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import de.leandro.dijkstra.model.*;

public class DijkstraAlgorithm {
    private final List<Node> nodes;

    private volatile long stepDelayMs;
    private volatile boolean paused = false;
    private volatile boolean stopped = false;
    private volatile boolean finished = false;
    private Thread workerThread;

    private final Map<Node, Integer> distances = new HashMap<>();   // distance from start for every node
    private final Map<Node, Node> predecessor = new HashMap<>();    // predecessor node for path reconstruction
    private final Set<Node> visited = new HashSet<>();              // closed set / already visited nodes

    // GUI-Visualization
    private Node currentNode;
    private final Set<Edge> exploredEdges = new HashSet<>();
    private final List<Node> shortestPath = new ArrayList<>();
    private volatile String queueSnapshot = "[]";

    private Runnable onStepUpdate;
    private Consumer<String> onStatusUpdate;

    public DijkstraAlgorithm(long stepDelayMs, List<Node> nodes) {
        this.stepDelayMs = stepDelayMs;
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

        // Thread to change dijkstra run speed
        workerThread = new Thread(() -> dijkstra(start, end), "Dijkstra-Thread");
        workerThread.setDaemon(true);
        workerThread.start();
    }

    private void initialize(Node start) {
        // Clear every data structure
        distances.clear();
        predecessor.clear();
        visited.clear();
        exploredEdges.clear();
        shortestPath.clear();
        currentNode = null;
        finished = false;
        queueSnapshot = "[]"; // for outputting P-Queue

        for (Node node : nodes) {
            // Initialize every value with the highest possible number
            distances.put(node, Integer.MAX_VALUE); // node.d <- ∞
            predecessor.put(node, null);            // node.π <- NIL
        }
        distances.put(start, 0);                    // start.d <- 0
    }

    private boolean relax(Node from, Node to, Edge edge, PriorityQueue<Node> queue) {
        if (distances.get(from) == Integer.MAX_VALUE) return false;

        int newDist = distances.get(from) + edge.getWeight();
        // If the new path is shorter than the currently known distance to 'to' (to.d > newDist)
        if (distances.get(to) > newDist) {
            distances.put(to, newDist);       // Update shortest distance: to.d <- newDist
            predecessor.put(to, from);        // Set predecessor for path reconstruction: to.π <- from

            // PriorityQueue (Decrease-Key)
            queue.remove(to);
            queue.add(to);
            return true;
        }
        return false;
    }

    private void dijkstra(Node start, Node end) {
        initialize(start);                                                                    // 1: INITIALIZE(G, start)
        // visited is already empty                                                           // 2: visited <- ∅

        PriorityQueue<Node> queue = new PriorityQueue<>(Comparator.comparingInt(distances::get));
        queue.addAll(nodes);                                                                  // 3: Q <- G.V

        updateQueueSnapshot(queue);
        notifyUI("INITIALIZE: " + queueSnapshot);
        if (!waitStep()) return;

        while (!queue.isEmpty() && !stopped) {                                                // 4: while Q != ∅ do
            Node current = queue.poll();                                                      // 5: current <- EXTRACT-MIN(Q)

            // Stop if remaining nodes in Q are unreachable (distance == ∞)
            if (distances.get(current) == Integer.MAX_VALUE) break;

            visited.add(current);                                                             // 6: visited <- visited ∪ {current}
            currentNode = current;
            updateQueueSnapshot(queue);
            notifyUI("EXTRACT-MIN: '" + current.getName() + "' (d = " + distances.get(current) + ")  |  " + queueSnapshot);
            if (!waitStep()) return;

            if (current.equals(end)) break; // Target reached

            for (Map.Entry<Node, Edge> entry : current.getNeighbors().entrySet()) {           // 7: for each neighbor ∈ G.Adj[current]
                if (stopped) return;
                Node neighbor = entry.getKey();
                Edge edge = entry.getValue();

                if (visited.contains(neighbor)) continue;                                     //    and neighbor ∉ visited do

                exploredEdges.add(edge);
                if (relax(current, neighbor, edge, queue)) {                                  // 8:     RELAX(current, neighbor, w)
                    updateQueueSnapshot(queue);
                    notifyUI("RELAX(" + current.getName() + ", " + neighbor.getName() + "): d[" + neighbor.getName() + "] = " + distances.get(neighbor) + "  |  " + queueSnapshot);
                    if (!waitStep()) return;
                }
            }
        }

        if (stopped) return;

        // Clean up intermediate visualization states
        currentNode = null;
        visited.clear();
        exploredEdges.clear();
        queueSnapshot = "Q = []";
        finished = true;

        // DIJKSTRA-SHORTEST-PATH(G, w, start, end)
        List<Node> result = dijkstraShortestPath(start, end);
        if (result.isEmpty()) {
            notifyUI("No path possible from '" + start.getName() + "' to '" + end.getName() + "'!");
        } else {
            shortestPath.addAll(result);
            String pathStr = String.join(" -> ", shortestPath.stream().map(Node::getName).toList());
            notifyUI("Shortest path: " + pathStr + " (Total cost: " + distances.get(end) + ")");
        }
    }

    /**
     * DIJKSTRA-SHORTEST-PATH(G, w, start, end)
     */
    private List<Node> dijkstraShortestPath(Node start, Node end) {
        if (distances.get(end) == null || distances.get(end) == Integer.MAX_VALUE) {
            return Collections.emptyList();
        }

        List<Node> path = new ArrayList<>(); // 1: path <- {}
        Node current = end;

        while (current != null) {            // 2: while true do
            path.add(current);               // 3:     path <- APPEND(path, end)
            if (current.equals(start)) {     // 4:     if end = start then
                break;                       // 5:         BREAK
            }
            current = predecessor.get(current); // 6:  end <- end.π
        }

        Collections.reverse(path);           // 7: return REVERSE(path)
        return path;
    }

    private void updateQueueSnapshot(PriorityQueue<Node> queue) {
        String content = queue.stream()
                .sorted(Comparator.<Node>comparingInt(distances::get).thenComparing(Node::getName))
                .map(n -> {
                    int dist = distances.getOrDefault(n, Integer.MAX_VALUE);
                    String distStr = (dist == Integer.MAX_VALUE) ? "\u221e" : String.valueOf(dist);
                    return n.getName() + "(" + distStr + ")";
                })
                .collect(Collectors.joining(", "));
        this.queueSnapshot = "Q = [" + content + "]";
    }

    private boolean waitStep() {
        try {
            long waited = 0;
            while (!stopped) {
                while (paused && !stopped) {
                    Thread.sleep(50);
                }
                if (stopped) return false;
                if (waited >= stepDelayMs) break;

                long slice = Math.min(50, stepDelayMs - waited);
                Thread.sleep(slice);
                waited += slice;
            }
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
        distances.clear();
        predecessor.clear();
        visited.clear();
        exploredEdges.clear();
        shortestPath.clear();
        currentNode = null;
        queueSnapshot = "[]";
        finished = false;
    }

    public void setStepDelayMs(long stepDelayMs) {
        this.stepDelayMs = stepDelayMs;
    }

    public Node getCurrentNode() {
        return currentNode;
    }

    public Set<Node> getVisitedNodes() {
        return visited;
    }

    public Set<Edge> getExploredEdges() {
        return exploredEdges;
    }

    public List<Node> getShortestPath() {
        return shortestPath;
    }

    public String getQueueSnapshot() {
        return queueSnapshot;
    }

    public boolean isFinished() {
        return finished;
    }
}