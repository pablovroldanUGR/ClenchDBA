package entorno;

import api.AgentResponse;
import api.ResponseLAB;
import common.Pair;
import common.CellType;
import common.Direction;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public class EnvironmentGrid extends Environment {
    private String AGENT_ROLE_CODE = "PRINCIPAL";
    
    //Nombres de sensores
    private String SENSOR_POSITION = "";
    private String SENSOR_BUMPERS = "";
    private String SENSOR_TAGET_POS = "";
    private String SENSOR_ENERGY = "";
    
    //Nombres de acciones
    private String ACTION_MOVE_NORTH = "";
    private String ACTION_MOVE_EAST = "";
    private String ACTION_MOVE_WEST = "";
    private String ACTION_MOVE_SOUTH = "";

    // Estado del entorno
    private Pair<Integer, Integer> position;
    private ArrayList<CellType> directions_status; // 0 = north, 1 = east, 2 = south, 3 = west
    private Pair<Integer, Integer> target_pos;
    private int energy_left;

    // Representación del entorno
    private Map<Pair<Integer, Integer>, CellType> grid_map = new HashMap<>();   //CAMBIO: AHORA ES UN HASHMAP

    protected EnvironmentGrid() {
        super();

        this.position = new Pair<>();
        this.directions_status = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            this.directions_status.add(CellType.UNKNOWN);
        }
        this.target_pos = new Pair<>();
        this.energy_left = -1;
    }

    protected void resetEnvironment() {
        this.position.clear();
        this.target_pos.clear();

        for (int i = 0; i < 4; i++) {
            this.directions_status.set(i, CellType.UNKNOWN);
        }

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

    public Pair<Integer, Integer> getPos() {
        if (this.runID != -1) {

            ResponseLAB response = api.getSensor(this.runID, this.SENSOR_POSITION);

            if (response != null) {

                this.runStatus = response.runStatus;
                this.position.setFirst(Integer.valueOf(response.value.get(1).getSecond()) + 1);
                this.position.setSecond(Integer.valueOf(response.value.get(0).getSecond()) + 1);
                
                this.setCell(this.position.getFirst(), this.position.getSecond(), CellType.AGENT);
                updateGridMap();
            }
        } else {
            Main.printGUI("[GRID][ERROR] No se puede leer la posición: no hay una run iniciada.");
        }

        return this.position;
    }

    public Map<Direction, CellType> getBumpers() {
        Map<Direction, CellType> bumpers = new HashMap<>();
        
        if (this.runID != -1) {

            ResponseLAB response = api.getSensor(this.runID, SENSOR_BUMPERS, super.agents.get(AGENT_ROLE_CODE).agentID);

            if (response != null) {
                
                this.runStatus = response.runStatus;
                boolean mapChanged = false;
                for (Pair<String, String> value : response.value) {

                    int adjRow = position.getFirst();
                    int adjCol = position.getSecond();

                    Direction dir = Direction.valueOf(value.getFirst().toUpperCase());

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
                            Main.printGUI("[ERROR | GETBUMPERS]: Valor de bumper no coincide");
                            return null;
                    }

                    if (isValidGridPos(adjRow, adjCol)) {
                        CellType type = CellType.FREE;
                        if (Boolean.valueOf(value.getSecond())) {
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

    public Pair<Integer, Integer> getTargetPos() {

        if (this.runID != -1) {

            ResponseLAB response = api.getSensor(this.runID, this.SENSOR_TAGET_POS);

            if (response != null) {

                this.runStatus = response.runStatus;
                this.target_pos.setFirst(Integer.valueOf(response.value.get(1).getSecond()) + 1);
                this.target_pos.setSecond(Integer.valueOf(response.value.get(0).getSecond()) + 1);

                if (!this.target_pos.equals(this.position)) {
                    this.setCell(this.target_pos.getFirst(), this.target_pos.getSecond(), CellType.GOAL);
                    updateGridMap();
                }
            }
        } else {
            Main.printGUI("[GRID][ERROR] No se puede leer el objetivo: no hay una run iniciada.");
        }

        return target_pos;
    }

    public int getEnergyLeft() {
        if (this.runID != -1) {

            ResponseLAB response = api.getSensor(this.runID, this.SENSOR_ENERGY);

            if (response != null) {

                this.runStatus = response.runStatus;
                
                if(response.value.get(0).getSecond().toString().equals("FINITE")){
                    this.energy_left = Integer.valueOf(response.value.get(1).getSecond());
                }
            } else {
                System.out.println("Algo salio mal. Response = null (Grid.getEnergyLeft)");
            }
        } else {
            Main.printGUI("[GRID][ERROR] No se puede leer la energía: no hay una run iniciada.");
        }

        return energy_left;
    }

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
                    Main.printGUI("[GRID][ERROR] Dirección de movimiento no válida: " + dir);
                    return;
            };

            ResponseLAB response = api.executeAction(this.runID, action);

            if (response != null) {
                this.runStatus = response.runStatus;
                /*Main.printGUI("[GRID][ACTION] El agente realiza acción " + dir
                        + " — " + response.actionStatus
                        + (response.reasonCodeAction == null || response.reasonCodeAction.isBlank()
                                ? ""
                                : " (" + response.reasonCodeAction + ")"));*/
            }

            Integer oldRow = this.position.getFirst();
            Integer oldCol = this.position.getSecond();
            if (oldRow != null && oldCol != null && isValidGridPos(oldRow, oldCol)) {
                setCell(oldRow, oldCol, CellType.FREE);
            }

            getPos();

        } else {
            Main.printGUI("[GRID][ERROR] No se puede mover el agente: no hay una run iniciada.");
        }

    }

    public Pair<Integer, Integer> getPosGrid(Pair<Integer, Integer> pos) {

        if (pos == null || pos.getFirst() == null || pos.getSecond() == null
                || !isValidGridPos(pos.getFirst(), pos.getSecond())) {

            return null;
        }

        return new Pair<>(pos.getFirst(), pos.getSecond());
    }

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
    
    protected void getActionsAndSensors(){
        AgentResponse agentGrid = agents.get(AGENT_ROLE_CODE);
        
        String currentAction = "";
        for(int i = 0; i < agentGrid.actionCodes.size(); i++){
            currentAction = agentGrid.actionCodes.get(i);
            
            if(currentAction.contains("north")){
                ACTION_MOVE_NORTH = currentAction;
            }
            else if(currentAction.contains("south")){
                ACTION_MOVE_SOUTH = currentAction;
            }
            else if(currentAction.contains("east")){
                ACTION_MOVE_EAST = currentAction;
            }
            else if(currentAction.contains("west")){
                ACTION_MOVE_WEST = currentAction;
            }
        }
        
        String currentSensor = "";
        for(int i = 0; i < agentGrid.sensorCodes.size(); i++){
            currentSensor = agentGrid.sensorCodes.get(i);
            
            if(currentSensor.contains("position")){
                SENSOR_POSITION = currentSensor;
            }
            else if(currentSensor.contains("bumpers")){
                SENSOR_BUMPERS = currentSensor;
            }
            else if(currentSensor.contains("target")){
                SENSOR_TAGET_POS = currentSensor;
            }
            else if(currentSensor.contains("energy")){
                SENSOR_ENERGY = currentSensor;
            }
        }
    }
}
