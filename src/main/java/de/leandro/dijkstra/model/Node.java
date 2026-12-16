package de.leandro.dijkstra.model;

import java.util.HashMap;
import java.util.Map;

public class Node {
    // node as key, edge as value -> each neighbor is unique
    private final Map<Node, Edge> neighbors = new HashMap<>();
    private int posX;
    private int posY;
    private final String name;
    private boolean visited;

    public Node(String name, int posX, int posY) {
        this.name = name;
        this.posX = posX;
        this.posY = posY;
    }

    public Map<Node, Edge> getNeighbors() {
        return neighbors;
    }

    public void setPosX(int posX) {
        this.posX = posX;
    }

    public void setPosY(int posY) {
        this.posY = posY;
    }

    public int getPosX() {
        return posX;
    }
    public int getPosY() {
        return posY;
    }

    public String getName() {
        return name;
    }
}
