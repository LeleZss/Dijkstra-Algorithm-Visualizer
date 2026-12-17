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
    private final Set<Node> visited = new LinkedHashSet<>();              // closed set / already visited nodes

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
            distances.put(node, Integer.MAX_VALUE);  // Initialize every distance with the highest possible number
            predecessor.put(node, null); // set every nodes predecessor to null
        }
        distances.put(start, 0); // initialize start distance to 0
    }

    /**
     * Checks whether the new path to "to" node is shorter than the currently known distance to "to"
     * The distance refers to the currently known distance from the start node and is initialized with an "infinite" number
     * @param from Current Node
     * @param to End Node
     * @param edge Edge connecting both nodes
     * @param queue Priority queue sorted in increasing order based on distance
     * @return
     */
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
        return false; // if relax was not successful
    }

    /**
     *
     * @param start Node
     * @param end Node
     */
    private void dijkstra(Node start, Node end) {
        initialize(start);                                                                    // 1: INITIALIZE(G, start)
        // visited is already empty                                                           // 2: visited <- ∅

        // smallest (distance) element is in front
        PriorityQueue<Node> queue = new PriorityQueue<>(Comparator.comparingInt(distances::get));
        queue.addAll(nodes);                                                                  // 3: Q <- G.V

        updateQueueSnapshot(queue);
        notifyUI("Initialize: " + queueSnapshot  +  "  |  " + printVisitedQueue());
        if (!waitStep()) return; // delay adjustment

        while (!queue.isEmpty() && !stopped) { // while queue still has elements left
            Node current = queue.poll(); // extract Min element from queue

            // Stop if remaining nodes in Q are unreachable (distance == ∞) -> smallest element is infinite (impossible to reach)
            if (distances.get(current) == Integer.MAX_VALUE) break;

            visited.add(current); // add current node to visited list

            // for current node -> check every directed arrow (neighbor)
            // if neighbor.distance > current.distance + weight (current -> neighbor) = neighbor.distance <- current.distance + weight
            // meaning: a new shortest path is found for the neighbor
            currentNode = current;
            updateQueueSnapshot(queue);
            notifyUI("Extract min: '" + current.getName() + "' (d = " + distances.get(current) + ")  |  " + queueSnapshot +  "  |  " + printVisitedQueue());
            if (!waitStep()) return;

            if (current.equals(end)) break; // Target reached -> potential early exit

            // for each neighbor
            for (Map.Entry<Node, Edge> entry : current.getNeighbors().entrySet()) {
                if (stopped) return;
                Node neighbor = entry.getKey(); // node is key
                Edge edge = entry.getValue(); // get weight

                if (visited.contains(neighbor)) continue; // skip already visited neighbors -> because already minimum path

                exploredEdges.add(edge);
                // relax -> adjust distance from predecessor
                if (relax(current, neighbor, edge, queue)) {
                    // only update UI if a shorter path was found
                    updateQueueSnapshot(queue);
                    notifyUI("Relax(" + current.getName() + ", " + neighbor.getName() + "): d[" + neighbor.getName() + "] = " + distances.get(neighbor) + "  |  " + queueSnapshot +  "  |  " + printVisitedQueue());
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

        // build correct path and check whether one exists or not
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
     * Reverse list, iterate from end to start using predecessor list
     */
    private List<Node> dijkstraShortestPath(Node start, Node end) {
        // if something went wrong
        if (distances.get(end) == null || distances.get(end) == Integer.MAX_VALUE) {
            return Collections.emptyList();
        }

        List<Node> path = new ArrayList<>();
        Node current = end;

        while (current != null) {
            path.add(current);
            if (current.equals(start)) {
                break;
            }
            current = predecessor.get(current); // get predecessor of current node
        }

        Collections.reverse(path); // reverse path is shortest path from start to end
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

    private String printVisitedQueue() {
        StringJoiner sj = new StringJoiner(", ", "Visited = [", "]");
        for (Node node : visited) {
            sj.add(node.getName());
        }
        return sj.toString();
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

    public void setPaused(boolean paused) {
        this.paused = paused;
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