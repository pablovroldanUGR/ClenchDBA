package Behaviours;

import Agents.AgentSearcher;
import entorno.EnviromentChristmasRescue;
import jade.core.behaviours.OneShotBehaviour;
import jade.lang.acl.ACLMessage;

public class BHObjectiveConfirm extends OneShotBehaviour{
    
    private AgentSearcher searcher;
    private EnviromentChristmasRescue environment;

    private ACLMessage msg;
    
    @Override
    public void action(){
        searcher = (AgentSearcher) myAgent;
        this.environment = (EnviromentChristmasRescue) searcher.environment;
        
        
        if(this.searcher.searching){
            confirmObjective();
            waitConfirmation();
        }
    }
    
    private void confirmObjective(){
        msg = new ACLMessage(ACLMessage.QUERY_REF);
        
        msg.addReceiver(searcher.rudolph);
        msg.setConversationId(AgentSearcher.CONVERSATION_ID_RUDOLPH);
        msg.setContent("supuestamente he llegado, mira aveh");

        searcher.send(msg);
        
    }
    
    private void waitConfirmation(){
        ACLMessage reply = searcher.blockingReceive();
        
        
        if (!reply.getConversationId().equals(AgentSearcher.CONVERSATION_ID_RUDOLPH) || reply.getPerformative() != ACLMessage.INFORM_REF) {
            searcher.printMessage("Respuesta de Rudolph incorrecta. (confirmDeliver, BHSearcherGetObjective)");
            try{
                environment.closeRun();
            }
            catch (Exception e){
                searcher.printMessage("[ERROR]: Error al cerrar la run (cerrada por performativa de rudolph->buscador incorrecta)");
                searcher.doDelete();
            }
        } else {
            searcher.printMessage("Rescate confirmado para el objetivo " + searcher.currentObjective.id + ". PERFESTO BROTHA");
        }
    }
}   
