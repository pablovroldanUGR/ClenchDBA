package Agents;


import entorno.Environment;
import entorno.EnvironmentGrid;
import common.Pair;
import Behaviours.BHGrid;
import Behaviours.BHRudolph;

public class AgentGrid extends BasicAgent{
    public Pair<Integer, Integer> position = new Pair<>();
    public int energy = -1;
    
    @Override
    protected void setup() {
        
        // El nombre, el entorno y el cierre de la partida los gestiona BasicAgent.
        this.name = "[GRID][AGENTE]: ";
        this.environment = Environment.getInstance("Grid");

        energy = ((EnvironmentGrid) this.environment).getEnergyLeft();
        
        printMessage("Agente Grid Iniciado");
        addBehaviour(new BHGrid());
        
    }

}
