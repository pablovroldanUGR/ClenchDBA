package Behaviours;
import Agents.AgentSearcher;
import entorno.EnviromentChristmasRescue;
import jade.core.behaviours.OneShotBehaviour;
import jade.lang.acl.ACLMessage;


public class BHSearcherFirst extends OneShotBehaviour{
    private AgentSearcher searcher;
    private EnviromentChristmasRescue environment;
    
    private ACLMessage santaCFP;
    private ACLMessage proposal;
        
    @Override
    public void action() {
        searcher = (AgentSearcher) myAgent;
        environment = (EnviromentChristmasRescue) searcher.environment;
        searcher.debug("BHSearcherFirst: comienza la conversación con Santa.");
        

        if (!wait_CFP()) {
            return;
        }
        
        propose();

        if (!wait_ok()) {
            return;
        }

        searcher.debug("ENTORNO -> getEnergyLeft(): leer energía inicial.");
        searcher.energy = ((EnviromentChristmasRescue) searcher.environment).getEnergyLeft();
        searcher.debug("ENTORNO <- getEnergyLeft(): energia=" + searcher.energy);
        searcher.searching = true;
        searcher.debug("BHSearcherFirst: terminado; siguiente comportamiento: pedir objetivo a Rudolph.");
    }
    
    private boolean wait_CFP(){
        santaCFP = searcher.receiveWithDebug("CFP de Santa ofreciendo la misión");
        
        boolean contentOk = false;
        
        if(santaCFP.getConversationId().equals(searcher.CONVERSATION_ID_SANTA) && santaCFP.getPerformative() == ACLMessage.CFP){
            String content = searcher.translateElf(santaCFP.getContent());
            
            content = searcher.extractBody(content);
            
            if(content != null){
                contentOk = content.equals("Quiero un buscador");
            }
        }
        
        if(!contentOk){
            searcher.printMessage("Error en el protocolo de conversacion buscador-santa.");
            try{
                environment.closeRun();
            }
            catch (Exception e){
                searcher.printMessage("[ERROR]: Error al cerrar la run (cerrada por mensaje CFP santa->buscador incorrecto)");
                searcher.doDelete();
            }
        }

        return true;
    }
    
    private void propose(){
        String translated = searcher.translateElf(searcher.wrapSearcherMessage("Yo busco"));
        
        proposal = santaCFP.createReply();
        
        proposal.setPerformative(ACLMessage.PROPOSE);
        proposal.setContent(translated);
        proposal.setConversationId(AgentSearcher.CONVERSATION_ID_SANTA);
        
        searcher.sendWithDebug(proposal);
        
    }
    
    private boolean wait_ok(){
        ACLMessage msg = searcher.receiveWithDebug("ACCEPT_PROPOSAL de Santa autorizando la búsqueda");
        
        
        boolean contentOk = false;
        
        if(msg.getConversationId().equals(searcher.CONVERSATION_ID_SANTA) && msg.getPerformative() == ACLMessage.ACCEPT_PROPOSAL){
            String content = searcher.translateElf(msg.getContent());
            
            content = searcher.extractBody(content);
            
            if(content != null){
                contentOk = content.equals("Empieza a buscar");
            }
        }
        
        if(!contentOk){
            searcher.printMessage("Me he portado mal.");
            try{
                environment.closeRun();
            }
            catch (Exception e){
                searcher.printMessage("[ERROR]: Error al cerrar la run (cerrada por mensaje \"has sido bueno\" santa->buscador incorrecto)");
                searcher.doDelete();
            }
        }

        return true;
    }
}
