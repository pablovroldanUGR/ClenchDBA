package Agents;

import entorno.Environment;
import entorno.EnvironmentThermo;
import entorno.Main;
import Behaviours.BHThermo;

public class AgentTemp extends BasicAgent {
    @Override
    protected void setup() {
        name = "[THERMOSTAT]: ";
        this.environment = (EnvironmentThermo) Environment.getInstance("Thermo");

        printMessage("Agente Thermo Iniciado");
        addBehaviour(new BHThermo());
    }
}
