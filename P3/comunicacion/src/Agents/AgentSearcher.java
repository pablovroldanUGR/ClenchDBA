package Agents;

import Behaviours.BHGrid;
import Behaviours.BHSearcherFirst;
import Behaviours.BHSearcherSecond;
import entorno.EnviromentChristmasRescue;
import entorno.Environment;
import entorno.Main;
import jade.core.AID;
import jade.core.behaviours.DataStore;
import jade.core.behaviours.SequentialBehaviour;

/**
 *
 * @author neocofias1258
 */
public class AgentSearcher extends AgentGrid {
    private AID santa = new AID(Main.SANTA_ID, AID.ISLOCALNAME);
    
    @Override
    protected void setup() {
        super.setup();
        this.name = "[SEARCHER] ";
        this.environment = Environment.getInstance("Rescue");
        
        this.energy = ((EnviromentChristmasRescue) this.environment).getEnergyLeft();
                
        SequentialBehaviour seq = new SequentialBehaviour();
        DataStore ds = new DataStore();
        seq.setDataStore(ds);
        
        BHSearcherFirst firstBehaviour = new BHSearcherFirst();
        firstBehaviour.setDataStore(ds);
        
        BHGrid gridBehaviour = new BHGrid();
        gridBehaviour.setDataStore(ds);

        BHSearcherSecond finalBehaviour = new BHSearcherSecond();
        finalBehaviour.setDataStore(ds);
        
        printMessage("Agente Searcher Iniciado");
        addBehaviour(firstBehaviour);
        
        printMessage("Agente Searcher Buscando");
        addBehaviour(gridBehaviour);
        
        printMessage("Agente Searcher En ultima fase");
        addBehaviour(finalBehaviour);
    }
}
