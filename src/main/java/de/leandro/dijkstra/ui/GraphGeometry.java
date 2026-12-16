package de.leandro.dijkstra.ui;

import de.leandro.dijkstra.model.DirectedEdge;
import de.leandro.dijkstra.model.Edge;
import de.leandro.dijkstra.model.Node;

import java.util.List;

/**
 * Manages Geometry calculations of Graphs
 */
public final class GraphGeometry {
    public static final double NODE_RADIUS = 22.0;
    public static final double MIN_NODE_GAP = 15.0;

    private GraphGeometry() {}

    public static Node findNodeAt(List<Node> nodes, double x, double y) {
        for (int i = nodes.size() - 1; i >= 0; i--) {
            Node node = nodes.get(i);
            double dx = x - node.getPosX();
            double dy = y - node.getPosY();
            if (dx * dx + dy * dy <= NODE_RADIUS * NODE_RADIUS) {
                return node;
            }
        }
        return null;
    }

    public static Edge findEdgeAt(List<Edge> edges, double x, double y) {
        final double hitThreshold = 12.0;

        for (int i = edges.size() - 1; i >= 0; i--) {
            Edge edge = edges.get(i);
            double x1 = edge.getFrom().getPosX();
            double y1 = edge.getFrom().getPosY();
            double x2 = edge.getTo().getPosX();
            double y2 = edge.getTo().getPosY();

            double dist = Math.hypot(x2 - x1, y2 - y1);
            if (dist == 0) continue;

            double angle = Math.atan2(y2 - y1, x2 - x1);
            double offset = hasOppositeDirectedEdge(edge) ? 8.0 : 0.0;
            double perpX = -Math.sin(angle) * offset;
            double perpY = Math.cos(angle) * offset;

            double startX = x1 + NODE_RADIUS * Math.cos(angle) + perpX;
            double startY = y1 + NODE_RADIUS * Math.sin(angle) + perpY;
            double endX = x2 - NODE_RADIUS * Math.cos(angle) + perpX;
            double endY = y2 - NODE_RADIUS * Math.sin(angle) + perpY;

            double midX = (startX + endX) / 2.0;
            double midY = (startY + endY) / 2.0;
            if (Math.hypot(x - midX, y - midY) <= 13.0) {
                return edge;
            }

            if (pointToSegmentDistance(x, y, startX, startY, endX, endY) <= hitThreshold) {
                return edge;
            }
        }
        return null;
    }

    public static boolean isPositionValid(List<Node> nodes, double x, double y, Node ignoredNode) {
        double minDistance = (2 * NODE_RADIUS) + MIN_NODE_GAP;
        double minDistanceSq = minDistance * minDistance;

        for (Node node : nodes) {
            if (node == ignoredNode) continue;
            double dx = node.getPosX() - x;
            double dy = node.getPosY() - y;
            if ((dx * dx) + (dy * dy) < minDistanceSq) {
                return false;
            }
        }
        return true;
    }

    public static boolean hasOppositeDirectedEdge(Edge edge) {
        return (edge instanceof DirectedEdge)
                && edge.getTo().getNeighbors().get(edge.getFrom()) instanceof DirectedEdge;
    }

    private static double pointToSegmentDistance(double px, double py, double x1, double y1, double x2, double y2) {
        double l2 = (x2 - x1) * (x2 - x1) + (y2 - y1) * (y2 - y1);
        if (l2 == 0) return Math.hypot(px - x1, py - y1);
        double t = Math.max(0.0, Math.min(1.0, ((px - x1) * (x2 - x1) + (py - y1) * (y2 - y1)) / l2));
        return Math.hypot(px - (x1 + t * (x2 - x1)), py - (y1 + t * (y2 - y1)));
    }
}