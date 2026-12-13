package Behaviours;
import Agents.AgentSearcher;
import jade.core.behaviours.OneShotBehaviour;
import jade.lang.acl.ACLMessage;


public class BHSearcherGetObjective extends OneShotBehaviour{
    private AgentSearcher searcher;
    
    private ACLMessage msg;
    
    @Override
    public void action() {
        send_deliver();
        get_confirm();
    }
    
    private void send_deliver(){
        ACLMessage message = new ACLMessage(ACLMessage.QUERY_REF);

        message.addReceiver(searcher.rudolph);
        message.setConversationId(AgentSearcher.CONVERSATION_ID_RUDOLPH);
        message.setContent(searcher.wrapSearcherMessage("Dame el siguiente objetivo"));

        searcher.send(message);
    }
    
    private void get_confirm(){
        
    }
}
