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

    // ---------------------------------------------
    // -------  EL BUSCADOR ESTA  HEREDADO  --------
    // ---------------------------------------------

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
            Main.printGUI(this.envName + "[ERROR] No se pudo confirmar el primer objetivo: no hay una run iniciada.");
        }
    }

    public RunStatus confirmRescue(int objectiveId) {
        
        if (this.runID != -1) {
            ResponseLAB response = api.executeAction(runID, super.agents.get(ROL_RUDOLPH).agentID, ACTION_NEXT_OBJECTIVE, "CONFIRM", objectiveId);
            if (response != null) {
                this.runStatus = response.runStatus;
                
                if(this.runStatus != RunStatus.ACTIVE){
                    try{
                        closeRun();
                    }
                    catch (Exception e){
                        Main.printGUI("[CHRISTMAS RESCUE][ERROR] " + e.getMessage());
                    }
                }
            }
        } else {
            Main.printGUI(this.envName + "[ERROR] No se pudo confirmar el rescate del reno: no hay una run iniciada.");
        }
        
        return this.runStatus;
    }

    // SENSOR
    public ChristmasObjective getCurrentObjective() {
        if (this.runID != -1) {

            ResponseLAB response = api.getSensor(runID, SENSOR_GET_OBJECTIVE, super.agents.get(ROL_RUDOLPH).agentID);
            if (response != null) {

                this.runStatus = response.runStatus;

                String kind = response.value.get("kind");
                Pair<Integer, Integer> objectivePos = new Pair<>(Integer.parseInt(response.value.get("y")) + 1, Integer.parseInt(response.value.get("x")) + 1);
                int id = Integer.parseInt(response.value.get("id"));

                this.current_target = new ChristmasObjective(kind, objectivePos, id);
                this.current_target_pos = this.current_target.pos;
                
                this.setCell(objectivePos.getFirst(), objectivePos.getSecond(), CellType.GOAL);
            } else {
                Main.printGUI(this.envName + "[ERROR] Algo salio mal buscando el objetivo (RUDOLPH). Response = null ");
            }
        } else {
            Main.printGUI(this.envName + "[ERROR] No se puede leer el objetivo: no hay una run iniciada.");
        }

        return this.current_target;
    }

    @Override
    public Pair<Integer, Integer> getTargetPos() {
        if (this.runID != -1) {

            this.getCurrentObjective();

            if (this.current_target == null || this.current_target.pos == null
                    || this.current_target.pos.getFirst() == null
                    || this.current_target.pos.getSecond() == null) {
                return null;
            }

        } else {
            Main.printGUI(this.envName + "[ERROR] No se puede leer el objetivo: no hay una run iniciada.");
            return null;
        }

        return this.current_target.pos;
    }

    // ---------------------------------------------
    // -----------------  SANTA  -------------------
    // ---------------------------------------------
    
    public void searcherValidation(){
        
        if (this.runID != -1) {
            ResponseLAB response = api.executeAction(runID, ACTION_VALIDATE, super.agents.get(ROL_SANTA).agentID);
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
            Main.printGUI(this.envName + "[ERROR] No se pudo validar candidato: no hay una run iniciada.");
        }
    }

    public void deliverValidation() {
        
        if (this.runID != -1) {
            ResponseLAB response = api.executeAction(runID, ACTION_DELIVER, super.agents.get(ROL_SANTA).agentID);
            if (response != null) {
                this.runStatus = response.runStatus;
            }
        } else {
            Main.printGUI(this.envName + "[ERROR] No se pudo validar entrega final: no hay una run iniciada.");
        }
    }

    // ---------------------------------------------
    // ---------------  GENERALES  -----------------
    // ---------------------------------------------
    @Override
    public String toString() {

        return "Challenge:" + this.challengeID + "\n" + "Posición Buscador: [ " + this.position.getFirst() + " ][ " + this.position.getSecond() + " ]\n"
                + "Objetivo actual : \n"
                + "Tipo:\t" + current_target.kind + " \n" 
                + "ID:\t" + current_target.id + " \n" 
                + "Posición:\t" + current_target.pos.toString() + " \n"
                + "Energía: " + this.energy_left;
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
