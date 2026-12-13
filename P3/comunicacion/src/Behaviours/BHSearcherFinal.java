package Behaviours;
import Agents.AgentSearcher;
import jade.core.behaviours.OneShotBehaviour;
import jade.lang.acl.ACLMessage;


public class BHSearcherFinal extends OneShotBehaviour{
    private AgentSearcher searcher;
    
    private ACLMessage msg;
    
    @Override
    public void action() {
        
        searcher = (AgentSearcher) myAgent;
        send_deliver();
        get_confirm();
    }
    
    private void send_deliver(){
        String translated = searcher.translateElf(AgentSearcher.SEARCHER_START + 
                "He llegado a la cabania" + AgentSearcher.SEARCHER_END);
        
        msg = new ACLMessage(ACLMessage.INFORM);
        
        msg.addReceiver(searcher.santa);
        msg.setConversationId(searcher.CONVERSATION_ID_SANTA);
        msg.setContent(translated);
        
        searcher.send(msg);
    }
    
    private void get_confirm(){
        ACLMessage santaConfirm = searcher.blockingReceive();
        boolean contentOk = false;
        String content = "";
        
        if(santaConfirm.getConversationId().equals(searcher.CONVERSATION_ID_SANTA)
                && santaConfirm.getPerformative() == ACLMessage.INFORM){
            content = searcher.translateElf(santaConfirm.getContent());
            
            content = searcher.extractBody(content);
            
            if(content != null){
                contentOk = content.equals("HoHoHo!");
            }
        }
        
        if(!contentOk){
            searcher.printMessage("Error en el protocolo de conversacion buscador-santa.");
            searcher.doDelete();
        }
        else {
            searcher.printMessage("He completado el reto. Santa me ha dicho: " + content);
        }
    }
}
