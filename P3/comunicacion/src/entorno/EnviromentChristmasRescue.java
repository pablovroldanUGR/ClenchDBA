package entorno;

import api.ResponseLAB;
import common.Pair;
import common.CellType;
import common.Direction;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import api.AgentResponse;
import common.ChristmasObjective;
import static common.Direction.EAST;
import static common.Direction.NORTH;
import static common.Direction.SOUTH;
import static common.Direction.WEST;
import common.RunStatus;

public class EnviromentChristmasRescue extends Environment {

    // NOMBRE DE ROLES
    private String ROL_SEARCHER = "PRINCIPAL";
    private String ROL_SANTA = "SANTA";
    private String ROL_RUDOLPH = "RUDOLPH";

    // BUSCADOR
    private String ACTION_MOVE_EAST = "";
    private String ACTION_MOVE_NORTH = "";
    private String ACTION_MOVE_SOUTH = "";
    private String ACTION_MOVE_WEST = "";

    private String SENSOR_BUMPERS = "";
    private String SENSOR_ENERGY = "";
    private String SENSOR_POSITION = "";

    // SANTA
    private String ACTION_DELIVER = "";
    private String ACTION_VALIDATE = "";

    // RUDOLPH
    private String ACTION_NEXT_OBJECTIVE = "";

    private String SENSOR_GET_OBJECTIVE = "";

    // Estado del entorno
    private Pair<Integer, Integer> position;
    private Pair<Integer, Integer> target_pos;
    private int energy_left;

    // Representación del entorno
    private Map<Pair<Integer, Integer>, CellType> grid_map;   //Cambios con respecto a grid: hashmap con posicion y tipo de casilla

    protected EnviromentChristmasRescue() {
        super();

        this.position = new Pair<>();
        this.target_pos = new Pair<>();
        this.energy_left = -1;
        this.grid_map = new HashMap<>();
    }

    protected void resetEnvironment() {
        this.position.clear();
        this.target_pos.clear();
        this.energy_left = -1;
        grid_map.clear();
    }

    private CellType getCell(int row, int col) {
        return grid_map.getOrDefault(new Pair<>(row, col), CellType.UNKNOWN);
    }

    private void setCell(int row, int col, CellType type) {
        Pair<Integer, Integer> cellPosition = new Pair<>(row, col);
        if (type == CellType.UNKNOWN) {
            grid_map.remove(cellPosition);
        } else {
            grid_map.put(cellPosition, type);
        }
    }

    private Pair<Integer, Integer> getAgentMapPosition() {
        Integer row = position.getFirst();
        Integer col = position.getSecond();
        if (row == null || col == null || row < 0 || col < 0) {
            return null;
        }
        return new Pair<>(row, col);
    }

    private void updateGridMap() {
        Main.updateMap(grid_map, getAgentMapPosition());
        Main.updateInfo(this.toString());
    }

    // ---------------------------------------------
    // ------------  BUSCADOR SENSORES  ------------
    // ---------------------------------------------
    public Pair<Integer, Integer> getPos() {
        if (this.runID != -1) {

            ResponseLAB response = api.getSensor(this.runID, SENSOR_POSITION, super.agents.get(ROL_SEARCHER).agentID);

            if (response != null) {

                this.runStatus = response.runStatus;
                this.position.setFirst(Integer.valueOf(response.value.get("x")) + 1);
                this.position.setSecond(Integer.valueOf(response.value.get("y")) + 1);
                setCell(this.position.getFirst(), this.position.getSecond(), CellType.AGENT);

                updateGridMap();
            }
        } else {
            Main.printGUI("[CHRISTMAS RESCUE][ERROR] No se puede leer la posición: no hay una run iniciada.");
        }

        return this.position;
    }

    public Map<Direction, CellType> getBumpers() {
        Map<Direction, CellType> bumpers = new HashMap<>();

        if (this.runID != -1) {

            ResponseLAB response = api.getSensor(this.runID, SENSOR_BUMPERS, super.agents.get(ROL_SEARCHER).agentID);

            if (response != null) {

                this.runStatus = response.runStatus;
                boolean mapChanged = false;
                for (Map.Entry<String, String> value : response.value.entrySet()) {

                    int adjRow = position.getFirst();
                    int adjCol = position.getSecond();

                    Direction dir = Direction.valueOf(value.getKey().toUpperCase());

                    switch (dir) {
                        case NORTH:
                            adjRow -= 1;
                            break; // 0 = NORTH (Fila anterior)
                        case EAST:
                            adjCol += 1;
                            break; // 1 = EAST  (Columna siguiente)
                        case SOUTH:
                            adjRow += 1;
                            break; // 2 = SOUTH (Fila siguiente)
                        case WEST:
                            adjCol -= 1;
                            break; // 3 = WEST  (Columna anterior)
                        default:
                            Main.printGUI("[ERROR | GETBUMPERS]: Valor de bumper no coincide: " + dir);
                            return null;
                    }

                    if (isValidGridPos(adjRow, adjCol)) {
                        CellType type = CellType.FREE;
                        if (Boolean.valueOf(value.getValue())) {
                            type = CellType.WALL;
                        } else if (getCell(adjRow, adjCol) == CellType.GOAL) {
                            type = CellType.GOAL;
                        }

                        bumpers.put(dir, type);
                        setCell(adjRow, adjCol, type);
                        mapChanged = true;
                    }
                }

                if (mapChanged) {
                    Main.updateMap(grid_map, getAgentMapPosition());
                    Main.updateInfo(this.toString());
                }
            }
        } else {
            Main.printGUI("[CHRISTMAS RESCUE][ERROR] No se pueden leer los bumpers: no hay una run iniciada.");
        }

        return bumpers;
    }

    public int getEnergyLeft() {
        if (this.runID != -1) {

            ResponseLAB response = api.getSensor(this.runID, SENSOR_ENERGY, super.agents.get(ROL_SEARCHER).agentID);

            if (response != null) {

                this.runStatus = response.runStatus;

                if ("FINITE".equals(response.value.get("mode"))) {
                    this.energy_left = Integer.parseInt(response.value.get("remaining"));
                }
            } else {
                System.out.println("Algo salio mal. Response = null (Grid.getEnergyLeft)");
            }
        } else {
            Main.printGUI("[CHRISTMAS RESCUE][ERROR] No se puede leer la energía: no hay una run iniciada.");
        }

        return energy_left;
    }

    // ---------------------------------------------
    // ------------  BUSCADOR ACCIONES  ------------
    // ---------------------------------------------
    public void move(Direction dir) {

        if (this.runID != -1) {
            String action = "";
            switch (dir) {
                case NORTH:
                    action = ACTION_MOVE_NORTH;
                    break;
                case EAST:
                    action = ACTION_MOVE_EAST;
                    break;
                case SOUTH:
                    action = ACTION_MOVE_SOUTH;
                    break;
                case WEST:
                    action = ACTION_MOVE_WEST;
                    break;
                default:
                    Main.printGUI("[CHRISTMAS RESCUE][ERROR] Dirección de movimiento no válida: " + dir);
                    return;
            };

            ResponseLAB response = api.executeAction(this.runID, action, super.agents.get(ROL_SEARCHER).agentID);

            if (response != null) {
                this.runStatus = response.runStatus;
            }

            Integer oldRow = this.position.getFirst();
            Integer oldCol = this.position.getSecond();
            if (oldRow != null && oldCol != null && isValidGridPos(oldRow, oldCol)) {
                setCell(oldRow, oldCol, CellType.FREE);
            }

            getPos();

        } else {
            Main.printGUI("[CHRISTMAS RESCUE][ERROR] No se puede mover el agente: no hay una run iniciada.");
        }

    }

    // ---------------------------------------------
    // ----------------  RUDOLPH  ------------------
    // ---------------------------------------------
    // ACTIONS 
    public void getFirstObjective() {
        if (this.runID != -1) {

            ResponseLAB response = api.executeAction(runID, super.agents.get(ROL_RUDOLPH).agentID, ACTION_NEXT_OBJECTIVE, "FIRST");
            if (response != null) {
                this.runStatus = response.runStatus;
            }
        } else {
            Main.printGUI("[CHRISTMAS RESCUE][ERROR] No se pudo confirmar el primer objetivo: no hay una run iniciada.");
        }
    }

    public void confirmRescue(int objectiveId) {
        if (this.runID != -1) {
            ResponseLAB response = api.executeAction(runID, super.agents.get(ROL_RUDOLPH).agentID, ACTION_NEXT_OBJECTIVE, "CONFIRM", objectiveId);
            if (response != null) {
                this.runStatus = response.runStatus;
            }
        } else {
            Main.printGUI("[CHRISTMAS RESCUE][ERROR] No se pudo confirmar el rescate del reno: no hay una run iniciada.");
        }
    }

    // SENSOR
    public ChristmasObjective getCurrentObjective() {
        
        ChristmasObjective currentObjective = null;
        
        if (this.runID != -1) {

            ResponseLAB response = api.getSensor(runID, SENSOR_GET_OBJECTIVE, super.agents.get(ROL_RUDOLPH).agentID);
            if (response != null) {

                this.runStatus = response.runStatus;

                String kind = response.value.get("kind");
                Pair<Integer, Integer> objectivePos = new Pair<>(Integer.parseInt(response.value.get("x")) + 1, Integer.parseInt(response.value.get("y")) + 1);
                int id = Integer.parseInt(response.value.get("id"));
                
                currentObjective = new ChristmasObjective(kind, objectivePos, id);
            } else {
                System.out.println("[CHRISTMAS RESCUE][ERROR] Algo salio mal buscando el objetivo (RUDOLPH). Response = null ");
            }
        } else {
            Main.printGUI("[CHRISTMAS RESCUE][ERROR] No se puede leer el objetivo: no hay una run iniciada.");
        }

        return currentObjective;
    }
    
    // ---------------------------------------------
    // -----------------  SANTA  -------------------
    // ---------------------------------------------
    
    public void searcherValidation(){
        if (this.runID != -1) {
            ResponseLAB response = api.executeAction(runID, ACTION_VALIDATE,super.agents.get(ROL_SANTA).agentID);
            if (response != null) {
                this.runStatus = response.runStatus;
            }
            if(this.runStatus == RunStatus.FAILED){
                try{
                    closeRun();
                }
                catch (Exception e){
                    Main.printGUI("[CHRISTMAS RESCUE][ERROR] " + e.getMessage());
                }
            }
            
        } else {
            Main.printGUI("[CHRISTMAS RESCUE][ERROR] No se pudo validar candidato: no hay una run iniciada.");
        }
    }
    
    public void deliverValidation(){
        if (this.runID != -1) {
            ResponseLAB response = api.executeAction(runID, ACTION_DELIVER,super.agents.get(ROL_SANTA).agentID);
            if (response != null) {
                this.runStatus = response.runStatus;
            }
        } else {
            Main.printGUI("[CHRISTMAS RESCUE][ERROR] No se pudo validar entrega final: no hay una run iniciada.");
        }
    }
    
    // ---------------------------------------------
    // ---------------  GENERALES  -----------------
    // ---------------------------------------------

    private boolean isValidGridPos(int row, int col) {
        // Al ser un HashMap, no tiene tamaño máximoá
        return row >= 0 && col >= 0;
    }

    public String toString() {

        return "Challenge:" + this.challengeID + "\n" + "Posición Agente: [ " + this.position.getFirst() + " ][ " + this.position.getSecond() + " ]\n"
                + "Posición Objetivo : [ " + this.target_pos.getFirst() + " ][ " + this.target_pos.getSecond() + " ]\n"
                + "Energía: " + this.energy_left;
    }

    @Override
    public void startChallenge() {
        super.startChallenge();
        getActionsAndSensors();
    }

    protected void getActionsAndSensors() {
        for (String key : super.agents.keySet()) {
            if (key.equals(ROL_SEARCHER)) {
                for (String code : super.agents.get(key).actionCodes) {
                    if (code.contains("north")) {
                        ACTION_MOVE_NORTH = code;
                    } else if (code.contains("south")) {
                        ACTION_MOVE_SOUTH = code;
                    } else if (code.contains("east")) {
                        ACTION_MOVE_EAST = code;
                    } else if (code.contains("west")) {
                        ACTION_MOVE_WEST = code;
                    }
                }

                for (String code : super.agents.get(key).sensorCodes) {
                    if (code.contains("position")) {
                        SENSOR_POSITION = code;
                    } else if (code.contains("bumpers")) {
                        SENSOR_BUMPERS = code;
                    } else if (code.contains("energy")) {
                        SENSOR_ENERGY = code;
                    }
                }
            } else if (key.equals(ROL_RUDOLPH)) {
                for (String code : super.agents.get(key).actionCodes) {
                    if (code.contains("next-objective")) {
                        ACTION_NEXT_OBJECTIVE = code;
                    }
                }

                for (String code : super.agents.get(key).sensorCodes) {
                    if (code.contains("objective")) {
                        SENSOR_GET_OBJECTIVE = code;
                    }
                }
            } else if (key.equals(ROL_SANTA)) {
                for (String code : super.agents.get(key).actionCodes) {
                    if (code.contains("deliver")) {
                        ACTION_DELIVER = code;
                    } else if (code.contains("validate")) {
                        ACTION_VALIDATE = code;
                    }
                }

                for (String code : super.agents.get(key).sensorCodes) {
                    // santa no tiene sensores
                }
            }
        }
    }
}
