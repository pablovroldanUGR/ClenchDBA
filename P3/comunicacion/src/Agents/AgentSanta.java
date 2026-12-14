package Agents;

import Behaviours.BHSanta;
import entorno.Environment;

public class AgentSanta extends BasicAgent {
    @Override
    protected void setup() {
        this.name = "[SANTA]";
        
        
        this.environment = Environment.getInstance("Rescue");

        addBehaviour(new BHSanta());
        printMessage(" Agente iniciado.");
    }
}
