package Agents;

import Behaviours.BHRudolph;
import entorno.Environment;
import entorno.EnviromentChristmasRescue;
import entorno.Main;

public class AgentRudolph extends BasicAgent {
        
    protected void setup() {
        this.name = "[RESCATE][RUDOLPH]";
        this.environment = (EnviromentChristmasRescue) Environment.getInstance("Rescue");
        addBehaviour(new BHRudolph());
    }
    
    
}
