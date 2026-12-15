package entorno;

import api.AgentResponse;
import api.ResponseLAB;
import common.Pair;

public class EnvironmentThermo extends Environment{
    private String AGENT_ROLE_CODE = "PRINCIPAL";
    
    private String SENSOR_TEMP = "";
    private String SENSOR_LIMITS = "";
    private String SENSOR_TARGET = "";
    private String ACTION_ON = "";
    private String ACTION_OFF = "";
    
    private double temperature;
    private Pair<Double, Double> limits;   //limits[0]=limit.low, limits[1]=limit.up
    private double target;
    
    protected EnvironmentThermo(){
        super();
        
        this.temperature = Double.NaN;
        this.target = Double.NaN;
        this.limits = new Pair<>();
    }
    
    private void getLimits(){
        if(this.runID != -1){
            ResponseLAB response = api.getSensor(this.runID, this.SENSOR_LIMITS);
            
            if(response != null){
                this.runStatus = response.runStatus;
                this.limits.setFirst(Double.valueOf(response.value.get("lower")));
                this.limits.setSecond(Double.valueOf(response.value.get("upper")));
            }
        }
        else{
            Main.printConsole("[THERMO][ERROR] No se pueden leer los límites: falta una run activa.");
        }
    }
    
    public double getMinimumLimit(){
        this.getLimits();
        return this.limits.getFirst();
    }
    
    public double getMaximumLimit(){
        this.getLimits();
        return this.limits.getSecond();
    }
    
    public double getTemperature(){
        if(this.runID != -1){
            ResponseLAB response = api.getSensor(this.runID, this.SENSOR_TEMP);

            if(response != null){
                this.runStatus = response.runStatus;
                this.temperature = Double.valueOf(response.value.get("celsius"));
            }
        }
        else{
            Main.printConsole("[THERMO][ERROR] No se puede leer la temperatura: falta una run activa.");
        }
        
        return this.temperature;
    }
    
    public double getTargetTemperature(){
        if(this.runID != -1){
            ResponseLAB response = api.getSensor(this.runID, this.SENSOR_TARGET);
            
            if(response != null){
                this.runStatus = response.runStatus;
                this.target = Double.valueOf(response.value.get("celsius"));
                Main.updateInfo("[BOT] Challenge: " + challengeID
                        + " | Temperatura actual: " + temperature + " °C"
                        + " | Siguiente objetivo: " + target + " °C"
                        + " | Tipo: TEMPERATURA | Energía restante: No aplica");
            }
        }
        else{
            Main.printConsole("[THERMO][ERROR] No se puede leer la temperatura objetivo: falta una run activa.");
        }
        
        return this.target;
    }
    
    public void activateRefrigeration(){
        if(this.runID != -1){
            ResponseLAB response = api.executeAction(this.runID, this.ACTION_ON);
            
            if(response != null){
                this.runStatus = response.runStatus;
            }
        }
        else{
            Main.printConsole("[THERMO][ERROR] No se puede activar la refrigeración: falta una run activa.");
        }
    }
    
    public void disableRefrigeration(){
        if(this.runID != -1){
            ResponseLAB response = api.executeAction(this.runID, this.ACTION_OFF);
            
            if(response != null){
                this.runStatus = response.runStatus;
            }
        }
        else{
            Main.printConsole("[THERMO][ERROR] No se puede desactivar la refrigeración: falta una run activa.");
        }
    }
    
    @Override
    public void startChallenge() {
        super.startChallenge();
        
        getActionsAndSensors();
    }
    
    @Override
    protected void getActionsAndSensors(){
        AgentResponse agentGrid = agents.get(AGENT_ROLE_CODE);
        
        String currentAction = "";
        for(int i = 0; i < agentGrid.actionCodes.size(); i++){
            currentAction = agentGrid.actionCodes.get(i);
            
            if(currentAction.contains(".on")){
                ACTION_ON = currentAction;
            }
            else if(currentAction.contains(".off")){
                ACTION_OFF = currentAction;
            }
        }
        
        String currentSensor = "";
        for(int i = 0; i < agentGrid.sensorCodes.size(); i++){
            currentSensor = agentGrid.sensorCodes.get(i);
            
            if(currentSensor.contains("limits")){
                SENSOR_LIMITS = currentSensor;
            }
            else if(currentSensor.contains("temperature")){
                SENSOR_TEMP = currentSensor;
            }
            else if(currentSensor.contains("target")){
                SENSOR_TARGET = currentSensor;
            }

        }
    }
}
