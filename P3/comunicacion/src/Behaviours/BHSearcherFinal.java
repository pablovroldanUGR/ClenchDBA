package Behaviours;
import Agents.AgentSearcher;
import entorno.EnviromentChristmasRescue;
import jade.core.behaviours.OneShotBehaviour;
import jade.lang.acl.ACLMessage;


public class BHSearcherFinal extends OneShotBehaviour{
    private AgentSearcher searcher;
    private EnviromentChristmasRescue environment;
    
    private ACLMessage msg;
    
    @Override
    public void action() {
        searcher = (AgentSearcher) myAgent;
        environment = (EnviromentChristmasRescue) searcher.environment;
        searcher.debug("BHSearcherFinal: comienza la entrega; searching=" + searcher.searching
                + "; objetivo=" + searcher.currentObjective + "; estado=" + environment.runStatus);
        if (!"CABIN".equals(searcher.currentObjective.kind)) {
            searcher.debug("AVISO: se ha entrado en BHSearcherFinal con un objetivo que no es CABIN."
                    + " Revisar el orden de los comportamientos en AgentSearcher.");
        }
        
        
        send_deliver();
        get_confirm();
        searcher.debug("BHSearcherFinal: terminado; estado=" + environment.runStatus);
    }
    
    private void send_deliver(){
        String translated = searcher.translateElf(AgentSearcher.SEARCHER_START + 
                "He llegado a la cabania" + AgentSearcher.SEARCHER_END);
        
        msg = new ACLMessage(ACLMessage.INFORM);
        
        msg.addReceiver(searcher.santa);
        msg.setConversationId(searcher.CONVERSATION_ID_SANTA);
        msg.setContent(translated);
        
        searcher.sendWithDebug(msg);
        
    }
    
    private void get_confirm(){
        ACLMessage santaConfirm = searcher.receiveWithDebug("INFORM de Santa con el resultado de la entrega");
        
        boolean contentOk = false;
        String content = "";
        
        if(santaConfirm.getConversationId().equals(AgentSearcher.CONVERSATION_ID_SANTA)
                && santaConfirm.getPerformative() == ACLMessage.INFORM){
            content = searcher.translateElf(santaConfirm.getContent());
            
            content = searcher.extractBody(content);
            
            if(content != null){
                contentOk = content.equals("HoHoHo!");
            }
        }
        
        if(!contentOk){
            searcher.printMessage("Error en el protocolo de conversacion buscador-santa.");
            try{
                environment.closeRun();
            }
            catch (Exception e){
                searcher.printMessage("[ERROR]: Error al cerrar la run (cerrada por mensaje \"HoHoHo!\" santa->buscador incorrecto)");
                searcher.doDelete();
            }
        }
        else {
            searcher.printMessage("He completado el reto. Santa me ha dicho: " + content);
        }
    }
}
