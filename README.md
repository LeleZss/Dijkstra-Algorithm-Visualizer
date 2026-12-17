# Dijkstra Algorithm Visualizer

An interactive **JavaFX** desktop application to build graphs and visualize Dijkstra's shortest path algorithm step by step.

![App Screenshot](docs/app_screenshot_1.png)

## Features

- **Interactive Graph Editor:** Place nodes, drag & drop them with collision detection, and draw directed or undirected edges with custom weights.
- **Eraser Tool:** Click any node or edge to remove it cleanly.
- **Live Visualization:** Watch the algorithm explore nodes and edges in real time with a highlighted shortest path.
- **Speed Control:** Adjust the animation delay dynamically while running via the speed slider.
- **Auto-Merging:** Adding two directed edges in opposite directions with the same weight automatically merges them into an undirected edge.

#### Planned features
- Step button for step by step execution of Dijkstra shortest path algorithm
- Allow for dragging of edges
- Sound effects when clicking buttons
- Support for additional shortest path algorithms (e.g. A*)

## Tech Stack

- **Java** & **JavaFX** (Canvas rendering + FXML + custom dark-mode CSS)
- **Maven**

## Getting Started

### Prerequisites

- Java 21+ 
- Maven

## Download & Run (Windows)
You can run the visualizer without installing Java:
1. Go to the [Releases](https://github.com/LeleZss/Dijkstra-Algorithm-Visualizer/releases) page and download the latest `Windows .zip` archive.
2. Extract the archive and run `Dijkstra Visualizer.exe`.

