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
    public volatile RunStatus runStatus;
    protected int runID;
    protected int challengeID;
    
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
                this.runStatus = responseInfo.runStatus;
                this.agents = responseInfo.agents;
                Main.printConsole("[RUN][STARTED] Reto " + this.challengeID + " (run " + this.runID + ")");
            } else {
                Main.printConsole("[RUN][ERROR] No se pudo iniciar el reto " + this.challengeID + ".");
            }
        } else {
            Main.printConsole("[RUN][ERROR] Selecciona un reto antes de iniciarlo.");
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

        this.runStatus = runInfo.runStatus;
        
        
        if(this.runStatus == RunStatus.SUCCEEDED){
            Main.printConsole("[RUN][COMPLETED] Reto " + this.challengeID + " completado.");
        }
        
        return this.runStatus;
    }
    
    public RunStatus getStatus(){
        return this.runStatus;
    }
    
    public int getRunId(){
        return this.runID;
    }

    public RunStatus closeRun() throws IOException, InterruptedException {
        
        if (this.runID == -1) {
            Main.printConsole("[RUN][ERROR] No hay una run iniciada.");
            throw new IllegalStateException("No hay una run iniciada.");
        }
        
        ResponseLAB responseInfo = api.closeChallenge(this.runID);
        
        if (responseInfo == null || responseInfo.runStatus == null) {
            throw new IOException("La respuesta de cierre no contiene un estado válido.");
        }

        this.runStatus = responseInfo.runStatus;
        Main.printConsole("[RUN][CLOSED] Run " + this.runID + " cerrada con estado " + this.runStatus + ".");

        return this.runStatus;
    }
    
    protected abstract void getActionsAndSensors();
}
