package de.leandro.dijkstra.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Manages Nodes and Edges
 */
public class GraphModel {
    private final List<Node> nodes = new ArrayList<>();
    private final List<Edge> edges = new ArrayList<>();
    private char nextLabel = 'A';
    private final int maxNodeSize = 52;

    public List<Node> getNodes() {
        return nodes;
    }

    public List<Edge> getEdges() {
        return edges;
    }

    public Node addNode(int x, int y) {
        Node node = new Node(String.valueOf(nextLabel), x, y);
        nodes.add(node);
        nextLabel = incrementLabel(nextLabel);
        return node;
    }

    public char peekNextLabel() {
        return nextLabel;
    }

    public String createOrUpdateEdge(Node from, Node to, int weight, boolean undirectedMode) {
        // remove existing edge, if not null -> edge already exists
        Edge existingEdge = from.getNeighbors().remove(to);
        if (existingEdge != null) {
            edges.remove(existingEdge);
        }

        Edge reverseEdge = to.getNeighbors().get(from);

        if (undirectedMode) {
            // A -> B and B -> A exists -> overwrite
            if (reverseEdge != null) {
                edges.remove(reverseEdge);
                to.getNeighbors().remove(from);
            }
            Edge undirected = new UndirectedEdge(from, to, weight);
            from.getNeighbors().put(to, undirected);
            to.getNeighbors().put(from, undirected);
            edges.add(undirected);
            return "Undirected Edge " + from.getName() + " \u2194 " + to.getName() + " (Weight: " + weight + ") created.";
        }

        if (reverseEdge instanceof DirectedEdge && reverseEdge.getWeight() == weight) {
            // if two directed edges have same weight -> undirect edge
            edges.remove(reverseEdge);
            to.getNeighbors().remove(from);

            Edge undirected = new UndirectedEdge(from, to, weight);
            from.getNeighbors().put(to, undirected);
            to.getNeighbors().put(from, undirected);
            edges.add(undirected);
            return "Merged into Undirected Edge " + from.getName() + " \u2194 " + to.getName() + " (Weight: " + weight + ").";
        }

        if (reverseEdge instanceof UndirectedEdge) {
            // if previous was undirected and new directed is added -> split into two different directed
            edges.remove(reverseEdge);
            Edge preservedReverse = new DirectedEdge(to, from, reverseEdge.getWeight());
            to.getNeighbors().put(from, preservedReverse);
            edges.add(preservedReverse);
        }

        // create edge, add nodes and weight
        Edge edge = new DirectedEdge(from, to, weight);
        from.getNeighbors().put(to, edge);
        edges.add(edge);
        return "Directed Edge " + from.getName() + " \u2192 " + to.getName() + " (Weight: " + weight + ") created.";
    }

    public void removeNode(Node target) {
        nodes.remove(target);
        edges.removeIf(edge -> edge.getFrom() == target || edge.getTo() == target); // remove connected edge
        for (Node other : nodes) {
            other.getNeighbors().remove(target); // remove every connected neighbor
        }
        if (nodes.isEmpty()) {
            nextLabel = 'A';
        }
    }

    public void removeEdge(Edge target) {
        edges.remove(target); // remove from manager list
        target.getFrom().getNeighbors().remove(target.getTo(), target); // remove neighbor entry linked with target edge
        if (target instanceof UndirectedEdge) {
            target.getTo().getNeighbors().remove(target.getFrom(), target); // remove reverse too if undirected
        }
    }

    public void clear() {
        nodes.clear();
        edges.clear();
        nextLabel = 'A';
    }

    // update name for nodes
    private static char incrementLabel(char current) {
        if (current == 'Z') return 'a';
        if (current == 'z') return 'A';
        return (char) (current + 1);
    }

    public boolean canAddNode() {
        return nodes.size() < maxNodeSize;
    }
}