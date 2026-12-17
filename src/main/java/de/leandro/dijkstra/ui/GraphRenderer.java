package de.leandro.dijkstra.ui;

import de.leandro.dijkstra.model.Edge;
import de.leandro.dijkstra.model.Node;
import de.leandro.dijkstra.model.UndirectedEdge;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

import java.util.List;
import java.util.Set;

import static de.leandro.dijkstra.ui.GraphGeometry.NODE_RADIUS;

/**
 * Renders graph on JavaFX canvas and updates the UI
 */
public class GraphRenderer {
    private static final String BACKGROUND_HEX = "#141518";
    private final Canvas canvas;

    public record RenderState(
            List<Node> nodes,
            List<Edge> edges,
            Node selectedEdgeStart,
            Node dijkstraStart,
            Node dijkstraEnd,
            Node currentNode,
            Set<Node> visitedNodes,
            Set<Edge> exploredEdges,
            List<Node> shortestPath,
            boolean algorithmRunning,
            String previewNodeLabel,
            boolean showEdgePreview,
            double mouseX,
            double mouseY
    ) {}

    public GraphRenderer(Canvas canvas) {
        this.canvas = canvas;
    }

    // render the current state -> record is like snapshot of important render params
    public void render(RenderState state) {
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.clearRect(0, 0, canvas.getWidth(), canvas.getHeight());

        for (Edge edge : state.edges()) {
            drawEdge(gc, edge, state);
        }

        if (state.showEdgePreview() && state.selectedEdgeStart() != null && state.mouseX() >= 0 && state.mouseY() >= 0) {
            gc.save();
            gc.setStroke(Color.web("#f8fafc"));
            gc.setLineWidth(2.0);
            gc.setLineDashes(6.0);
            gc.strokeLine(
                    state.selectedEdgeStart().getPosX(),
                    state.selectedEdgeStart().getPosY(),
                    state.mouseX(),
                    state.mouseY()
            );
            gc.restore();
        }

        // Draw every node
        for (Node node : state.nodes()) {
            drawNode(gc, node, node.getPosX(), node.getPosY(), node.getName(), false, state);
        }

        if (state.previewNodeLabel() != null && state.mouseX() >= 0 && state.mouseY() >= 0) {
            drawNode(gc, null, state.mouseX(), state.mouseY(), state.previewNodeLabel(), true, state);
        }
    }

    private void drawEdge(GraphicsContext gc, Edge edge, RenderState state) {
        double x1 = edge.getFrom().getPosX();
        double y1 = edge.getFrom().getPosY();
        double x2 = edge.getTo().getPosX();
        double y2 = edge.getTo().getPosY();

        if (Math.hypot(x2 - x1, y2 - y1) == 0) return;

        double angle = Math.atan2(y2 - y1, x2 - x1);
        double offset = GraphGeometry.hasOppositeDirectedEdge(edge) ? 8.0 : 0.0;
        double perpX = -Math.sin(angle) * offset;
        double perpY = Math.cos(angle) * offset;

        double startX = x1 + NODE_RADIUS * Math.cos(angle) + perpX;
        double startY = y1 + NODE_RADIUS * Math.sin(angle) + perpY;
        double endX = x2 - NODE_RADIUS * Math.cos(angle) + perpX;
        double endY = y2 - NODE_RADIUS * Math.sin(angle) + perpY;

        gc.save();

        // define shortest and explored edges
        boolean isShortest = isEdgeOnShortestPath(edge, state.shortestPath());
        boolean isExplored = state.algorithmRunning() && state.exploredEdges().contains(edge);

        // colorize
        if (isShortest) {
            gc.setStroke(Color.web("#f59e0b"));
            gc.setLineWidth(4.0);
        } else if (isExplored) {
            gc.setStroke(Color.web("#38bdf8"));
            gc.setLineWidth(3.0);
        } else {
            gc.setStroke(Color.web("#f8fafc"));
            gc.setLineWidth(2.5);
        }

        gc.strokeLine(startX, startY, endX, endY);
        drawArrowHead(gc, endX, endY, angle);

        if (edge instanceof UndirectedEdge) {
            drawArrowHead(gc, startX, startY, angle + Math.PI);
        }

        double midX = (startX + endX) / 2.0;
        double midY = (startY + endY) / 2.0;

        gc.setFill(Color.web(BACKGROUND_HEX));
        gc.fillOval(midX - 11, midY - 11, 22, 22);

        gc.setFill(Color.web("#f87171"));
        gc.setFont(Font.font("System", FontWeight.BOLD, 14));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setTextBaseline(VPos.CENTER);
        gc.fillText(String.valueOf(edge.getWeight()), midX, midY);

        gc.restore();
    }

    private void drawArrowHead(GraphicsContext gc, double tipX, double tipY, double angle) {
        double arrowLen = 12.0;
        double arrowAngle = Math.toRadians(25.0);
        gc.strokeLine(tipX, tipY, tipX - arrowLen * Math.cos(angle - arrowAngle), tipY - arrowLen * Math.sin(angle - arrowAngle));
        gc.strokeLine(tipX, tipY, tipX - arrowLen * Math.cos(angle + arrowAngle), tipY - arrowLen * Math.sin(angle + arrowAngle));
    }

    private void drawNode(GraphicsContext gc, Node node, double x, double y, String label, boolean isPreview, RenderState state) {
        gc.save();
        if (isPreview) gc.setGlobalAlpha(0.55); // transparent node, when dragging node around before placing

        boolean isCurrent = node != null && state.algorithmRunning() && node == state.currentNode();
        boolean isVisited = node != null && state.algorithmRunning() && state.visitedNodes().contains(node);
        boolean isOnShortestPath = node != null && state.shortestPath().contains(node);

        if (isCurrent) {
            gc.setFill(Color.web("#2563eb"));
        } else if (node != null && node == state.dijkstraStart()) {
            gc.setFill(Color.web("#bbf7d0"));
        } else if (node != null && node == state.dijkstraEnd()) {
            gc.setFill(Color.web("#fecaca"));
        } else if (isOnShortestPath) {
            gc.setFill(Color.web("#fef3c7"));
        } else if (isVisited) {
            gc.setFill(Color.web("#bae6fd"));
        } else {
            gc.setFill(Color.WHITE);
        }
        gc.fillOval(x - NODE_RADIUS, y - NODE_RADIUS, NODE_RADIUS * 2, NODE_RADIUS * 2);

        if (node != null && node == state.selectedEdgeStart()) {
            gc.setStroke(Color.ORANGE);
        } else if (node != null && node == state.dijkstraStart()) {
            gc.setStroke(Color.web("#16a34a"));
        } else if (node != null && node == state.dijkstraEnd()) {
            gc.setStroke(Color.web("#dc2626"));
        } else if (isCurrent) {
            gc.setStroke(Color.web("#1d4ed8"));
        } else if (isOnShortestPath) {
            gc.setStroke(Color.web("#f59e0b"));
        } else if (isVisited) {
            gc.setStroke(Color.web("#0284c7"));
        } else {
            gc.setStroke(Color.web("#2563eb"));
        }
        gc.setLineWidth(3.0);
        gc.strokeOval(x - NODE_RADIUS, y - NODE_RADIUS, NODE_RADIUS * 2, NODE_RADIUS * 2);

        gc.setFill(isCurrent ? Color.WHITE : Color.web("#1e293b"));
        gc.setFont(Font.font("System", FontWeight.BOLD, 15));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setTextBaseline(VPos.CENTER);
        gc.fillText(label, x, y);

        gc.restore();
    }

    private boolean isEdgeOnShortestPath(Edge edge, List<Node> path) {
        for (int i = 0; i < path.size() - 1; i++) {
            Node a = path.get(i);
            Node b = path.get(i + 1);
            boolean forward = edge.getFrom() == a && edge.getTo() == b;
            boolean backward = (edge instanceof UndirectedEdge) && edge.getFrom() == b && edge.getTo() == a;
            if (forward || backward) return true;
        }
        return false;
    }
}