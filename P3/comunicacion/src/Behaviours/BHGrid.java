package Behaviours;

import Agents.AgentGrid;
import Agents.AgentSearcher;
import jade.core.behaviours.Behaviour;
import common.RunStatus;
import entorno.EnvironmentGrid;
import common.CellType;
import common.Direction;
import java.util.*;
import common.Pair;
import entorno.Main;

public class BHGrid extends Behaviour {

    private int exitCode = 0;
    private EnvironmentGrid grid;
    private Direction direction = null;

    //orden: norte, este, sur, oeste
    private ArrayList<Double> distances = new ArrayList<>();
    private ArrayList<Pair<Integer, Integer>> adjacentCells = new ArrayList<>();
    private Pair<Integer, Integer> optimalCell = null;
    private Direction optimalDirection;
    private Map<Direction, CellType> bumpers = new HashMap<>();
    private boolean active_hand = false;
    private String hand_decision = "";
    private int wallFollowStartDistance = -1;
    Direction[] directions = {
        Direction.NORTH,
        Direction.EAST,
        Direction.SOUTH,
        Direction.WEST
    };
    private Direction last_move = null;
    private Pair<Integer, Integer> position = new Pair<>(-1, -1);
    private Pair<Integer, Integer> objetivo = new Pair<>(-1, -1);

    @Override
    public void action() {

        grid = (EnvironmentGrid) ((AgentGrid) myAgent).environment;
        AgentGrid agent = (AgentGrid) myAgent;

        try {
            agent.debug("BHGrid: ENTORNO -> checkStatus().");
            grid.checkStatus();
            agent.debug("BHGrid: ENTORNO <- checkStatus(): estado=" + grid.runStatus);

            if (grid.runStatus == RunStatus.ACTIVE) {
                agent.debug("BHGrid: ENTORNO -> getPos().");
                position = grid.getPos();
                agent.debug("BHGrid: ENTORNO <- getPos(): posicion=" + position);
                agent.debug("BHGrid: ENTORNO -> getTargetPos().");
                objetivo = grid.getTargetPos();
                agent.debug("BHGrid: ENTORNO <- getTargetPos(): objetivo=" + objetivo);
                ((AgentGrid) myAgent).position = position;
                if (!position.equals(objetivo)) {

                    agent.debug("BHGrid: ENTORNO -> getBumpers().");
                    bumpers = grid.getBumpers();
                    agent.debug("BHGrid: ENTORNO <- getBumpers(): " + bumpers);

                    calculateOptimalCell(position, objetivo);
                    CellType optimalCellType = bumpers.get(optimalDirection);
                    int currentDistance = manhattanDistance(position, objetivo);

                    if (active_hand
                            && (optimalCellType == CellType.FREE || optimalCellType == CellType.GOAL)
                            && currentDistance < wallFollowStartDistance) {
                        // La ruta preferida está libre y ya hemos progresado desde el obstáculo.
                        active_hand = false;
                        wallFollowStartDistance = -1;
                        move(optimalDirection);
                        Main.printGUI("[COMPORTAMIENTO]: Se pasa de mano " + hand_decision + " a greedy");
                    } else if (!active_hand && (optimalCellType == CellType.FREE || optimalCellType == CellType.GOAL)) {
                        move(optimalDirection);
                        Main.printGUI("[COMPORTAMIENTO]: Greedy");
                    } else if (!active_hand && optimalCellType == CellType.WALL) {
                        // Orientarse en paralelo al muro para dejarlo a la derecha.
                        active_hand = true;
                        wallFollowStartDistance = currentDistance;

                        hand_decision = getOptimalHandType(objetivo);
                        last_move = (hand_decision.equals("right")) ? turnLeft(optimalDirection) : turnRight(optimalDirection);
                        followWall(hand_decision);
                        Main.printGUI("[COMPORTAMIENTO]: Se pasa de greedy a mano " + hand_decision);
                    } else if (active_hand) {
                        followWall(hand_decision);
                        Main.printGUI("[COMPORTAMIENTO]: Mano " + hand_decision);
                    }
                } else {
                    agent.debug("BHGrid: OBJETIVO ALCANZADO en " + position
                            + "; termina la navegación y se pasa al siguiente comportamiento.");
                }
            }

        } catch (Exception e) {
            Main.printGUI("[GRID][ERROR] El agente no pudo consultar el entorno: " + e.getMessage());
            myAgent.doDelete();
        }

    }

    private void calculateOptimalCell(Pair<Integer, Integer> position,
            Pair<Integer, Integer> target) {
        int row = position.getFirst();
        int col = position.getSecond();

        adjacentCells.clear();
        distances.clear();
        // El orden coincide con bumpers y direcciones
        adjacentCells.add(new Pair<>(row - 1, col));
        adjacentCells.add(new Pair<>(row, col + 1));
        adjacentCells.add(new Pair<>(row + 1, col));
        adjacentCells.add(new Pair<>(row, col - 1));

        for (Pair<Integer, Integer> cell : adjacentCells) {
            double distance = manhattanDistance(cell, target);
            distances.add(distance);
        }

        double minimum = Collections.min(distances);
        optimalDirection = directions[distances.indexOf(minimum)];
        optimalCell = adjacentCells.get(distances.indexOf(minimum));
    }

    private int manhattanDistance(Pair<Integer, Integer> from,
            Pair<Integer, Integer> to) {
        return Math.abs(from.getFirst() - to.getFirst())
                + Math.abs(from.getSecond() - to.getSecond());
    }

    /**
     * Sigue la pared con la mano derecha o izquierda
     */
    private void followWall(String hand) {
        if (last_move == null) {
            // Por si acaso
            last_move = optimalDirection;
        }

        Direction[] choices = new Direction[4];

        if (hand.equals("right")) {
            choices[0] = turnRight(last_move);
            choices[2] = turnLeft(last_move);
        } else {
            choices[0] = turnLeft(last_move);
            choices[2] = turnRight(last_move);
        }

        choices[1] = last_move;
        choices[3] = opposite(last_move);

        for (Direction choice : choices) {
            if (bumpers.get(choice) == CellType.FREE || bumpers.get(choice) == CellType.GOAL) {
                move(choice);
                return;
            }
        }
    }

    private String getOptimalHandType(Pair<Integer, Integer> objetivo) {
        // Partimos de casillas_adyacentes (Norte, Este, Sur, Oeste)
        // Tenemos que mapear casillas adyacentes a delante, atrás, izquierda, derecha a orientación
        // Primero obtenemos como dirección de referencia el frente y a partir de ella sacamos los demás
        Direction frontDir = optimalDirection;
        Direction leftDir = getDirectionByOrientation("left", frontDir);
        Direction rightDir = getDirectionByOrientation("right", frontDir);
        Direction backDir = getDirectionByOrientation("back", frontDir);

        CellType leftType = bumpers.get(leftDir);
        CellType rightType = bumpers.get(rightDir);

        Direction newLeftDir = (leftType == CellType.FREE || leftType == CellType.GOAL) ? leftDir : backDir;
        Direction newRightDir = (rightType == CellType.FREE || rightType == CellType.GOAL) ? rightDir : backDir;

        Pair<Integer, Integer> newLeftPos = getPosByDirection(newLeftDir);
        Pair<Integer, Integer> newRightPos = getPosByDirection(newRightDir);

        double newLeftToGoal = manhattanDistance(newLeftPos, objetivo);
        double newRightToGoal = manhattanDistance(newRightPos, objetivo);

        return (newRightToGoal <= newLeftToGoal) ? "left" : "right";
    }

    private Pair<Integer, Integer> getPosByDirection(Direction direction) {
        for (int i = 0; i < directions.length; i++) {
            if (directions[i] == direction) {
                return adjacentCells.get(i);
            }
        }

        return null;
    }

    private Direction getDirectionByOrientation(String orientation, Direction referenceDir) {
        if (referenceDir == null) {
            return optimalDirection;
        }

        switch (orientation.toLowerCase()) {
            case "front":
                return referenceDir;
            case "left":
                return turnLeft(referenceDir);
            case "right":
                return turnRight(referenceDir);
            case "back":
                return opposite(referenceDir);
            default:
                throw new IllegalArgumentException("Orientación no válida: " + orientation);
        }
    }

    private void move(Direction nextDirection) {

        direction = nextDirection;
        AgentGrid agent = (AgentGrid) myAgent;
        agent.debug("BHGrid: ENTORNO -> getEnergyLeft() antes de mover " + direction);
        ((AgentGrid) myAgent).energy = grid.getEnergyLeft();
        agent.debug("BHGrid: ENTORNO <- getEnergyLeft(): energia=" + agent.energy);
        agent.debug("BHGrid: ENTORNO -> move(" + direction + "); desde=" + position);
        grid.move(direction);
        agent.debug("BHGrid: ENTORNO <- move(" + direction + "): estado=" + grid.runStatus);
        last_move = direction;
    }

    private Direction turnRight(Direction current) {
        switch (current) {
            case NORTH:
                return Direction.EAST;
            case EAST:
                return Direction.SOUTH;
            case SOUTH:
                return Direction.WEST;
            case WEST:
                return Direction.NORTH;
            default:
                throw new IllegalArgumentException("Dirección no válida: " + current);
        }
    }

    private Direction turnLeft(Direction current) {
        switch (current) {
            case NORTH:
                return Direction.WEST;
            case WEST:
                return Direction.SOUTH;
            case SOUTH:
                return Direction.EAST;
            case EAST:
                return Direction.NORTH;
            default:
                throw new IllegalArgumentException("Dirección no válida: " + current);
        }
    }

    private Direction opposite(Direction current) {
        switch (current) {
            case NORTH:
                return Direction.SOUTH;
            case SOUTH:
                return Direction.NORTH;
            case EAST:
                return Direction.WEST;
            case WEST:
                return Direction.EAST;
            default:
                throw new IllegalArgumentException("Dirección no válida: " + current);
        }
    }

    @Override
    public boolean done() {

        return (grid.runStatus != RunStatus.ACTIVE || position.equals(objetivo));
    }

    @Override
    public int onEnd() {
        ((AgentGrid) myAgent).debug("BHGrid.onEnd(): posicion=" + position + "; objetivo="
                + objetivo + "; coinciden=" + position.equals(objetivo) + "; estado=" + grid.runStatus);
        if (grid.runStatus == RunStatus.SUCCEEDED) {
            ((AgentGrid) myAgent).printMessage("RETO COMPLETADO");
            exitCode = 1;
        }

        if (!(myAgent instanceof AgentSearcher)) {
            myAgent.doDelete();
        }
        return exitCode;
    }
}
