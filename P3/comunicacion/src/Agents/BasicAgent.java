package Agents;

import api.AgentResponse;
import common.RunStatus;
import entorno.Environment;
import entorno.Main;
import jade.core.Agent;

public abstract class BasicAgent extends Agent{
    public AgentResponse AgentData;
    public Environment environment;
    public String name;
    
    public void printMessage(String msg) {
        Main.printGUI(name + msg);
    }
    
    public Environment getEnvironment(){
        return this.environment;
    }

    @Override
    protected void takeDown(){
        try{
            if (environment.runStatus == RunStatus.ACTIVE) {
                environment.closeRun();
            }
            Main.printGUI(this.name + " Finalizado.");
        }
        catch (Exception e){
            Main.printGUI(this.name + "[ERROR] No se pudo cerrar la run: " + e.getMessage());
        }
    }
}
