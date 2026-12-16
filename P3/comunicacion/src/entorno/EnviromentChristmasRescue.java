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
                updateRunStatus(response); // TIEMPO
            }
        } else {
            Main.printGUI(this.envName + "[ERROR] No se pudo confirmar el primer objetivo: no hay una run iniciada.");
        }
    }

    public RunStatus confirmRescue(int objectiveId) {

        if (this.runID != -1) {
            ResponseLAB response = api.executeAction(runID, super.agents.get(ROL_RUDOLPH).agentID, ACTION_NEXT_OBJECTIVE, "CONFIRM", objectiveId);
            if (response != null) {
                updateRunStatus(response); // TIEMPO

                if (this.runStatus != RunStatus.ACTIVE) {
                    try {
                        closeRun();
                    } catch (Exception e) {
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

                updateRunStatus(response); // TIEMPO

                String kind = response.value.get("kind");
                Pair<Integer, Integer> objectivePos = new Pair<>(Integer.parseInt(response.value.get("y")) + 1, Integer.parseInt(response.value.get("x")) + 1);
                int id = Integer.parseInt(response.value.get("id"));

                this.current_target = new ChristmasObjective(kind, objectivePos, id);
                this.current_target_pos = this.current_target.pos;

                this.setCell(objectivePos.getFirst(), objectivePos.getSecond(), CellType.GOAL);
            } else {
                this.current_target = null;
                this.current_target_pos = new Pair<>(-1, -1);
                Main.printGUI(this.envName + "[ERROR] Algo salio mal buscando el objetivo (RUDOLPH). Response = null ");
            }
        } else {
            this.current_target = null;
            this.current_target_pos = new Pair<>(-1, -1);
            Main.printGUI(this.envName + "[ERROR] No se puede leer el objetivo: no hay una run iniciada.");
        }

        return this.current_target;
    }

    @Override
    public Pair<Integer, Integer> getTargetPos() {

        if (isValidGridPos(this.current_target_pos.getFirst(), this.current_target_pos.getSecond())) {
            return this.current_target_pos;
        }

        return new Pair<>(-1, -1);
    }

    // ---------------------------------------------
    // -----------------  SANTA  -------------------
    // ---------------------------------------------
    public void searcherValidation() {

        if (this.runID != -1) {
            ResponseLAB response = api.executeAction(runID, ACTION_VALIDATE, super.agents.get(ROL_SANTA).agentID);
            if (response != null) {
                updateRunStatus(response); // TIEMPO
            }
            if (this.runStatus == RunStatus.FAILED) {
                try {
                    closeRun();
                } catch (Exception e) {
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
                updateRunStatus(response); // TIEMPO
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

        if (current_target == null) {
            return "Challenge:" + this.challengeID + "\nObjetivo actual: no disponible";
        }

        return "Challenge:" + this.challengeID + "\n" + "Posición Buscador: " + this.position.toString() + " \n"
                + "Objetivo actual : \n"
                + "\tTipo:" + current_target.kind + " \n"
                + "\tID:" + current_target.id + " \n"
                + "\tPosición:" + current_target.pos.toString() + " \n"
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
