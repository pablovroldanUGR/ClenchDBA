package Agents;

import Behaviours.BHElf;
import entorno.Environment;

public class AgentElf extends BasicAgent {
    @Override
    protected void setup() {
        this.name = "[ELF] ";
        
        
        this.environment = Environment.getInstance("Rescue");

        printMessage(" Agente iniciado.");
        addBehaviour(new BHElf());
        
    }
}
