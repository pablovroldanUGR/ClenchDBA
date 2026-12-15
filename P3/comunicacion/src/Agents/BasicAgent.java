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
        Main.printConsole(name + msg);
    }

    @Override
    protected void takeDown(){
        
        try{
            Main.printConsole(this.name + " Finalizado. Estado: " + this.environment.runStatus);
        }
        catch (Exception e){
            Main.printConsole(this.name + "[ERROR]: No se pudo cerrar la run: " + e.getMessage());
        }
    }
}
