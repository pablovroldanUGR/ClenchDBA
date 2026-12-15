package entorno;

import api.AgentResponse;
import api.ResponseLAB;
import common.Pair;
import common.CellType;
import common.Direction;
import common.StepCounter;
import common.RunStatus;
import java.io.IOException;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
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
    protected String energyMode;
    private final StepCounter stepCounter = new StepCounter();
    private static final int SYNC_STEPS = 100;
    private static final long SYNC_NANOS = 10_000_000_000L;
    private static final long STATUS_NANOS = 1_000_000_000L;
    private boolean positionValid;
    private boolean energyValid;
    private boolean targetValid;
    private int positionSteps;
    private int energySteps;
    private long positionSyncedAt;
    private long energySyncedAt;
    private long lastControlAt;
    // El servidor numera desde cero; -1 indica que todavía no se ha procesado ninguno.
    private int lastMovementActionId = -1;


    // Representación del entorno
    protected Map<Pair<Integer, Integer>, CellType> grid_map = new HashMap<>();   //CAMBIO: AHORA ES UN HASHMAP

    protected EnvironmentGrid() {
        super();

        this.position = new Pair<>();
        this.current_target_pos = new Pair<>();
        this.energy_left = -1;
        
        this.envName = "[ENVGRID]";
    }

    protected synchronized void resetEnvironment() {
        this.position.clear();
        this.current_target_pos.clear();

        this.energy_left = -1;
        this.energyMode = null;
        stepCounter.reset();
        invalidateReadings();
        positionSteps = 0;
        energySteps = 0;
        lastControlAt = 0;
        lastMovementActionId = -1;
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

    public void reportProgress() {
        if (position.getFirst() != null && position.getSecond() != null) {
            Main.updateInfo(this.toString());
        }
    }

    protected synchronized void invalidateReadings() {
        positionValid = false;
        energyValid = false;
        targetValid = false;
        grid_map.clear();
    }

    protected boolean acceptControl(ResponseLAB response) {
        if (response == null || response.runStatus == null
                || (response.runId != -1 && response.runId != runID)) {
            lastControlAt = 0;
            return false;
        }
        runStatus = response.runStatus;
        lastControlAt = System.nanoTime();
        return true;
    }

    @Override
    public synchronized RunStatus checkStatus() throws IOException, InterruptedException {
        if (lastControlAt != 0 && System.nanoTime() - lastControlAt < STATUS_NANOS) {
            return runStatus;
        }
        try {
            RunStatus status = super.checkStatus();
            lastControlAt = System.nanoTime();
            return status;
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw abortRun("No se pudo confirmar el estado: " + e.getMessage());
        }
    }

    @Override
    public synchronized RunStatus closeRun() throws IOException, InterruptedException {
        try {
            return super.closeRun();
        } finally {
            invalidateReadings();
            lastControlAt = 0;
        }
    }

    protected IllegalStateException abortRun(String message) {
        invalidateReadings();
        if (runStatus == RunStatus.ACTIVE) {
            try {
                closeRun();
            } catch (IOException | InterruptedException e) {
                // Detener el bot; no afirmar un estado remoto que no se ha confirmado.
                runStatus = RunStatus.UNINITALIZED;
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                Main.printConsole(envName + "[ERROR] No se pudo confirmar el cierre: " + e.getMessage());
            }
        }
        return new IllegalStateException(message);
    }

    protected ResponseLAB readSensor(String sensor, int... agentId) {
        ResponseLAB response = api.getSensor(runID, sensor, agentId);
        if (acceptControl(response) && !response.value.isEmpty()) {
            return response;
        }
        invalidateReadings();
        try {
            super.checkStatus();
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw abortRun("No se pudo recuperar el sensor " + sensor);
        }
        if (runStatus != RunStatus.ACTIVE) {
            throw abortRun("La partida ha terminado: " + runStatus);
        }
        // Las lecturas no modifican el mundo; se permite un único reintento.
        response = api.getSensor(runID, sensor, agentId);
        if (!acceptControl(response) || response.value.isEmpty()) {
            throw abortRun("No se pudo leer el sensor " + sensor);
        }
        return response;
    }

    protected int sensorInt(ResponseLAB response, String key) {
        try {
            return Integer.parseInt(response.value.get(key));
        } catch (NumberFormatException e) {
            throw abortRun("Valor no válido en el sensor: " + key);
        }
    }

    private boolean syncDue(int steps, long syncedAt) {
        return steps >= SYNC_STEPS || System.nanoTime() - syncedAt >= SYNC_NANOS;
    }

    public synchronized Pair<Integer, Integer> getPos() {
        if (!positionValid || syncDue(positionSteps, positionSyncedAt)) {
            ResponseLAB response = readSensor(SENSOR_POSITION, agents.get(AGENT_ROLE_CODE).agentID);
            int row = sensorInt(response, "y") + 1;
            int col = sensorInt(response, "x") + 1;
            if (positionValid && (!position.getFirst().equals(row) || !position.getSecond().equals(col))) {
                // Una discrepancia obliga a volver a medir el saldo y los obstáculos.
                invalidateReadings();
            }
            position.setFirst(row);
            position.setSecond(col);
            positionValid = true;
            positionSteps = 0;
            positionSyncedAt = System.nanoTime();
            setCell(row, col, CellType.AGENT);
        }
        return position;
    }

    private Pair<Integer, Integer> adjacent(Direction dir) {
        int row = position.getFirst();
        int col = position.getSecond();
        switch (dir) {
            case NORTH: row--; break;
            case SOUTH: row++; break;
            case EAST: col++; break;
            case WEST: col--; break;
        }
        return new Pair<>(row, col);
    }

    public synchronized Map<Direction, CellType> getBumpers() {
        Map<Direction, CellType> bumpers = new EnumMap<>(Direction.class);
        boolean complete = true;
        for (Direction dir : Direction.values()) {
            Pair<Integer, Integer> cell = adjacent(dir);
            CellType type = getCell(cell.getFirst(), cell.getSecond());
            if (type == CellType.UNKNOWN) {
                complete = false;
                break;
            }
            bumpers.put(dir, type == CellType.AGENT ? CellType.FREE : type);
        }
        if (complete) {
            return bumpers;
        }
        bumpers.clear();
        ResponseLAB response = readSensor(SENSOR_BUMPERS, agents.get(AGENT_ROLE_CODE).agentID);
        for (Direction dir : Direction.values()) {
            String value = response.value.get(dir.name().toLowerCase(Locale.ROOT));
            if (!"true".equalsIgnoreCase(value) && !"false".equalsIgnoreCase(value)) {
                throw abortRun("Lectura de obstáculos incompleta: " + dir);
            }
            Pair<Integer, Integer> cell = adjacent(dir);
            CellType type = Boolean.parseBoolean(value) ? CellType.WALL
                    : getCell(cell.getFirst(), cell.getSecond()) == CellType.GOAL ? CellType.GOAL : CellType.FREE;
            bumpers.put(dir, type);
            setCell(cell.getFirst(), cell.getSecond(), type);
        }
        return bumpers;
    }

    public synchronized Pair<Integer, Integer> getTargetPos() {
        if (!targetValid) {
            ResponseLAB response = readSensor(SENSOR_TAGET_POS);
            current_target_pos.setFirst(sensorInt(response, "y") + 1);
            current_target_pos.setSecond(sensorInt(response, "x") + 1);
            targetValid = true;
            setCell(current_target_pos.getFirst(), current_target_pos.getSecond(), CellType.GOAL);
        }
        return current_target_pos;
    }

    public synchronized int getEnergyLeft() {
        if (SENSOR_ENERGY.isEmpty()) {
            energyMode = "UNAVAILABLE";
        } else if (runStatus == RunStatus.ACTIVE
                && (!energyValid || ("FINITE".equals(energyMode) && syncDue(energySteps, energySyncedAt)))) {
            ResponseLAB response = readSensor(SENSOR_ENERGY, agents.get(AGENT_ROLE_CODE).agentID);
            energyMode = response.value.get("mode");
            if ("FINITE".equals(energyMode)) {
                energy_left = sensorInt(response, "remaining");
            } else if (!"UNLIMITED".equals(energyMode)) {
                throw abortRun("Modo de energía no válido: " + energyMode);
            }
            energyValid = true;
            energySteps = 0;
            energySyncedAt = System.nanoTime();
        }
        reportProgress();
        return energy_left;
    }

    private ResponseLAB resolveMovement(String action, ResponseLAB initial) {
        ResponseLAB result = initial;
        if (acceptControl(result) && result.actionId > lastMovementActionId
                && ("APPLIED".equals(result.actionStatus) || "REJECTED".equals(result.actionStatus))) {
            return result;
        }
        // Una respuesta perdida nunca autoriza a repetir el movimiento.
        invalidateReadings();
        for (int attempt = 0; attempt < 4; attempt++) {
            result = result != null && result.actionId > lastMovementActionId
                    ? api.getActionResult(runID, agents.get(AGENT_ROLE_CODE).agentID, result.actionId)
                    : api.getLastActionResult(runID, agents.get(AGENT_ROLE_CODE).agentID);
            if (acceptControl(result) && result.actionId > lastMovementActionId
                    && action.equals(result.inputActionCode)) {
                if ("APPLIED".equals(result.actionStatus) || "REJECTED".equals(result.actionStatus)) {
                    return result;
                }
            }
            if (attempt < 3) {
                try {
                    Thread.sleep(50);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw abortRun("Interrumpida la recuperación del movimiento.");
                }
            }
        }
        throw abortRun("No se pudo confirmar el movimiento; no se ha repetido la acción.");
    }

    public synchronized void move(Direction dir) {
        if (runStatus != RunStatus.ACTIVE) {
            return;
        }
        String action;
        switch (dir) {
            case NORTH: action = ACTION_MOVE_NORTH; break;
            case EAST: action = ACTION_MOVE_EAST; break;
            case WEST: action = ACTION_MOVE_WEST; break;
            case SOUTH: action = ACTION_MOVE_SOUTH; break;
            default: throw new IllegalArgumentException("Dirección de movimiento no válida: " + dir);
        }
        getPos();
        int oldRow = position.getFirst();
        int oldCol = position.getSecond();
        Pair<Integer, Integer> destination = adjacent(dir);
        stepCounter.start();
        ResponseLAB response = resolveMovement(action,
                api.executeAction(runID, action, agents.get(AGENT_ROLE_CODE).agentID));
        lastMovementActionId = response.actionId;
        if ("APPLIED".equals(response.actionStatus)
                && (runStatus == RunStatus.ACTIVE || runStatus == RunStatus.SUCCEEDED)) {
            setCell(oldRow, oldCol, CellType.FREE);
            // Mantener el objeto: BHGrid conserva una referencia a esta posición.
            position.setFirst(destination.getFirst());
            position.setSecond(destination.getSecond());
            if (positionValid) {
                positionSteps++;
            }
            setCell(position.getFirst(), position.getSecond(), CellType.AGENT);
            if (energyValid && "FINITE".equals(energyMode)) {
                energy_left = Math.max(0, energy_left - 1);
                energySteps++;
            }
            stepCounter.recordStep();
        } else {
            invalidateReadings();
            if (runStatus != RunStatus.ACTIVE) {
                energy_left = -1;
            }
        }
        if (!positionValid && runStatus == RunStatus.ACTIVE) {
            getPos();
        }
    }

    protected boolean isValidGridPos(int row, int col) {
        // Al ser un HashMap, no tiene tamaño máximoá
        return row >= 0 && col >= 0;
    }

    protected String energyDescription() {
        if ("UNAVAILABLE".equals(energyMode)) {
            return "No disponible";
        }
        if ("UNLIMITED".equals(energyMode)) {
            return "Ilimitada";
        }
        return energy_left >= 0 ? Integer.toString(energy_left) : "Pendiente";
    }

    protected String positionDescription(Pair<Integer, Integer> pos) {
        return pos != null && pos.getFirst() != null && pos.getSecond() != null
                && pos.getFirst() >= 0 && pos.getSecond() >= 0 ? pos.toString() : "Pendiente";
    }

    protected String movementDescription() {
        return " | Pasos: " + stepCounter.getSteps()
                + " | Pasos/s: " + String.format(Locale.ROOT, "%.2f", stepCounter.getStepsPerSecond());
    }

    @Override
    public String toString() {
        return "[BOT] Challenge: " + challengeID
                + " | Posición (fila, columna): " + positionDescription(position)
                + " | Siguiente objetivo: " + positionDescription(current_target_pos)
                + " | Tipo: GRID"
                + " | Energía restante: " + energyDescription()
                + movementDescription();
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
