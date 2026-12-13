package Behaviours;
import Agents.AgentSearcher;
import entorno.EnviromentChristmasRescue;
import jade.core.AID;
import jade.core.behaviours.*;


public class BHSearcherFirst extends OneShotBehaviour{
    private EnviromentChristmasRescue environment;
    private AgentSearcher searcher;
    
    @Override
    public void action() {
        wait_CFP();
        propose();
        wait_ok();
    }
    
    private void wait_CFP(){
        
    }
    
    private void propose(){
        
    }
    
    private void wait_ok(){
        
    }
    
}
