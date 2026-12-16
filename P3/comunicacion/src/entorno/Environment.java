package entorno;

import api.AgentResponse;
import common.RunStatus;
import api.ConexAPI;
import api.ResponseLAB;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public abstract class Environment {

    protected ConexAPI api;
    private static Environment instance;
    public RunStatus runStatus;
    protected int runID;
    protected int challengeID;
    private static final long STEP_RATE_INTERVAL_NANOS = 1_000_000_000L; // TIEMPO
    private long runStartedAtNanos; // TIEMPO
    private long lastStepRateAtNanos; // TIEMPO
    private long totalAppliedSteps; // TIEMPO
    private long appliedStepsInInterval; // TIEMPO
    private boolean runTimerStarted; // TIEMPO
    private boolean runDurationReported; // TIEMPO
    
    protected Map<String, AgentResponse> agents;

    protected Environment() {
        this.runStatus = RunStatus.UNINITALIZED;
        this.api = new ConexAPI();
        this.runID = -1;
        this.challengeID = -1;
        this.agents = new HashMap<>();
    }
    
    protected void resetEnvironment(){
    }

    public static Environment getInstance(String name) {
        if (instance == null) {
            
            if (name.equalsIgnoreCase("Thermo")) {
                instance = new EnvironmentThermo();
            } else if (name.equalsIgnoreCase("Grid")) {
                instance = new EnvironmentGrid();
            } 
            else if (name.equalsIgnoreCase("Rescue")){
                instance = new EnviromentChristmasRescue();
            }
            else {
                throw new IllegalArgumentException("Error al crear el entorno. Entorno no válido");
            }
        }

        return instance;
    }

    public void setChallenge(int challengeID) {
        this.challengeID = challengeID;
        
    }

    public void startChallenge() {
        
        if (this.challengeID != -1) {
            ResponseLAB responseInfo = api.startChallenge(this.challengeID);
            if(responseInfo != null && responseInfo.runId != -1){
                resetEnvironment();
                this.runID = responseInfo.runId;
                this.runStartedAtNanos = System.nanoTime(); // TIEMPO
                this.lastStepRateAtNanos = this.runStartedAtNanos; // TIEMPO
                this.totalAppliedSteps = 0; // TIEMPO
                this.appliedStepsInInterval = 0; // TIEMPO
                this.runTimerStarted = true; // TIEMPO
                this.runDurationReported = false; // TIEMPO
                updateRunStatus(responseInfo.runStatus); // TIEMPO
                this.agents = responseInfo.agents;
                Main.printGUI("[RUN][STARTED] Reto " + this.challengeID + " (run " + this.runID + ")");
            } else {
                Main.printGUI("[RUN][ERROR] No se pudo iniciar el reto " + this.challengeID + ".");
            }
        } else {
            Main.printGUI("[RUN][ERROR] Selecciona un reto antes de iniciarlo.");
        }
    }

    public RunStatus checkStatus() throws IOException, InterruptedException {
        
        if (this.runID == -1) {
            throw new IllegalStateException("No hay una run iniciada.");
        }

        ResponseLAB runInfo = api.getStatus(this.runID);

        if (runInfo == null || runInfo.runStatus == null) {
            throw new IOException("La respuesta no contiene un estado válido.");
        }

        if (runInfo.runId != -1 && runInfo.runId != this.runID) {
            throw new IOException("La API devolvió el estado de otra run.");
        }

        updateRunStatus(runInfo.runStatus); // TIEMPO
        
        
        if(this.runStatus == RunStatus.SUCCEEDED){
            Main.printGUI("[RUN][COMPLETED] Reto " + this.challengeID + " completado.");
        }
        
        return this.runStatus;
    }
    
    public RunStatus getStatus(){
        return this.runStatus;
    }
    
    public int getRunId(){
        return this.runID;
    }

    protected synchronized void updateRunStatus(ResponseLAB response) { // TIEMPO
        if (response == null) { // TIEMPO
            return;
        }

        if ("APPLIED".equals(response.actionStatus)) { // TIEMPO
            totalAppliedSteps++; // TIEMPO
            appliedStepsInInterval++; // TIEMPO
        }
        updateRunStatus(response.runStatus); // TIEMPO
    }

    protected synchronized void updateRunStatus(RunStatus status) { // TIEMPO
        this.runStatus = status; // TIEMPO

        if (!runTimerStarted || runDurationReported || status == null) { // TIEMPO
            return; // TIEMPO
        }

        boolean terminal = status != RunStatus.ACTIVE && status != RunStatus.UNINITALIZED; // TIEMPO
        reportStepRateIfDue(terminal); // TIEMPO
        if (!terminal) { // TIEMPO
            return; // TIEMPO
        }

        long elapsedNanos = System.nanoTime() - runStartedAtNanos; // TIEMPO
        double elapsedSeconds = elapsedNanos / 1_000_000_000.0; // TIEMPO
        double elapsedMinutes = elapsedSeconds / 60.0; // TIEMPO
        double averageStepsPerSecond = totalAppliedSteps / elapsedSeconds; // TIEMPO
        Main.printGUI(String.format(java.util.Locale.ROOT, // TIEMPO
                "[RUN][TIME] Reto %d (run %d) terminó con estado %s. Duración: %.3f s (%.3f min); pasos: %d; media: %.2f pasos/s.", // TIEMPO
                challengeID, runID, status, elapsedSeconds, elapsedMinutes, totalAppliedSteps, averageStepsPerSecond)); // TIEMPO
        runDurationReported = true; // TIEMPO
    }

    private synchronized void reportStepRateIfDue(boolean force) { // TIEMPO
        long now = System.nanoTime(); // TIEMPO
        long intervalNanos = now - lastStepRateAtNanos; // TIEMPO
        if (!force && intervalNanos < STEP_RATE_INTERVAL_NANOS) { // TIEMPO
            return; // TIEMPO
        }

        double intervalSeconds = intervalNanos / 1_000_000_000.0; // TIEMPO
        if (intervalSeconds <= 0) { // TIEMPO
            return; // TIEMPO
        }

        double stepsPerSecond = appliedStepsInInterval / intervalSeconds; // TIEMPO
        Main.printGUI(String.format(java.util.Locale.ROOT, // TIEMPO
                "[RUN][RATE] Reto %d (run %d): %.2f pasos/s.", challengeID, runID, stepsPerSecond)); // TIEMPO
        appliedStepsInInterval = 0; // TIEMPO
        lastStepRateAtNanos = now; // TIEMPO
    }

    public RunStatus closeRun() throws IOException, InterruptedException {
        
        if (this.runID == -1) {
            Main.printGUI("[RUN][ERROR] No hay una run iniciada.");
            throw new IllegalStateException("No hay una run iniciada.");
        }
        
        ResponseLAB responseInfo = api.closeChallenge(this.runID);
        
        if (responseInfo == null || responseInfo.runStatus == null) {
            throw new IOException("La respuesta de cierre no contiene un estado válido.");
        }

        updateRunStatus(responseInfo.runStatus); // TIEMPO
        Main.printGUI("[RUN][CLOSED] Run " + this.runID + " cerrada con estado " + this.runStatus + ".");

        return this.runStatus;
    }
    
    protected abstract void getActionsAndSensors();
}
