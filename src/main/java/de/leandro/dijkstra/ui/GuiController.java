package de.leandro.dijkstra.ui;

import de.leandro.dijkstra.algorithm.DijkstraAlgorithm;
import de.leandro.dijkstra.model.Edge;
import de.leandro.dijkstra.model.GraphModel;
import de.leandro.dijkstra.model.Node;
import de.leandro.dijkstra.model.UndirectedEdge;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.stage.StageStyle;

import java.util.List;
import java.util.Objects;
import java.util.Set;

import static de.leandro.dijkstra.ui.GraphGeometry.MIN_NODE_GAP;
import static de.leandro.dijkstra.ui.GraphGeometry.NODE_RADIUS;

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
    private ToolMode currentMode = ToolMode.NONE;

    private final GraphModel graph = new GraphModel();
    private GraphRenderer renderer;
    private DijkstraAlgorithm dijkstra;
    private boolean algorithmRunning = false;

    private Node edgeStartNode = null;
    private Node dijkstraStartNode = null;
    private Node dijkstraEndNode = null;
    private Node draggedNode = null;

    private double mouseX = -1;
    private double mouseY = -1;

    @FXML
    public void initialize() {
        renderer = new GraphRenderer(graphCanvas);

        dijkstra = new DijkstraAlgorithm(600, graph.getNodes());
        dijkstra.setOnStepUpdate(this::redraw);
        dijkstra.setOnStatusUpdate(this::setStatus);

        graphCanvas.widthProperty().bind(canvasContainer.widthProperty());
        graphCanvas.heightProperty().bind(canvasContainer.heightProperty());
        graphCanvas.widthProperty().addListener((obs, oldVal, newVal) -> redraw());
        graphCanvas.heightProperty().addListener((obs, oldVal, newVal) -> redraw());

        if (creatorDrawer != null && rootPane != null) {
            creatorDrawer.prefWidthProperty().bind(
                    Bindings.max(240.0, Bindings.min(400.0, rootPane.widthProperty().multiply(0.18)))
            );
            creatorDrawer.minWidthProperty().bind(creatorDrawer.prefWidthProperty());
            creatorDrawer.maxWidthProperty().bind(creatorDrawer.prefWidthProperty());
        }

        if (rootPane != null) {
            var dynamicBtnHeight = Bindings.max(42.0,
                    Bindings.min(72.0, rootPane.heightProperty().multiply(0.055)));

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
                dijkstra.setStepDelayMs(delayMs);
            });
        }

        selectStartEndButton.setOnAction(event -> onSelectStartEnd());
        runButton.setOnAction(event -> onRunAlgorithm());
        createButton.setOnAction(event -> onCreateGraph());
        addNodeToolButton.setOnAction(event -> onSelectNodeTool());
        addEdgeToolButton.setOnAction(event -> onSelectEdgeTool());
        eraseToolButton.setOnAction(event -> onSelectEraseTool());
        clearGraphButton.setOnAction(event -> onClearGraph());

        initMouseHandlers();
        setStatus("Ready.");
    }

    private void initMouseHandlers() {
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

        // Mouse input events
        graphCanvas.setOnMousePressed(event -> handleMousePressed(event.getX(), event.getY()));
        graphCanvas.setOnMouseDragged(event -> handleMouseDragged(event.getX(), event.getY()));
        graphCanvas.setOnMouseReleased(event -> draggedNode = null);
    }

    private void handleMousePressed(double x, double y) {
        switch (currentMode) {
            case ADD_NODE -> {
                if (!graph.canAddNode()) {
                    setStatus("Maximum of nodes reached.");
                    return;
                }
                if (!GraphGeometry.isPositionValid(graph.getNodes(), x, y, null)) {
                    setStatus("Too close to other Node!");
                    return;
                }
                Node newNode = graph.addNode((int) x, (int) y);
                draggedNode = newNode;
                setStatus("Node '" + newNode.getName() + "' placed.");
                redraw();
            }
            case ADD_EDGE -> {
                Node clickedNode = GraphGeometry.findNodeAt(graph.getNodes(), x, y);
                if (clickedNode == null) {
                    setStatus("Select a node");
                    return;
                }
                if (edgeStartNode == null) {
                    edgeStartNode = clickedNode;
                    setStatus("Start: '" + edgeStartNode.getName() + "'. Select End node.");
                } else if (clickedNode == edgeStartNode) {
                    setStatus("Select a different End node.");
                } else {
                    Integer weight = promptEdgeWeight(edgeStartNode.getName(), clickedNode.getName());
                    if (weight != null) {
                        boolean undirected = undirectedRadio != null && undirectedRadio.isSelected();
                        setStatus(graph.createOrUpdateEdge(edgeStartNode, clickedNode, weight, undirected));
                    }
                    edgeStartNode = null;
                }
                redraw();
            }
            case ERASE -> {
                Node clickedNode = GraphGeometry.findNodeAt(graph.getNodes(), x, y);
                if (clickedNode != null) {
                    resetAlgorithm();
                    graph.removeNode(clickedNode);
                    if (clickedNode == dijkstraStartNode) dijkstraStartNode = null;
                    if (clickedNode == dijkstraEndNode) dijkstraEndNode = null;
                    if (clickedNode == edgeStartNode) edgeStartNode = null;
                    setStatus("Erased node '" + clickedNode.getName() + "' and its connected edges.");
                    redraw();
                    return;
                }
                Edge clickedEdge = GraphGeometry.findEdgeAt(graph.getEdges(), x, y);
                if (clickedEdge != null) {
                    resetAlgorithm();
                    graph.removeEdge(clickedEdge);
                    String arrow = (clickedEdge instanceof UndirectedEdge) ? " \u2194 " : " \u2192 ";
                    setStatus("Erased edge " + clickedEdge.getFrom().getName() + arrow + clickedEdge.getTo().getName() + ".");
                    redraw();
                    return;
                }
                setStatus("Click on a node or an edge to erase it.");
            }
            case SELECT_START_END -> {
                Node clickedNode = GraphGeometry.findNodeAt(graph.getNodes(), x, y);
                if (clickedNode == null) {
                    setStatus("Please click directly on a node.");
                    return;
                }
                if (dijkstraStartNode == null) {
                    dijkstraStartNode = clickedNode;
                    setStatus("Start: '" + dijkstraStartNode.getName() + "'. Now click on the END node.");
                } else if (clickedNode == dijkstraStartNode) {
                    setStatus("End node must be different from Start node.");
                } else {
                    dijkstraEndNode = clickedNode;
                    currentMode = ToolMode.NONE;
                    setStatus("Start: '" + dijkstraStartNode.getName() + "' \u2192 End: '" + dijkstraEndNode.getName() + "'. Ready to run!");
                }
                redraw();
            }
            case NONE -> draggedNode = GraphGeometry.findNodeAt(graph.getNodes(), x, y);
        }
    }

    private void handleMouseDragged(double x, double y) {
        if (draggedNode == null) return;

        double targetX = Math.max(NODE_RADIUS, Math.min(graphCanvas.getWidth() - NODE_RADIUS, x));
        double targetY = Math.max(NODE_RADIUS, Math.min(graphCanvas.getHeight() - NODE_RADIUS, y));
        double minDistance = (2 * NODE_RADIUS) + MIN_NODE_GAP;

        for (Node other : graph.getNodes()) {
            if (other == draggedNode) continue;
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

        if (GraphGeometry.isPositionValid(graph.getNodes(), targetX, targetY, draggedNode)) {
            draggedNode.setPosX((int) Math.round(targetX));
            draggedNode.setPosY((int) Math.round(targetY));
            redraw();
        }
    }

    // Display weight window
    private Integer promptEdgeWeight(String fromName, String toName) {
        TextInputDialog dialog = new TextInputDialog("1");
        dialog.initOwner(rootPane.getScene().getWindow());
        dialog.initStyle(StageStyle.UNDECORATED);
        dialog.setTitle("Edge weight");
        dialog.setHeaderText("Connection: " + fromName + " \u2192 " + toName);
        dialog.setContentText("Enter weight:");

        dialog.setGraphic(null);

        // Css
        DialogPane dialogPane = dialog.getDialogPane();
        dialogPane.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/css/style.css")).toExternalForm());
        dialogPane.getStyleClass().add("custom-dialog");

        var result = dialog.showAndWait(); // var to dynamically adjust output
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

    private void redraw() {

        if (algorithmRunning && dijkstra != null && dijkstra.isFinished()) {
            algorithmRunning = false;
            runButton.setText("Run");
        }
        boolean isRunning = dijkstra != null && !dijkstra.isFinished();


        GraphRenderer.RenderState state = new GraphRenderer.RenderState(
                graph.getNodes(),
                graph.getEdges(),
                edgeStartNode,
                dijkstraStartNode,
                dijkstraEndNode,
                isRunning ? dijkstra.getCurrentNode() : null,
                isRunning ? dijkstra.getVisitedNodes() : Set.of(),
                isRunning ? dijkstra.getExploredEdges() : Set.of(),
                dijkstra != null ? dijkstra.getShortestPath() : List.of(),
                isRunning,
                currentMode == ToolMode.ADD_NODE ? String.valueOf(graph.peekNextLabel()) : null,
                currentMode == ToolMode.ADD_EDGE && edgeStartNode != null,
                mouseX,
                mouseY
        );

        // submitting current snapshot to renderer
        renderer.render(state);
    }

    // style and size of UI Layout
    private void updateResponsiveLayout() {
        double w = rootPane.getWidth();
        double h = rootPane.getHeight();
        if (w <= 0 || h <= 0) return;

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
        if (creatorDrawer != null) creatorDrawer.setSpacing(Math.max(12.0, h * 0.016));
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


    // Main buttons events

    private void onSelectStartEnd() {
        if (graph.getNodes().size() < 2) {
            setStatus("Create at least 2 nodes first.");
            return;
        }
        resetAlgorithm();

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

    private void onRunAlgorithm() {
        if (dijkstraStartNode == null || dijkstraEndNode == null) {
            setStatus("Please select Start and End node first!");
            return;
        }
        currentMode = ToolMode.NONE;

        if (!algorithmRunning) {
            algorithmRunning = true;
            dijkstra.setPaused(false);
            runButton.setText("Pause");
            dijkstra.runDijkstra(dijkstraStartNode, dijkstraEndNode);
        } else if (dijkstra.isPaused()) {
            dijkstra.setPaused(false);
            runButton.setText("Pause");
        } else {
            dijkstra.setPaused(true);
            runButton.setText("Resume");
        }
    }

    private void resetAlgorithm() {
        dijkstra.reset();
        algorithmRunning = false;
        runButton.setText("Run");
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
            resetAlgorithm();
            runButton.setDisable(true);
            selectStartEndButton.setDisable(true);
            creatorDrawer.setVisible(true);
            createMenuOpen = true;
            dijkstraStartNode = null;
            dijkstraEndNode = null;
        }
        redraw();
    }

    // Create Menu buttons

    private void onSelectNodeTool() {
        edgeStartNode = null;
        if (addNodeToolButton.isSelected()) {
            addEdgeToolButton.setSelected(false);
            if (eraseToolButton != null) eraseToolButton.setSelected(false);
            currentMode = ToolMode.ADD_NODE;
            setStatus("Click on Canvas to place '" + graph.peekNextLabel() + "'");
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
        resetAlgorithm();
        graph.clear();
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

    // update text status
    private void setStatus(String message) {
        if (statusField != null) {
            statusField.setText(message);
            updateStatusStyle();
        }
    }
}