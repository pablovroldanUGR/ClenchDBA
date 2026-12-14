package Agents;

import Behaviours.BHRudolph;
import entorno.Environment;

public class AgentRudolph extends BasicAgent {
    @Override
    protected void setup() {
        this.name = "[RESCATE][RUDOLPH]";
        
        
        this.environment = Environment.getInstance("Rescue");

        printMessage(" Agente iniciado.");
        addBehaviour(new BHRudolph());
        
    }
}
