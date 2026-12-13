package Behaviours;

import Agents.AgentSanta;
import Agents.AgentSearcher;
import common.RunStatus;
import entorno.EnviromentChristmasRescue;
import entorno.Main;
import jade.core.AID;
import jade.core.behaviours.Behaviour;
import jade.lang.acl.ACLMessage;

public class BHSanta extends Behaviour {

    private enum State {
        ANNOUNCE_MISSION,
        WAIT_FOR_PROPOSAL,
        VALIDATE_CANDIDATE,
        START_MISSION,
        WAIT_FOR_COMPLETION,
        VERIFY_DELIVERY,
        FINISHED
    }

    private static final String FROM_SANTA_START = "Hyvää joulua "; // Inicio santa-buscador
    private static final String FROM_SANTA_END = " Nähdään pian"; // Fin santa-buscador
    private static final String TO_SANTA_START = "Rakas Joulupukki "; //Inicio buscador-santa
    private static final String TO_SANTA_END = " Kiitos"; // Fin buscador-santa
    private static final String CONVERSATION_ID = "rescue";

    private EnviromentChristmasRescue environment;
    private AgentSanta santa;
    
    // Identificador del buscador
    private AID searcher = new AID(Main.SEARCHER_ID, AID.ISLOCALNAME);

    private State state = State.ANNOUNCE_MISSION;

    private ACLMessage proposal;
    private ACLMessage completionMessage;

    @Override
    public void action() {
        try {
            santa = (AgentSanta) myAgent;
            environment = santa.getEnvironment();

            if (environment == null) {
                santa.printMessage("El entorno no esta inicializado");
                santa.doDelete();
            }

            switch (state) {
                case ANNOUNCE_MISSION -> announceMission();
                case WAIT_FOR_PROPOSAL -> waitForProposal();
                case VALIDATE_CANDIDATE -> validateCandidate();
                case START_MISSION -> startMission();
                case WAIT_FOR_COMPLETION -> waitForCompletion();
                case VERIFY_DELIVERY -> verifyDelivery();
                case FINISHED -> {
                }
            }
        } catch (Exception e) {
            santa.printMessage("Error en el comportamiento: " + e.getMessage());
            santa.doDelete();
        }
    }

    private void announceMission() {
        ACLMessage message = new ACLMessage(ACLMessage.CFP);

        message.addReceiver(searcher);
        message.setConversationId(CONVERSATION_ID);
        message.setContent(wrapSantaMessage("Quiero un buscador"));

        santa.send(message);

        state = State.WAIT_FOR_PROPOSAL;
    }
    
    private void waitForProposal(){
        proposal = santa.blockingReceive();
        boolean contentOk = false;
        
        if(proposal.getConversationId().equals(this.CONVERSATION_ID) && proposal.getPerformative() == ACLMessage.PROPOSE){
            String content = proposal.getContent();
            
            content = extractBody(content);
            
            if(content != null){
                contentOk = content.equals("Yo busco");
                state = State.VALIDATE_CANDIDATE;
            }
        }
        if(!contentOk){
            santa.printMessage("Error en el protocolo de conversacion.");
            santa.doDelete();
        }
    }
    
    private void validateCandidate(){
        this.santa.printMessage("Buscador encontrado. Viendo si es bueno...");
        this.environment.searcherValidation();
            
        if(this.environment.runStatus == RunStatus.ACTIVE){
            state = State.START_MISSION;
        }
        else {
            this.santa.printMessage("El buscador no ha sido bueno.");
            santa.doDelete();
        }
    }
    
    private void startMission(){
        ACLMessage reply = proposal.createReply();
        
        reply.setPerformative(ACLMessage.ACCEPT_PROPOSAL);
        reply.setContent(wrapSantaMessage("Empieza a buscar"));
        
        santa.send(reply);
        
        state = State.WAIT_FOR_COMPLETION;
    }
    
    private void waitForCompletion(){
        completionMessage = santa.blockingReceive();
        boolean contentOk = false;
        
        if(completionMessage.getConversationId().equals(this.CONVERSATION_ID) && completionMessage.getPerformative() == ACLMessage.INFORM){
            String content = completionMessage.getContent();
            
            content = extractBody(content);
            
            if(content != null){
                contentOk = content.equals("He llegado a la cabania");
                state = State.VERIFY_DELIVERY;
            }
        }
        if(!contentOk){
            santa.printMessage("Error en el protocolo de conversacion.");
            santa.doDelete();
        }
    }
    
    private void verifyDelivery(){
        this.santa.printMessage("Buscador ha terminado. Verificando si ha acabado con la API...");
        
        this.environment.deliverValidation();
            
        if(this.environment.runStatus == RunStatus.SUCCEEDED){
            
            ACLMessage reply = completionMessage.createReply();
            reply.setPerformative(ACLMessage.INFORM);
            reply.setContent(wrapSantaMessage("HoHoHo!"));
            
            santa.send(reply);
            
            state = State.FINISHED;
        }
        else {
            this.santa.printMessage("El buscador no ha llegado a la cabaña.");
            santa.doDelete();
        }
    }
    
    private String wrapSantaMessage(String body) {
        return FROM_SANTA_START + body + FROM_SANTA_END;
    }

    private String extractBody(String content) {
        String out = null;
        
        if (content != null
                && content.startsWith(TO_SANTA_START)
                && content.endsWith(TO_SANTA_END)
                && content.length()
                    >= TO_SANTA_START.length() + TO_SANTA_END.length()) {
            
            out = content.substring(TO_SANTA_START.length(), content.length() - TO_SANTA_END.length());
        }
        
        return out;
    }

    @Override
    public boolean done() {
        return environment.runStatus != RunStatus.ACTIVE;
    }
}
