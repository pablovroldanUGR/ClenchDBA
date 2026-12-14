package entorno;

import api.AgentResponse;
import api.ResponseLAB;
import common.Pair;
import common.CellType;
import common.Direction;
import java.util.HashMap;
import java.util.Map;

public class EnvironmentGrid extends Environment {
    protected String AGENT_ROLE_CODE = "PRINCIPAL";
    
    protected String envName = "";
    
    //Nombres de sensores
    protected String SENSOR_POSITION = "";
    protected String SENSOR_BUMPERS = "";
    private String SENSOR_TAGET_POS = "";
    protected String SENSOR_ENERGY = "";
    
    //Nombres de acciones
    protected String ACTION_MOVE_NORTH = "";
    protected String ACTION_MOVE_EAST = "";
    protected String ACTION_MOVE_WEST = "";
    protected String ACTION_MOVE_SOUTH = "";

    // Estado del entorno
    protected Pair<Integer, Integer> position;
    protected Pair<Integer, Integer> current_target_pos;
    protected int energy_left;

    // Representación del entorno
    protected Map<Pair<Integer, Integer>, CellType> grid_map = new HashMap<>();   //CAMBIO: AHORA ES UN HASHMAP

    protected EnvironmentGrid() {
        super();

        this.position = new Pair<>();
        this.current_target_pos = new Pair<>();
        this.energy_left = -1;
        
        this.envName = "[ENVGRID]";
    }

    protected void resetEnvironment() {
        this.position.clear();
        this.current_target_pos.clear();

        this.energy_left = -1;
        grid_map.clear();
    }

    protected CellType getCell(int row, int col) {
        return grid_map.getOrDefault(new Pair<>(row, col), CellType.UNKNOWN);
    }

    protected void setCell(int row, int col, CellType type) {
        Pair<Integer, Integer> cellPosition = new Pair<>(row, col);
        if (type == CellType.UNKNOWN) {
            grid_map.remove(cellPosition);
        } else {
            grid_map.put(cellPosition, type);
        }
    }

    protected void updateGridMap() {
        Main.updateMap(grid_map, this.position);
        Main.updateInfo(this.toString());
    }

    public Pair<Integer, Integer> getPos() {
        
        if (this.runID != -1) {

            ResponseLAB response = api.getSensor(this.runID, this.SENSOR_POSITION, super.agents.get(AGENT_ROLE_CODE).agentID);

            if (response != null) {

                this.runStatus = response.runStatus;
                this.position.setFirst(Integer.valueOf(response.value.get("y")) + 1);
                this.position.setSecond(Integer.valueOf(response.value.get("x")) + 1);
                
                this.setCell(this.position.getFirst(), this.position.getSecond(), CellType.AGENT);
                updateGridMap();
            }
        } else {
            Main.printGUI(this.envName + "[ERROR] No se puede leer la posición: no hay una run iniciada.");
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
                            Main.printGUI("[ERROR | GETBUMPERS]: Valor de bumper no coincide");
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
                    Main.updateMap(grid_map, this.position);
                    Main.updateInfo(this.toString());
                }
            }
        } else {
            Main.printGUI(this.envName + "[ERROR] No se pueden leer los bumpers: no hay una run iniciada.");
        }

        return bumpers;
    }

    public Pair<Integer, Integer> getTargetPos() {

        if (this.runID != -1) {

            ResponseLAB response = api.getSensor(this.runID, this.SENSOR_TAGET_POS);

            if (response != null) {

                this.runStatus = response.runStatus;
                this.current_target_pos.setFirst(Integer.valueOf(response.value.get("y")) + 1);
                this.current_target_pos.setSecond(Integer.valueOf(response.value.get("x")) + 1);

                if (!this.current_target_pos.equals(this.position)) {
                    this.setCell(this.current_target_pos.getFirst(), this.current_target_pos.getSecond(), CellType.GOAL);
                    updateGridMap();
                }
            }
        } else {
            Main.printGUI(this.envName + "[ERROR] No se puede leer el objetivo: no hay una run iniciada.");
        }

        return current_target_pos;
    }

    public int getEnergyLeft() {
        
        if (this.runID != -1) {

            ResponseLAB response = api.getSensor(this.runID, this.SENSOR_ENERGY, super.agents.get(AGENT_ROLE_CODE).agentID);

            if (response != null) {

                this.runStatus = response.runStatus;
                
                if(response.value.get("mode").equals("FINITE")){
                    this.energy_left = Integer.parseInt(response.value.get("remaining"));
                }
            } else {
                Main.printGUI("Algo salio mal. Response = null (Grid.getEnergyLeft)");
            }
        } else {
            Main.printGUI(this.envName + "[ERROR] No se puede leer la energía: no hay una run iniciada.");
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
                    Main.printGUI(this.envName + "[ERROR] Dirección de movimiento no válida: " + dir);
                    return;
            };

            ResponseLAB response = api.executeAction(this.runID, action, super.agents.get(AGENT_ROLE_CODE).agentID);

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
            Main.printGUI(this.envName + "[ERROR] No se puede mover el agente: no hay una run iniciada.");
        }

    }

    protected boolean isValidGridPos(int row, int col) {
        // Al ser un HashMap, no tiene tamaño máximoá
        return row >= 0 && col >= 0;
    }

    public String toString() {

        return "Challenge:" + this.challengeID + "\n" + "Posición Agente: [ " + this.position.getFirst() + " ][ " + this.position.getSecond() + " ]\n"
                + "Posición Objetivo : [ " + this.current_target_pos.getFirst() + " ][ " + this.current_target_pos.getSecond() + " ]\n"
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
