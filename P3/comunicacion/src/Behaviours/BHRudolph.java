package Behaviours;
import Agents.AgentRudolph;
import entorno.EnviromentChristmasRescue;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;


public class BHRudolph extends CyclicBehaviour{
    private EnviromentChristmasRescue environment;
    private AgentRudolph rudolph;
    
    ACLMessage searcherRequest;
    
    @Override
    public void action(){
        rudolph = (AgentRudolph) myAgent;
        environment = (EnviromentChristmasRescue) rudolph.environment;
        
        
    }
    
    private void getRequest(){
        searcherRequest = rudolph.blockingReceive();
        
        
    }
}
