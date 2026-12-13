package Agents;

import Behaviours.BHGrid;
import Behaviours.BHSearcherFirst;
import Behaviours.BHSearcherFinal;
import Behaviours.BHSearcherGetObjective;
import Behaviours.BHObjectiveConfirm;
import entorno.EnviromentChristmasRescue;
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
    
    public boolean searching = false;
    public boolean needConfirm = false;
    
    @Override
    protected void setup() {
        super.setup();
        this.name = "[SEARCHER] ";
        this.environment = Environment.getInstance("Rescue");
        
        this.energy = ((EnviromentChristmasRescue) this.environment).getEnergyLeft();
                
        SequentialBehaviour seq = new SequentialBehaviour();
        SequentialBehaviour misionLoop = new SequentialBehaviour(this) {
            @Override
            public int onEnd() {
                if (searching) { 
                    reset(); 
                    seq.addSubBehaviour(this);
                }
                return super.onEnd();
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
        gridBehaviour.setDataStore(ds);
        

        BHSearcherFinal finalBehaviour = new BHSearcherFinal();
        finalBehaviour.setDataStore(ds);
        
        misionLoop.addSubBehaviour(objectiveBh);
        misionLoop.addSubBehaviour(gridBehaviour);
        misionLoop.addSubBehaviour(objectiveConfirm);
        
        seq.addSubBehaviour(firstBehaviour);
        seq.addSubBehaviour(misionLoop);
        seq.addSubBehaviour(finalBehaviour);
        
        addBehaviour(seq);
    }
    
    public String translateElf(String content){
        String out = null;
        ACLMessage msg = new ACLMessage(ACLMessage.REQUEST);
        
        msg.addReceiver(this.elf);
        msg.setConversationId(AgentSearcher.CONVERSATION_ID_ELF);
        msg.setContent(content);
        
        send(msg);
        ACLMessage reply = blockingReceive();
        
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
