package de.leandro.dijkstra.model;

public class DirectedEdge implements Edge {
    private final Node from;
    private final Node to;
    private int weight;

    // each node has an edge from to
    public DirectedEdge(Node from, Node to, int weight) {
        this.from = from;
        this.to = to;
        this.weight = weight;
    }

    @Override
    public Node getFrom() {
        return from;
    }

    @Override
    public Node getTo() {
        return to;
    }

    @Override
    public int getWeight() {
        return weight;
    }

    @Override
    public void setWeight(int weight) {
        this.weight = weight;
    }
}
