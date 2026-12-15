package UI;

import common.CellType;
import common.Pair;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.Rectangle2D;
import java.util.HashMap;
import java.util.Map;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;

public class MapView extends JPanel {
    private static final Color BACKGROUND = new Color(27, 35, 47);
    private static final Color TEXT = new Color(229, 236, 245);
    private static final Color CELL_BORDER = new Color(45, 55, 70);
    private static final double DEFAULT_CELL_SIZE = 12;
    private static final double MIN_CELL_SIZE = 0.5;
    private static final double MAX_CELL_SIZE = 64;
    private static final double ZOOM_STEP = 1.25;

    private final JPanel canvas = new JPanel() {
        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            paintMap((Graphics2D) graphics);
        }
    };
    private final JLabel zoomLabel = new JLabel();
    private final JToggleButton followButton = new JToggleButton("Seguir", true);
    private Map<Pair<Integer, Integer>, CellType> cells = new HashMap<>();
    private Pair<Integer, Integer> agentPosition;
    private double cellSize = DEFAULT_CELL_SIZE;
    private double centerRow = 0.5;
    private double centerCol = 0.5;
    private boolean fitToMap;
    private Point dragPosition;

    public MapView() {
        super(new BorderLayout(0, 4));
        setBackground(BACKGROUND);
        canvas.setBackground(BACKGROUND);
        canvas.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 4));
        controls.setBackground(BACKGROUND);
        JButton zoomOut = new JButton("−");
        JButton zoomIn = new JButton("+");
        JButton fitButton = new JButton("Ver todo");
        JButton centerButton = new JButton("Centrar");
        zoomOut.setToolTipText("Alejar el mapa");
        zoomIn.setToolTipText("Acercar el mapa");
        fitButton.setToolTipText("Mostrar todas las celdas conocidas y los destinos");
        centerButton.setToolTipText("Centrar la vista y volver a seguir al agente");
        followButton.setToolTipText("Mantener al agente en el centro mientras se mueve");
        zoomLabel.setForeground(TEXT);
        controls.add(zoomOut);
        controls.add(zoomLabel);
        controls.add(zoomIn);
        controls.add(fitButton);
        controls.add(centerButton);
        controls.add(followButton);

        zoomOut.addActionListener(event -> zoomAt(1 / ZOOM_STEP, canvasCenter()));
        zoomIn.addActionListener(event -> zoomAt(ZOOM_STEP, canvasCenter()));
        fitButton.addActionListener(event -> {
            fitToMap = true;
            followButton.setSelected(false);
            fitKnownMap();
        });
        centerButton.addActionListener(event -> {
            fitToMap = false;
            followButton.setSelected(true);
            centerOnAgent();
        });
        followButton.addActionListener(event -> {
            if (followButton.isSelected()) {
                fitToMap = false;
                centerOnAgent();
            }
        });

        JLabel hint = new JLabel("Rueda: zoom · Arrastrar: mover el mapa");
        hint.setForeground(TEXT);
        add(controls, BorderLayout.NORTH);
        add(canvas, BorderLayout.CENTER);
        add(hint, BorderLayout.SOUTH);
        updateZoomLabel();

        MouseAdapter navigation = new MouseAdapter() {
            @Override
            public void mouseWheelMoved(MouseWheelEvent event) {
                zoomAt(Math.pow(ZOOM_STEP, -event.getPreciseWheelRotation()), event.getPoint());
            }

            @Override
            public void mousePressed(MouseEvent event) {
                if (SwingUtilities.isLeftMouseButton(event)) {
                    dragPosition = event.getPoint();
                    canvas.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
                }
            }

            @Override
            public void mouseDragged(MouseEvent event) {
                if (dragPosition == null) {
                    return;
                }
                fitToMap = false;
                followButton.setSelected(false);
                centerCol -= (event.getX() - dragPosition.x) / cellSize;
                centerRow -= (event.getY() - dragPosition.y) / cellSize;
                dragPosition = event.getPoint();
                canvas.repaint();
            }

            @Override
            public void mouseReleased(MouseEvent event) {
                dragPosition = null;
                canvas.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            }
        };
        canvas.addMouseListener(navigation);
        canvas.addMouseMotionListener(navigation);
        canvas.addMouseWheelListener(navigation);
        canvas.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent event) {
                if (fitToMap) {
                    fitKnownMap();
                }
            }
        });
    }

    public void updateMap(Map<Pair<Integer, Integer>, CellType> map,
            Pair<Integer, Integer> position) {
        if (map == null || position == null || position.getFirst() == null
                || position.getSecond() == null) {
            return;
        }
        // Guardamos una foto del mapa antes de encolarla en el hilo de Swing.
        Map<Pair<Integer, Integer>, CellType> snapshot = new HashMap<>(map);
        Pair<Integer, Integer> agentSnapshot = new Pair<>(position.getFirst(), position.getSecond());
        Runnable update = () -> {
            cells = snapshot;
            agentPosition = agentSnapshot;
            if (fitToMap) {
                fitKnownMap();
            } else if (followButton.isSelected()) {
                centerOnAgent();
            }
            canvas.repaint();
        };
        if (SwingUtilities.isEventDispatchThread()) {
            update.run();
        } else {
            SwingUtilities.invokeLater(update);
        }
    }

    public void clearMap() {
        cells.clear();
        agentPosition = null;
        cellSize = DEFAULT_CELL_SIZE;
        centerRow = 0.5;
        centerCol = 0.5;
        fitToMap = false;
        followButton.setSelected(true);
        updateZoomLabel();
        canvas.repaint();
    }

    private Point canvasCenter() {
        return new Point(canvas.getWidth() / 2, canvas.getHeight() / 2);
    }

    private void zoomAt(double factor, Point anchor) {
        // Conservamos bajo el cursor la misma celda al cambiar la escala.
        double colAtAnchor = centerCol + (anchor.x - canvas.getWidth() / 2.0) / cellSize;
        double rowAtAnchor = centerRow + (anchor.y - canvas.getHeight() / 2.0) / cellSize;
        double minimumSize = Math.min(MIN_CELL_SIZE, cellSize);
        double nextSize = Math.max(minimumSize, Math.min(MAX_CELL_SIZE, cellSize * factor));
        if (nextSize == cellSize) {
            return;
        }
        fitToMap = false;
        cellSize = nextSize;
        centerCol = colAtAnchor - (anchor.x - canvas.getWidth() / 2.0) / cellSize;
        centerRow = rowAtAnchor - (anchor.y - canvas.getHeight() / 2.0) / cellSize;
        updateZoomLabel();
        canvas.repaint();
    }

    private void centerOnAgent() {
        if (agentPosition != null) {
            centerRow = agentPosition.getFirst() + 0.5;
            centerCol = agentPosition.getSecond() + 0.5;
            canvas.repaint();
        }
    }

    private void fitKnownMap() {
        if (agentPosition == null || canvas.getWidth() <= 0 || canvas.getHeight() <= 0) {
            return;
        }
        int minRow = agentPosition.getFirst();
        int maxRow = minRow;
        int minCol = agentPosition.getSecond();
        int maxCol = minCol;
        for (var entry : cells.entrySet()) {
            if (entry.getValue() == null || entry.getValue() == CellType.UNKNOWN) {
                continue;
            }
            Pair<Integer, Integer> position = entry.getKey();
            minRow = Math.min(minRow, position.getFirst());
            maxRow = Math.max(maxRow, position.getFirst());
            minCol = Math.min(minCol, position.getSecond());
            maxCol = Math.max(maxCol, position.getSecond());
        }
        centerRow = (minRow + (double) maxRow + 1) / 2;
        centerCol = (minCol + (double) maxCol + 1) / 2;
        double rows = Math.max(10, maxRow - (double) minRow + 5);
        double cols = Math.max(10, maxCol - (double) minCol + 5);
        cellSize = Math.min(MAX_CELL_SIZE,
                Math.min(canvas.getWidth() / cols, canvas.getHeight() / rows));
        updateZoomLabel();
        canvas.repaint();
    }

    private void updateZoomLabel() {
        zoomLabel.setText(Math.round(cellSize / DEFAULT_CELL_SIZE * 100) + "%");
    }

    private void paintMap(Graphics2D graphics) {
        for (var entry : cells.entrySet()) {
            if (entry.getValue() != null && entry.getValue() != CellType.UNKNOWN) {
                paintCell(graphics, entry.getKey(), entry.getValue());
            }
        }
        if (agentPosition != null) {
            paintCell(graphics, agentPosition, CellType.AGENT);
        }

        // Al alejar mucho, ocultamos las líneas para que no tapen las celdas.
        if (cellSize >= 5) {
            graphics.setColor(CELL_BORDER);
            int firstCol = Math.max(0, (int) Math.floor(centerCol - canvas.getWidth() / (2 * cellSize)));
            int lastCol = (int) Math.ceil(centerCol + canvas.getWidth() / (2 * cellSize));
            int firstRow = Math.max(0, (int) Math.floor(centerRow - canvas.getHeight() / (2 * cellSize)));
            int lastRow = (int) Math.ceil(centerRow + canvas.getHeight() / (2 * cellSize));
            for (int col = firstCol; col <= lastCol; col++) {
                int x = (int) Math.round((col - centerCol) * cellSize + canvas.getWidth() / 2.0);
                graphics.drawLine(x, 0, x, canvas.getHeight());
            }
            for (int row = firstRow; row <= lastRow; row++) {
                int y = (int) Math.round((row - centerRow) * cellSize + canvas.getHeight() / 2.0);
                graphics.drawLine(0, y, canvas.getWidth(), y);
            }
        }
    }

    private void paintCell(Graphics2D graphics, Pair<Integer, Integer> position, CellType type) {
        double x = (position.getSecond() - centerCol) * cellSize + canvas.getWidth() / 2.0;
        double y = (position.getFirst() - centerRow) * cellSize + canvas.getHeight() / 2.0;
        if (x + cellSize < 0 || y + cellSize < 0 || x > canvas.getWidth() || y > canvas.getHeight()) {
            return;
        }
        graphics.setColor(switch (type) {
            case WALL -> new Color(100, 100, 100);
            case FREE -> new Color(27, 187, 47);
            case AGENT -> new Color(255, 35, 47);
            case GOAL -> new Color(255, 255, 47);
            case UNKNOWN -> BACKGROUND;
        });
        // El agente y los destinos siguen siendo visibles al ver mapas muy grandes.
        double paintedSize = type == CellType.AGENT || type == CellType.GOAL
                ? Math.max(3, cellSize) : cellSize;
        double offset = (cellSize - paintedSize) / 2;
        graphics.fill(new Rectangle2D.Double(x + offset, y + offset, paintedSize, paintedSize));
    }
}
