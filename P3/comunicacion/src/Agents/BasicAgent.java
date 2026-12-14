package Agents;

import api.AgentResponse;
import entorno.Environment;
import entorno.Main;
import jade.core.Agent;

public abstract class BasicAgent extends Agent{
    public AgentResponse AgentData;
    public Environment environment;
    public String name = "[AGENT]";
    
    public void printMessage(String msg) {
        Main.printGUI(name + msg);
    }
    
    @Override
    protected void takeDown(){
        
        try{
            Main.printGUI(this.name + " Finalizado. Estado: " + this.environment.runStatus);
        }
        catch (Exception e){
            Main.printGUI(this.name + "[ERROR]: No se pudo cerrar la run: " + e.getMessage());
        }
    }
}
