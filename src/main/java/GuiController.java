import javafx.fxml.FXML;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;

public class GuiController {
    @FXML
    private Label titleLabel, subtitleLabel, speedLabel;

    @FXML
    private ToggleButton addNodeToolButton, addEdgeToolButton, eraseToolButton;

    @FXML
    private Button clearGraphButton, finishGraphButton, selectStartEndButton, runButton, createButton;

    @FXML
    private RadioButton directedRadio, undirectedRadio;

    @FXML
    private ToggleGroup edgeTypeGroup;

    @FXML
    private Slider speedSlider;

    @FXML
    private TextField statusField;

    @FXML
    private VBox creatorDrawer;

    @FXML
    private HBox controlBar;

    @FXML
    private BorderPane rootPane;

    @FXML
    private Pane canvasContainer;

    @FXML
    private Canvas graphCanvas;

    private enum ToolMode {
        NONE,
        ADD_NODE,
        ADD_EDGE,
        ERASE,
        SELECT_START_END
    }

    private boolean createMenuOpen = false;

    private Node edgeStartNode = null;
    private Node dijkstraStartNode = null;
    private Node dijkstraEndNode = null;
    private ToolMode currentMode = ToolMode.NONE;
    private final java.util.List<Node> nodes = new java.util.ArrayList<>();
    private final java.util.List<Edge> edges = new java.util.ArrayList<>();
    private DijkstraAlgorithm dijkstra;

    private Node draggedNode = null;
    private double mouseX = -1;
    private double mouseY = -1;
    private static final double NODE_RADIUS = 22.0;
    private static final String BACKGROUND_HEX = "#141518";

    private char nodeName;
    private boolean hasSelectedItem;

    @FXML
    public void initialize() {
        nodeName = 'A';

        dijkstra = new DijkstraAlgorithm(600, edges, nodes);
        dijkstra.setOnStepUpdate(this::redraw);
        dijkstra.setOnStatusUpdate(this::setStatus);

        graphCanvas.widthProperty().bind(canvasContainer.widthProperty());
        graphCanvas.heightProperty().bind(canvasContainer.heightProperty());

        graphCanvas.widthProperty().addListener((obs, oldVal, newVal) -> redraw());
        graphCanvas.heightProperty().addListener((obs, oldVal, newVal) -> redraw());

        if (creatorDrawer != null && rootPane != null) {
            creatorDrawer.prefWidthProperty().bind(
                    javafx.beans.binding.Bindings.max(240.0,
                            javafx.beans.binding.Bindings.min(400.0, rootPane.widthProperty().multiply(0.18)))
            );
            creatorDrawer.minWidthProperty().bind(creatorDrawer.prefWidthProperty());
            creatorDrawer.maxWidthProperty().bind(creatorDrawer.prefWidthProperty());
        }

        if (rootPane != null) {
            var dynamicBtnHeight = javafx.beans.binding.Bindings.max(42.0,
                    javafx.beans.binding.Bindings.min(72.0, rootPane.heightProperty().multiply(0.055)));

            selectStartEndButton.prefHeightProperty().bind(dynamicBtnHeight);
            runButton.prefHeightProperty().bind(dynamicBtnHeight);
            createButton.prefHeightProperty().bind(dynamicBtnHeight);
            statusField.prefHeightProperty().bind(dynamicBtnHeight);

            if (addNodeToolButton != null) addNodeToolButton.prefHeightProperty().bind(dynamicBtnHeight);
            if (eraseToolButton != null) eraseToolButton.prefHeightProperty().bind(dynamicBtnHeight);
            if (clearGraphButton != null) clearGraphButton.prefHeightProperty().bind(dynamicBtnHeight);

            rootPane.heightProperty().addListener((obs, oldVal, newVal) -> updateResponsiveLayout());
            rootPane.widthProperty().addListener((obs, oldVal, newVal) -> updateResponsiveLayout());

            directedRadio.setOnAction(e -> {
                addEdgeToolButton.getStyleClass().remove("undirected");
                setStatus("Directed mode selected.");
            });

            undirectedRadio.setOnAction(e -> {
                if (!addEdgeToolButton.getStyleClass().contains("undirected")) {
                    addEdgeToolButton.getStyleClass().add("undirected");
                }
                setStatus("Undirected mode selected.");
            });

            long initialDelay = (long) speedSlider.getValue();
            dijkstra.setStepDelayMs(initialDelay);
            speedLabel.setText("Delay: " + initialDelay + " ms");

            speedSlider.valueProperty().addListener((obs, oldVal, newVal) -> {
                long delayMs = newVal.longValue();
                speedLabel.setText("Delay: " + delayMs + " ms");
                if (dijkstra != null) {
                    dijkstra.setStepDelayMs(delayMs);
                }
            });
        }

        selectStartEndButton.setOnAction(event -> onSelectStartEnd());
        runButton.setOnAction(event -> onRunDijkstra());
        createButton.setOnAction(event -> onCreateGraph());
        addNodeToolButton.setOnAction(event -> onSelectNodeTool());
        addEdgeToolButton.setOnAction(event -> onSelectEdgeTool());
        eraseToolButton.setOnAction(event -> onSelectEraseTool());
        clearGraphButton.setOnAction(event -> onClearGraph());

        dragAndDropInit();
        setStatus("Ready.");
    }

    private void dragAndDropInit() {
        graphCanvas.setOnMouseMoved(event -> {
            mouseX = event.getX();
            mouseY = event.getY();
            if (currentMode == ToolMode.ADD_NODE || (currentMode == ToolMode.ADD_EDGE && edgeStartNode != null)) {
                redraw();
            }
        });

        graphCanvas.setOnMouseExited(event -> {
            mouseX = -1;
            mouseY = -1;
            redraw();
        });

        graphCanvas.setOnMousePressed(event -> {
            double x = event.getX();
            double y = event.getY();

            if (currentMode == ToolMode.ADD_NODE) {
                if (!isPositionValid(x, y, null)) {
                    setStatus("Too close to other Node!");
                    return;
                }
                Node newNode = new Node(String.valueOf(nodeName), (int) x, (int) y);
                nodes.add(newNode);
                nodeName = nextNodeLabel(nodeName);

                draggedNode = newNode;
                setStatus("Node '" + newNode.getName() + "' placed.");
                redraw();

            } else if (currentMode == ToolMode.ADD_EDGE) {
                Node clickedNode = findNodeAt(x, y);
                if (clickedNode == null) {
                    setStatus("Select a node");
                    return;
                }

                if (edgeStartNode == null) {
                    edgeStartNode = clickedNode;
                    setStatus("Start: '" + edgeStartNode.getName() + "'. Select End node.");
                    redraw();
                } else if (clickedNode == edgeStartNode) {
                    setStatus("Select a different End node.");
                } else {
                    Node targetNode = clickedNode;
                    Integer weight = promptEdgeWeight(edgeStartNode.getName(), targetNode.getName());
                    if (weight != null) {
                        createEdge(edgeStartNode, targetNode, weight);
                    }
                    edgeStartNode = null;
                    redraw();
                }
            } else if (currentMode == ToolMode.ERASE) {
                Node clickedNode = findNodeAt(x, y);
                if (clickedNode != null) {
                    deleteNode(clickedNode);
                    redraw();
                    return;
                }

                Edge clickedEdge = findEdgeAt(x, y);
                if (clickedEdge != null) {
                    deleteEdge(clickedEdge);
                    redraw();
                    return;
                }

                setStatus("Click on a node or an edge to erase it.");
            } else if (currentMode == ToolMode.SELECT_START_END) {
                Node clickedNode = findNodeAt(x, y);
                if (clickedNode == null) {
                    setStatus("Please click directly on a node.");
                    return;
                }

                if (dijkstraStartNode == null) {
                    dijkstraStartNode = clickedNode;
                    setStatus("Start: '" + dijkstraStartNode.getName() + "'. Now click on the END node.");
                    redraw();
                } else if (clickedNode == dijkstraStartNode) {
                    setStatus("End node must be different from Start node.");
                } else {
                    dijkstraEndNode = clickedNode;
                    currentMode = ToolMode.NONE;
                    setStatus("Start: '" + dijkstraStartNode.getName() + "' \u2192 End: '" + dijkstraEndNode.getName() + "'. Ready to run!");
                    redraw();
                }
            } else {
                draggedNode = findNodeAt(x, y);
            }
        });

        graphCanvas.setOnMouseDragged(event -> {
            if (draggedNode == null) {
                return;
            }

            double targetX = Math.max(NODE_RADIUS, Math.min(graphCanvas.getWidth() - NODE_RADIUS, event.getX()));
            double targetY = Math.max(NODE_RADIUS, Math.min(graphCanvas.getHeight() - NODE_RADIUS, event.getY()));

            double minDistance = (2 * NODE_RADIUS) + 15.0;

            for (Node other : nodes) {
                if (other == draggedNode) {
                    continue;
                }
                double dx = targetX - other.getPosX();
                double dy = targetY - other.getPosY();
                double dist = Math.hypot(dx, dy);

                if (dist < minDistance) {
                    if (dist == 0) {
                        dx = 1;
                        dy = 0;
                        dist = 1;
                    }
                    targetX = other.getPosX() + (dx / dist) * minDistance;
                    targetY = other.getPosY() + (dy / dist) * minDistance;
                }
            }

            targetX = Math.max(NODE_RADIUS, Math.min(graphCanvas.getWidth() - NODE_RADIUS, targetX));
            targetY = Math.max(NODE_RADIUS, Math.min(graphCanvas.getHeight() - NODE_RADIUS, targetY));

            if (isPositionValid(targetX, targetY, draggedNode)) {
                draggedNode.setPosX((int) Math.round(targetX));
                draggedNode.setPosY((int) Math.round(targetY));
                redraw();
            }
        });

        graphCanvas.setOnMouseReleased(event -> {
            draggedNode = null;
        });
    }

    private void deleteNode(Node target) {
        if (dijkstra != null) {
            dijkstra.reset();
        }
        nodes.remove(target);

        // Remove all connected edges from the edge list and from other nodes' neighbor maps
        edges.removeIf(edge -> edge.getFrom() == target || edge.getTo() == target);
        for (Node other : nodes) {
            other.getNeighbors().remove(target);
        }

        if (target == dijkstraStartNode) dijkstraStartNode = null;
        if (target == dijkstraEndNode) dijkstraEndNode = null;
        if (target == edgeStartNode) edgeStartNode = null;

        if (nodes.isEmpty()) {
            nodeName = 'A';
        }
        setStatus("Erased node '" + target.getName() + "' and its connected edges.");
    }

    private void deleteEdge(Edge target) {
        if (dijkstra != null) {
            dijkstra.reset();
        }
        edges.remove(target);
        target.getFrom().getNeighbors().remove(target.getTo(), target);
        if (target instanceof UndirectedEdge) {
            target.getTo().getNeighbors().remove(target.getFrom(), target);
        }
        String arrow = (target instanceof UndirectedEdge) ? " \u2194 " : " \u2192 ";
        setStatus("Erased edge " + target.getFrom().getName() + arrow + target.getTo().getName() + ".");
    }

    private Edge findEdgeAt(double x, double y) {
        final double hitThreshold = 12.0;

        for (int i = edges.size() - 1; i >= 0; i--) {
            Edge edge = edges.get(i);
            double x1 = edge.getFrom().getPosX();
            double y1 = edge.getFrom().getPosY();
            double x2 = edge.getTo().getPosX();
            double y2 = edge.getTo().getPosY();

            double dx = x2 - x1;
            double dy = y2 - y1;
            double dist = Math.hypot(dx, dy);
            if (dist == 0) continue;

            double angle = Math.atan2(dy, dx);
            boolean hasOppositeDirected = (edge instanceof DirectedEdge)
                    && edge.getTo().getNeighbors().get(edge.getFrom()) instanceof DirectedEdge;
            double offset = hasOppositeDirected ? 8.0 : 0.0;
            double perpX = -Math.sin(angle) * offset;
            double perpY = Math.cos(angle) * offset;

            double startX = x1 + NODE_RADIUS * Math.cos(angle) + perpX;
            double startY = y1 + NODE_RADIUS * Math.sin(angle) + perpY;
            double endX = x2 - NODE_RADIUS * Math.cos(angle) + perpX;
            double endY = y2 - NODE_RADIUS * Math.sin(angle) + perpY;

            // Check weight circle first
            double midX = (startX + endX) / 2.0;
            double midY = (startY + endY) / 2.0;
            if (Math.hypot(x - midX, y - midY) <= 13.0) {
                return edge;
            }

            // Distance from click point (x, y) to line segment (startX, startY) -> (endX, endY)
            if (pointToSegmentDistance(x, y, startX, startY, endX, endY) <= hitThreshold) {
                return edge;
            }
        }
        return null;
    }

    private double pointToSegmentDistance(double px, double py, double x1, double y1, double x2, double y2) {
        double l2 = (x2 - x1) * (x2 - x1) + (y2 - y1) * (y2 - y1);
        if (l2 == 0) return Math.hypot(px - x1, py - y1);
        double t = ((px - x1) * (x2 - x1) + (py - y1) * (y2 - y1)) / l2;
        t = Math.max(0.0, Math.min(1.0, t));
        double projX = x1 + t * (x2 - x1);
        double projY = y1 + t * (y2 - y1);
        return Math.hypot(px - projX, py - projY);
    }

    private Integer promptEdgeWeight(String fromName, String toName) {
        TextInputDialog dialog = new TextInputDialog("1");
        dialog.initOwner(rootPane.getScene().getWindow());
        dialog.setTitle("Edge weight");
        dialog.setHeaderText("Connection: " + fromName + " \u2192 " + toName);
        dialog.setContentText("Enter weight:");

        var result = dialog.showAndWait();
        if (result.isEmpty()) {
            setStatus("Failure.");
            return null;
        }

        try {
            int weight = Integer.parseInt(result.get().trim());
            if (weight < 0) {
                setStatus("Weight must be a positive integer.");
                return null;
            }
            return weight;
        } catch (NumberFormatException e) {
            setStatus("Invalid inputs.");
            return null;
        }
    }

    private void createEdge(Node from, Node to, int weight) {
        Edge existingEdge = from.getNeighbors().remove(to);
        if (existingEdge != null) {
            edges.remove(existingEdge);
        }

        Edge reverseEdge = to.getNeighbors().get(from);

        if (undirectedRadio != null && undirectedRadio.isSelected()) {
            if (reverseEdge != null) {
                edges.remove(reverseEdge);
                to.getNeighbors().remove(from);
            }
            Edge undirected = new UndirectedEdge(from, to, weight);
            from.getNeighbors().put(to, undirected);
            to.getNeighbors().put(from, undirected);
            edges.add(undirected);
            setStatus("Undirected Edge " + from.getName() + " \u2194 " + to.getName() + " (Weight: " + weight + ") created.");
        } else if (reverseEdge instanceof DirectedEdge && reverseEdge.getWeight() == weight) {
            edges.remove(reverseEdge);
            to.getNeighbors().remove(from);

            Edge undirected = new UndirectedEdge(from, to, weight);
            from.getNeighbors().put(to, undirected);
            to.getNeighbors().put(from, undirected);
            edges.add(undirected);
            setStatus("Merged into Undirected Edge " + from.getName() + " \u2194 " + to.getName() + " (Weight: " + weight + ").");
        } else {
            if (reverseEdge instanceof UndirectedEdge) {
                edges.remove(reverseEdge);
                Edge preservedReverse = new DirectedEdge(to, from, reverseEdge.getWeight());
                to.getNeighbors().put(from, preservedReverse);
                edges.add(preservedReverse);
            }
            Edge edge = new DirectedEdge(from, to, weight);
            from.getNeighbors().put(to, edge);
            edges.add(edge);
            setStatus("Directed Edge " + from.getName() + " \u2192 " + to.getName() + " (Weight: " + weight + ") created.");
        }
    }

    private boolean isPositionValid(double x, double y, Node ignoredNode) {
        double minDistance = (2 * NODE_RADIUS) + 15.0;
        double minDistanceSq = minDistance * minDistance;

        for (Node node : nodes) {
            if (node == ignoredNode) {
                continue;
            }
            double dx = node.getPosX() - x;
            double dy = node.getPosY() - y;

            if ((dx * dx) + (dy * dy) < minDistanceSq) {
                return false;
            }
        }
        return true;
    }

    private void updateResponsiveLayout() {
        double w = rootPane.getWidth();
        double h = rootPane.getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }

        double baseFont = Math.max(14.0, Math.min(22.0, Math.min(w * 0.011, h * 0.019)));
        double titleFont = baseFont * 1.25;

        String controlStyle = String.format("-fx-font-size: %.1fpx;", baseFont);
        String boldStyle = String.format("-fx-font-size: %.1fpx; -fx-font-weight: bold;", baseFont);
        String titleStyle = String.format("-fx-font-size: %.1fpx; -fx-font-weight: bold;", titleFont);

        selectStartEndButton.setStyle(controlStyle);
        runButton.setStyle(controlStyle);
        createButton.setStyle(controlStyle);
        updateStatusStyle();

        if (addNodeToolButton != null) addNodeToolButton.setStyle(controlStyle);
        if (eraseToolButton != null) eraseToolButton.setStyle(boldStyle);
        if (clearGraphButton != null) clearGraphButton.setStyle(controlStyle);
        if (directedRadio != null) directedRadio.setStyle(controlStyle);
        if (undirectedRadio != null) undirectedRadio.setStyle(controlStyle);
        if (titleLabel != null) titleLabel.setStyle(titleStyle);
        if (subtitleLabel != null) subtitleLabel.setStyle(boldStyle);

        if (creatorDrawer != null) {
            creatorDrawer.setSpacing(Math.max(12.0, h * 0.016));
        }
    }

    private void updateStatusStyle() {
        if (statusField == null || rootPane == null) return;
        double w = rootPane.getWidth();
        double h = rootPane.getHeight();
        double baseFont = (w > 0 && h > 0)
                ? Math.max(14.0, Math.min(22.0, Math.min(w * 0.011, h * 0.019)))
                : 15.0;

        boolean noPathFound = dijkstra != null
                && dijkstra.isFinished()
                && dijkstra.getShortestPath().isEmpty()
                && dijkstraStartNode != null
                && dijkstraEndNode != null;

        if (noPathFound) {
            statusField.setStyle(String.format(
                    "-fx-font-size: %.1fpx; -fx-text-fill: #dc2626; -fx-font-weight: bold;", baseFont));
        } else {
            statusField.setStyle(String.format("-fx-font-size: %.1fpx;", baseFont));
        }
    }

    private Node findNodeAt(double x, double y) {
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

    private void onSelectStartEnd() {
        if (nodes.size() < 2) {
            setStatus("Create at least 2 nodes first.");
            return;
        }

        if (dijkstra != null) {
            dijkstra.reset();
        }

        if (currentMode == ToolMode.SELECT_START_END) {
            currentMode = ToolMode.NONE;
            setStatus("Selection cancelled.");
        } else {
            dijkstraStartNode = null;
            dijkstraEndNode = null;
            currentMode = ToolMode.SELECT_START_END;
            setStatus("Click on the START node.");
        }
        redraw();
    }

    private void onRunDijkstra() {
        if (dijkstraStartNode == null || dijkstraEndNode == null) {
            setStatus("Please select Start and End node first!");
            return;
        }
        currentMode = ToolMode.NONE;
        dijkstra.runDijkstra(dijkstraStartNode, dijkstraEndNode);
    }

    private void onCreateGraph() {
        if (createMenuOpen) {
            runButton.setDisable(false);
            selectStartEndButton.setDisable(false);
            creatorDrawer.setVisible(false);
            createMenuOpen = false;
            currentMode = ToolMode.NONE;
            edgeStartNode = null;
            addNodeToolButton.setSelected(false);
            addEdgeToolButton.setSelected(false);
            if (eraseToolButton != null) eraseToolButton.setSelected(false);
        } else {
            if (dijkstra != null) {
                dijkstra.reset();
            }
            runButton.setDisable(true);
            selectStartEndButton.setDisable(true);
            creatorDrawer.setVisible(true);
            createMenuOpen = true;
            dijkstraStartNode = null;
            dijkstraEndNode = null;
        }
        redraw();
    }

    private void onSelectNodeTool() {
        edgeStartNode = null;
        if (addNodeToolButton.isSelected()) {
            addEdgeToolButton.setSelected(false);
            if (eraseToolButton != null) eraseToolButton.setSelected(false);
            currentMode = ToolMode.ADD_NODE;
            setStatus("Click on Canvas to place '" + nodeName + "'");
        } else {
            currentMode = ToolMode.NONE;
            setStatus("Ready.");
        }
        redraw();
    }

    private void onSelectEdgeTool() {
        edgeStartNode = null;
        if (addEdgeToolButton.isSelected()) {
            addNodeToolButton.setSelected(false);
            if (eraseToolButton != null) eraseToolButton.setSelected(false);
            currentMode = ToolMode.ADD_EDGE;
            setStatus("Select Start Node");
        } else {
            currentMode = ToolMode.NONE;
            setStatus("Ready.");
        }
        redraw();
    }

    private void onSelectEraseTool() {
        edgeStartNode = null;
        if (eraseToolButton.isSelected()) {
            addNodeToolButton.setSelected(false);
            addEdgeToolButton.setSelected(false);
            currentMode = ToolMode.ERASE;
            setStatus("Eraser active: Click on a node or edge to remove it.");
        } else {
            currentMode = ToolMode.NONE;
            setStatus("Ready.");
        }
        redraw();
    }

    private void onClearGraph() {
        if (dijkstra != null) {
            dijkstra.reset();
        }
        nodes.clear();
        edges.clear();
        nodeName = 'A';
        edgeStartNode = null;
        dijkstraStartNode = null;
        dijkstraEndNode = null;
        currentMode = ToolMode.NONE;
        addNodeToolButton.setSelected(false);
        addEdgeToolButton.setSelected(false);
        if (eraseToolButton != null) eraseToolButton.setSelected(false);
        setStatus("Graph cleared.");
        redraw();
    }

    private void redraw() {
        var gc = graphCanvas.getGraphicsContext2D();
        double w = graphCanvas.getWidth();
        double h = graphCanvas.getHeight();

        gc.clearRect(0, 0, w, h);

        for (Edge edge : edges) {
            drawEdge(gc, edge);
        }

        if (currentMode == ToolMode.ADD_EDGE && edgeStartNode != null && mouseX >= 0 && mouseY >= 0) {
            gc.save();
            gc.setStroke(javafx.scene.paint.Color.web("#94a3b8"));
            gc.setLineWidth(2.0);
            gc.setLineDashes(6.0);
            gc.strokeLine(edgeStartNode.getPosX(), edgeStartNode.getPosY(), mouseX, mouseY);
            gc.restore();
        }

        for (Node node : nodes) {
            drawNode(gc, node, node.getPosX(), node.getPosY(), node.getName(), false);
        }

        if (currentMode == ToolMode.ADD_NODE && mouseX >= 0 && mouseY >= 0) {
            drawNode(gc, null, mouseX, mouseY, String.valueOf(nodeName), true);
        }
    }

    private void drawEdge(javafx.scene.canvas.GraphicsContext gc, Edge edge) {
        double x1 = edge.getFrom().getPosX();
        double y1 = edge.getFrom().getPosY();
        double x2 = edge.getTo().getPosX();
        double y2 = edge.getTo().getPosY();

        double dx = x2 - x1;
        double dy = y2 - y1;
        double dist = Math.hypot(dx, dy);
        if (dist == 0) return;

        double angle = Math.atan2(dy, dx);

        boolean hasOppositeDirected = (edge instanceof DirectedEdge)
                && edge.getTo().getNeighbors().get(edge.getFrom()) instanceof DirectedEdge;
        double offset = hasOppositeDirected ? 8.0 : 0.0;
        double perpX = -Math.sin(angle) * offset;
        double perpY = Math.cos(angle) * offset;

        double startX = x1 + NODE_RADIUS * Math.cos(angle) + perpX;
        double startY = y1 + NODE_RADIUS * Math.sin(angle) + perpY;
        double endX = x2 - NODE_RADIUS * Math.cos(angle) + perpX;
        double endY = y2 - NODE_RADIUS * Math.sin(angle) + perpY;

        gc.save();

        boolean isShortest = isEdgeOnShortestPath(edge);
        boolean isExplored = dijkstra != null && !dijkstra.isFinished() && dijkstra.getExploredEdges().contains(edge);

        if (isShortest) {
            gc.setStroke(javafx.scene.paint.Color.web("#f59e0b"));
            gc.setLineWidth(4.0);
        } else if (isExplored) {
            gc.setStroke(javafx.scene.paint.Color.web("#38bdf8"));
            gc.setLineWidth(3.0);
        } else {
            gc.setStroke(javafx.scene.paint.Color.web("#f8fafc"));
            gc.setLineWidth(2.5);
        }

        gc.strokeLine(startX, startY, endX, endY);

        drawArrowHead(gc, endX, endY, angle);

        if (edge instanceof UndirectedEdge) {
            drawArrowHead(gc, startX, startY, angle + Math.PI);
        }

        double midX = (startX + endX) / 2.0;
        double midY = (startY + endY) / 2.0;

        String weightText = String.valueOf(edge.getWeight());
        gc.setFill(javafx.scene.paint.Color.web(BACKGROUND_HEX));
        gc.fillOval(midX - 11, midY - 11, 22, 22);

        gc.setFill(javafx.scene.paint.Color.web("#f87171"));
        gc.setFont(javafx.scene.text.Font.font("System", javafx.scene.text.FontWeight.BOLD, 14));
        gc.setTextAlign(javafx.scene.text.TextAlignment.CENTER);
        gc.setTextBaseline(javafx.geometry.VPos.CENTER);
        gc.fillText(weightText, midX, midY);

        gc.restore();
    }

    private void drawArrowHead(javafx.scene.canvas.GraphicsContext gc, double tipX, double tipY, double angle) {
        double arrowLen = 12.0;
        double arrowAngle = Math.toRadians(25.0);
        double ax1 = tipX - arrowLen * Math.cos(angle - arrowAngle);
        double ay1 = tipY - arrowLen * Math.sin(angle - arrowAngle);
        double ax2 = tipX - arrowLen * Math.cos(angle + arrowAngle);
        double ay2 = tipY - arrowLen * Math.sin(angle + arrowAngle);

        gc.strokeLine(tipX, tipY, ax1, ay1);
        gc.strokeLine(tipX, tipY, ax2, ay2);
    }

    private void drawNode(javafx.scene.canvas.GraphicsContext gc, Node node, double x, double y, String label, boolean isPreview) {
        gc.save();
        if (isPreview) {
            gc.setGlobalAlpha(0.55);
        }

        boolean isSelectedStart = (node != null && node == edgeStartNode);
        boolean isDijkstraStart = (node != null && node == dijkstraStartNode);
        boolean isDijkstraEnd = (node != null && node == dijkstraEndNode);
        boolean isRunning = (dijkstra != null && !dijkstra.isFinished());
        boolean isCurrent = (node != null && isRunning && node == dijkstra.getCurrentNode());
        boolean isVisited = (node != null && isRunning && dijkstra.getVisitedNodes().contains(node));
        boolean isOnShortestPath = (node != null && dijkstra != null && dijkstra.getShortestPath().contains(node));

        if (isCurrent) {
            gc.setFill(javafx.scene.paint.Color.web("#2563eb"));
        } else if (isDijkstraStart) {
            gc.setFill(javafx.scene.paint.Color.web("#bbf7d0"));
        } else if (isDijkstraEnd) {
            gc.setFill(javafx.scene.paint.Color.web("#fecaca"));
        } else if (isOnShortestPath) {
            gc.setFill(javafx.scene.paint.Color.web("#fef3c7"));
        } else if (isVisited) {
            gc.setFill(javafx.scene.paint.Color.web("#bae6fd"));
        } else {
            gc.setFill(javafx.scene.paint.Color.WHITE);
        }
        gc.fillOval(x - NODE_RADIUS, y - NODE_RADIUS, NODE_RADIUS * 2, NODE_RADIUS * 2);

        if (isSelectedStart) {
            gc.setStroke(javafx.scene.paint.Color.ORANGE);
        } else if (isDijkstraStart) {
            gc.setStroke(javafx.scene.paint.Color.web("#16a34a"));
        } else if (isDijkstraEnd) {
            gc.setStroke(javafx.scene.paint.Color.web("#dc2626"));
        } else if (isCurrent) {
            gc.setStroke(javafx.scene.paint.Color.web("#1d4ed8"));
        } else if (isOnShortestPath) {
            gc.setStroke(javafx.scene.paint.Color.web("#f59e0b"));
        } else if (isVisited) {
            gc.setStroke(javafx.scene.paint.Color.web("#0284c7"));
        } else {
            gc.setStroke(javafx.scene.paint.Color.web("#2563eb"));
        }
        gc.setLineWidth(3.0);
        gc.strokeOval(x - NODE_RADIUS, y - NODE_RADIUS, NODE_RADIUS * 2, NODE_RADIUS * 2);

        gc.setFill(isCurrent ? javafx.scene.paint.Color.WHITE : javafx.scene.paint.Color.web("#1e293b"));
        gc.setFont(javafx.scene.text.Font.font("System", javafx.scene.text.FontWeight.BOLD, 15));
        gc.setTextAlign(javafx.scene.text.TextAlignment.CENTER);
        gc.setTextBaseline(javafx.geometry.VPos.CENTER);
        gc.fillText(label, x, y);

        gc.restore();
    }

    private boolean isEdgeOnShortestPath(Edge edge) {
        if (dijkstra == null) return false;
        var path = dijkstra.getShortestPath();
        for (int i = 0; i < path.size() - 1; i++) {
            Node a = path.get(i);
            Node b = path.get(i + 1);
            boolean forward = edge.getFrom() == a && edge.getTo() == b;
            boolean backward = (edge instanceof UndirectedEdge) && edge.getFrom() == b && edge.getTo() == a;
            if (forward || backward) {
                return true;
            }
        }
        return false;
    }

    private void disableAllButtons() {
        runButton.setDisable(true);
        selectStartEndButton.setDisable(true);
        createButton.setDisable(true);
    }

    private void setStatus(String message) {
        if (statusField != null) {
            statusField.setText(message);
            updateStatusStyle();
        }
    }

    private static char nextNodeLabel(char current) {
        if (current == 'Z') {
            return 'a';
        }
        if (current == 'z') {
            return 'A';
        }
        return (char) (current + 1);
    }
}