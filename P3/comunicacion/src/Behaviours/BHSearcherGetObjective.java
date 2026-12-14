package Behaviours;

import Agents.AgentSearcher;
import entorno.EnviromentChristmasRescue;
import jade.core.behaviours.OneShotBehaviour;
import jade.lang.acl.ACLMessage;

public class BHSearcherGetObjective extends OneShotBehaviour {

    private AgentSearcher searcher;
    private EnviromentChristmasRescue environment;

    private ACLMessage msg;

    @Override
    public void action() {
        
        try {
            searcher = (AgentSearcher) myAgent;
            this.environment = (EnviromentChristmasRescue) searcher.environment;
            searcher.debug("BHSearcherGetObjective: pedir objetivo; anterior=" + searcher.currentObjective);
            getObjective();
        } catch (Exception e) {
            searcher.printMessage("Error en el comportamiento: " + e.getMessage());
            searcher.doDelete();
        }
    }
    
    private void getObjective() {
        ACLMessage message = new ACLMessage(ACLMessage.QUERY_REF);

        message.addReceiver(searcher.rudolph);
        message.setConversationId(AgentSearcher.CONVERSATION_ID_RUDOLPH);
        message.setContent(this.searcher.currentObjective.toString());

        searcher.sendWithDebug(message);
        

        ACLMessage reply = searcher.receiveWithDebug("INFORM_REF de Rudolph con el siguiente objetivo");
        
        
        checkMessage(reply);
        
        this.searcher.searching = !this.searcher.currentObjective.kind.equals("CABIN");
        searcher.debug("BHSearcherGetObjective: objetivo=" + searcher.currentObjective
                + "; searching=" + searcher.searching + "; siguiente comportamiento: BHGrid.");
    }
    
    private void checkMessage(ACLMessage reply){
        if (reply.getConversationId().equals(AgentSearcher.CONVERSATION_ID_RUDOLPH) && reply.getPerformative() == ACLMessage.INFORM_REF) {
            String content = reply.getContent();
            this.searcher.currentObjective.fromString(content);
        }
        else{
            searcher.printMessage("Respuesta de Rudolph incorrecta. (BHSearcherGetObjective)");
            try{
                environment.closeRun();
            }
            catch (Exception e){
                searcher.printMessage("[ERROR]: Error al cerrar la run (cerrada por performativa de rudolph->buscador incorrecta)");
                searcher.doDelete();
            }
        }
    }
}
