package entorno;

import api.ResponseLAB;
import common.CellType;
import common.Pair;
import common.ChristmasObjective;
import common.RunStatus;

public class EnviromentChristmasRescue extends EnvironmentGrid {

    // NOMBRE DE ROLES
    private String ROL_SANTA = "SANTA";
    private String ROL_RUDOLPH = "RUDOLPH";

    // SANTA
    private String ACTION_DELIVER = "";
    private String ACTION_VALIDATE = "";

    // RUDOLPH
    private String ACTION_NEXT_OBJECTIVE = ""; // Accion Rudolph

    private String SENSOR_GET_OBJECTIVE = ""; // Sensor Rudolph

    private ChristmasObjective current_target;
    private boolean objectiveValid;

    protected EnviromentChristmasRescue() {
        super();

        this.envName = this.envName + "[CHRISTMAS-RESCUE]";

        this.current_target = new ChristmasObjective();
    }

    @Override
    protected void resetEnvironment() {
        super.resetEnvironment();
        this.current_target = new ChristmasObjective();
    }

    @Override
    protected synchronized void invalidateReadings() {
        super.invalidateReadings();
        objectiveValid = false;
    }

    private void acceptMissionAction(ResponseLAB response) {
        if (!acceptControl(response)) {
            throw abortRun("No se pudo confirmar la acción de misión; no se ha repetido.");
        }
        if (runStatus == RunStatus.ACTIVE && !"APPLIED".equals(response.actionStatus)) {
            throw abortRun("La acción de misión no se ha aplicado: " + response.actionStatus);
        }
    }

    // ---------------------------------------------
    // -------  EL BUSCADOR ESTA  HEREDADO  --------
    // ---------------------------------------------

    // ---------------------------------------------
    // ----------------  RUDOLPH  ------------------
    // ---------------------------------------------
    // ACTIONS 
    public synchronized void getFirstObjective() {
        
        if (this.runID != -1) {

            objectiveValid = false;
            ResponseLAB response = api.executeAction(runID, super.agents.get(ROL_RUDOLPH).agentID, ACTION_NEXT_OBJECTIVE, "FIRST");
            acceptMissionAction(response);
        } else {
            Main.printConsole(this.envName + "[ERROR] No se pudo confirmar el primer objetivo: no hay una run iniciada.");
        }
    }

    public synchronized RunStatus confirmRescue(int objectiveId) {
        
        if (this.runID != -1) {
            objectiveValid = false;
            ResponseLAB response = api.executeAction(runID, super.agents.get(ROL_RUDOLPH).agentID, ACTION_NEXT_OBJECTIVE, "CONFIRM", objectiveId);
            acceptMissionAction(response);
            if (response != null) {
                
                if(this.runStatus != RunStatus.ACTIVE){
                    try{
                        closeRun();
                    }
                    catch (Exception e){
                        Main.printConsole("[CHRISTMAS RESCUE][ERROR] " + e.getMessage());
                    }
                }
            }
        } else {
            Main.printConsole(this.envName + "[ERROR] No se pudo confirmar el rescate del reno: no hay una run iniciada.");
        }
        
        return this.runStatus;
    }

    // SENSOR
    public synchronized ChristmasObjective getCurrentObjective() {
        if (!objectiveValid) {
            ResponseLAB response = readSensor(SENSOR_GET_OBJECTIVE, agents.get(ROL_RUDOLPH).agentID);
            String kind = response.value.get("kind");
            if (!"REINDEER".equals(kind) && !"CABIN".equals(kind)) {
                throw abortRun("No hay un objetivo de misión válido: " + kind);
            }
            Pair<Integer, Integer> objectivePos = new Pair<>(sensorInt(response, "y") + 1,
                    sensorInt(response, "x") + 1);
            current_target = new ChristmasObjective(kind, objectivePos, sensorInt(response, "id"));
            current_target_pos = current_target.pos;
            objectiveValid = true;
            setCell(objectivePos.getFirst(), objectivePos.getSecond(), CellType.GOAL);
            reportProgress();
        }
        return current_target;
    }

    @Override
    public synchronized Pair<Integer, Integer> getTargetPos() {
        if (this.runID != -1) {

            this.getCurrentObjective();

            if (this.current_target == null || this.current_target.pos == null
                    || this.current_target.pos.getFirst() == null
                    || this.current_target.pos.getSecond() == null) {
                return null;
            }

        } else {
            Main.printConsole(this.envName + "[ERROR] No se puede leer el objetivo: no hay una run iniciada.");
            return null;
        }

        return this.current_target.pos;
    }

    // ---------------------------------------------
    // -----------------  SANTA  -------------------
    // ---------------------------------------------
    
    public synchronized void searcherValidation(){
        
        if (this.runID != -1) {
            ResponseLAB response = api.executeAction(runID, ACTION_VALIDATE, super.agents.get(ROL_SANTA).agentID);
            acceptMissionAction(response);
            if(this.runStatus == RunStatus.FAILED){
                try{
                    closeRun();
                }
                catch (Exception e){
                    Main.printConsole("[CHRISTMAS RESCUE][ERROR] " + e.getMessage());
                }
            }
            
        } else {
            Main.printConsole(this.envName + "[ERROR] No se pudo validar candidato: no hay una run iniciada.");
        }
    }

    public synchronized void deliverValidation() {
        
        if (this.runID != -1) {
            ResponseLAB response = api.executeAction(runID, ACTION_DELIVER, super.agents.get(ROL_SANTA).agentID);
            acceptMissionAction(response);
        } else {
            Main.printConsole(this.envName + "[ERROR] No se pudo validar entrega final: no hay una run iniciada.");
        }
    }

    // ---------------------------------------------
    // ---------------  GENERALES  -----------------
    // ---------------------------------------------
    @Override
    public String toString() {

        return "[BOT] Challenge: " + challengeID
                + " | Posición (fila, columna): " + positionDescription(position)
                + " | Siguiente objetivo: #" + current_target.id + " " + positionDescription(current_target.pos)
                + " | Tipo: " + current_target.kind
                + " | Energía restante: " + energyDescription()
                + movementDescription();
    }

    @Override
    public void startChallenge() {
        super.startChallenge();
    }

    @Override
    protected void getActionsAndSensors() {
        super.getActionsAndSensors();
        
        for (String key : super.agents.keySet()) {
            if (key.equals(ROL_RUDOLPH)) {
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
