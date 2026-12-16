package de.leandro.dijkstra.model;

public interface Edge {
    Node getFrom();
    Node getTo();
    int getWeight();
    void setWeight(int weight);

    // to decipher node A from B
    default Node getOther(Node current) {
        if (current.equals(getFrom())) {
            return getTo(); // if current node is A, give B
        }
        if (current.equals(getTo())) {
            return getFrom(); // if current node is B, give A
        }
        throw new IllegalArgumentException("model.Node is not part of this edge");
    }
}
