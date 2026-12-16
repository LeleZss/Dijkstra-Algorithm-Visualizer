package de.leandro.dijkstra.model;

public class UndirectedEdge implements Edge {
    private final Node nodeA;
    private final Node nodeB;
    private int weight;

    public UndirectedEdge(Node nodeA, Node nodeB, int weight) {
        this.nodeA = nodeA;
        this.nodeB = nodeB;
        this.weight = weight;
    }

    @Override
    public Node getFrom() {
        return nodeA;
    }

    @Override
    public Node getTo() {
        return nodeB;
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