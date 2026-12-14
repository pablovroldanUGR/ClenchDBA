package Agents;

import Behaviours.BHGrid;
import Behaviours.BHSearcherFirst;
import Behaviours.BHSearcherFinal;
import Behaviours.BHSearcherGetObjective;
import Behaviours.BHObjectiveConfirm;
import common.ChristmasObjective;
import common.RunStatus;
import entorno.Environment;
import entorno.Main;
import jade.core.AID;
import jade.core.behaviours.DataStore;
import jade.core.behaviours.SequentialBehaviour;
import jade.lang.acl.ACLMessage;

public class AgentSearcher extends AgentGrid {
    public AID santa = new AID(Main.SANTA_ID, AID.ISLOCALNAME);
    public AID rudolph = new AID(Main.RUDOLPH_ID, AID.ISLOCALNAME);
    public AID elf = new AID(Main.ELF_ID, AID.ISLOCALNAME);
    
    public static final String CONVERSATION_ID_SANTA = "rescue";
    public static final String CONVERSATION_ID_ELF = "translate";
    public static final String CONVERSATION_ID_RUDOLPH = "objective";
    
    public static final String SEARCHER_START = "Bro ";
    public static final String SEARCHER_END = " En Plan";
    
    public boolean searching = true;
    public ChristmasObjective currentObjective;    
    
    
    @Override
    protected void setup() {
        this.name = "[SEARCHER] ";
        
        this.environment = Environment.getInstance("Rescue");
        this.currentObjective = new ChristmasObjective();
        debug("setup: entorno de rescate asignado; runId=" + environment.getRunId()
                + "; estado=" + environment.runStatus);
                
        SequentialBehaviour seq = new SequentialBehaviour(this) {
            @Override
            protected boolean checkTermination(boolean currentDone, int currentResult) {
                // Una misión cerrada no debe pasar al siguiente comportamiento.
                return environment.runStatus != RunStatus.ACTIVE
                        || super.checkTermination(currentDone, currentResult);
            }
        };
        SequentialBehaviour misionLoop = new SequentialBehaviour(this) {
            @Override
            protected boolean checkTermination(boolean currentDone, int currentResult) {
                if (!super.checkTermination(currentDone, currentResult)) {
                    return false;
                }
                debug("Ciclo de búsqueda terminado: searching=" + searching
                        + "; objetivo=" + currentObjective + "; estado=" + environment.runStatus);
                if (searching && environment.runStatus == RunStatus.ACTIVE) {
                    // Repetimos aquí, antes de que la secuencia principal avance a la entrega.
                    reset();
                    debug("Ciclo de búsqueda reiniciado: siguiente paso, pedir otro objetivo a Rudolph.");
                    return false;
                }
                debug("Ciclo de búsqueda finalizado; estado=" + environment.runStatus
                        + "; objetivo=" + currentObjective);
                return true;
            }
        };
        
        DataStore ds = new DataStore();
        
        seq.setDataStore(ds);
        misionLoop.setDataStore(ds);
        
        BHSearcherFirst firstBehaviour = new BHSearcherFirst();
        firstBehaviour.setDataStore(ds);
        
        BHSearcherGetObjective objectiveBh = new BHSearcherGetObjective();
        objectiveBh.setDataStore(ds);
        
        BHGrid gridBehaviour = new BHGrid();
        gridBehaviour.setDataStore(ds);

        BHObjectiveConfirm objectiveConfirm = new BHObjectiveConfirm();
        objectiveConfirm.setDataStore(ds);
        

        BHSearcherFinal finalBehaviour = new BHSearcherFinal();
        finalBehaviour.setDataStore(ds);
        
        misionLoop.addSubBehaviour(objectiveBh);
        misionLoop.addSubBehaviour(gridBehaviour);
        misionLoop.addSubBehaviour(objectiveConfirm);
        
        seq.addSubBehaviour(firstBehaviour);
        seq.addSubBehaviour(misionLoop);
        seq.addSubBehaviour(finalBehaviour);
        
        addBehaviour(seq);
        debug("Secuencia preparada: inicio -> ciclo (objetivo, movimiento, confirmación) -> entrega a Santa.");
        
    }
    
    public String translateElf(String content){
        String out = null;
        ACLMessage msg = new ACLMessage(ACLMessage.REQUEST);
        
        msg.addReceiver(this.elf);
        msg.setConversationId(AgentSearcher.CONVERSATION_ID_ELF);
        msg.setContent(content);
        
        sendWithDebug(msg);
        
        ACLMessage reply = receiveWithDebug("INFORM del elfo con la traducción");
        
        
        if(reply.getConversationId().equals(AgentSearcher.CONVERSATION_ID_ELF) && reply.getPerformative() == ACLMessage.INFORM){
            out =  reply.getContent();
        }
        else {
            printMessage("Error en el protocolo de conversacion buscador-elfo.");
            doDelete();
        }
        
        return out;
    }
    
    public String wrapSearcherMessage(String content){
        return AgentSearcher.SEARCHER_START + content + AgentSearcher.SEARCHER_END;
    }
    
    public String extractBody(String content){
        String out = null;
        
        if (content != null
                && content.startsWith(AgentSearcher.SEARCHER_START)
                && content.endsWith(AgentSearcher.SEARCHER_END)
                && content.length()
                    >= AgentSearcher.SEARCHER_START.length() + AgentSearcher.SEARCHER_END.length()) {
            
            out = content.substring(AgentSearcher.SEARCHER_START.length(), content.length() - AgentSearcher.SEARCHER_END.length());
        }
        
        return out;
    }
}
