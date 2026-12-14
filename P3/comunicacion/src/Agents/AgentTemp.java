package Agents;

import entorno.Environment;
import Behaviours.BHThermo;

public class AgentTemp extends BasicAgent {
    @Override
    protected void setup() {
        name = "[THERMOSTAT]: ";
        
        this.environment = Environment.getInstance("Thermo");

        printMessage("Agente Thermo Iniciado");
        addBehaviour(new BHThermo());
        
    }
}
