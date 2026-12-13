/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Behaviours;
import Agents.AgentSearcher;
import entorno.Main;
import jade.core.AID;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;

/**
 *
 * @author yeray
 */
public class BHElf extends CyclicBehaviour {
        
    private static final String Z_START = "Bro ";
    private static final String Z_END = " En Plan";
    private static final String FI_TO_SANTA_START = "Rakas Joulupukki ";
    private static final String FI_TO_SANTA_END = " Kiitos";
    
    private static final String FI_FROM_SANTA_START = "Hyvää joulua ";
    private static final String FI_FROM_SANTA_END = " Nähdään pian";
    
    
    @Override
    public void action(){
        ACLMessage request = myAgent.blockingReceive();
        ACLMessage reply = request.createReply();
        AID searcher = new AID(Main.SEARCHER_ID, AID.ISLOCALNAME);

        if (request.getSender().equals(searcher)
            && request.getConversationId().equals(AgentSearcher.CONVERSATION_ID_ELF)
            && request.getPerformative() == ACLMessage.REQUEST) {
            
            reply.setPerformative(ACLMessage.INFORM);
            reply.setContent(translate(request.getContent()));
        }
        else {
            reply.setPerformative(ACLMessage.FAILURE);
            reply.setContent("Mensaje no válido del buscador");
        }
        
        myAgent.send(reply);
    }
    
    private String translate(String message){
        String translated;
        String body;
        
        if(message.startsWith(Z_START) && message.endsWith(Z_END)){
            body = message.substring(Z_START.length(), message.length() - Z_END.length());
            
            translated = FI_TO_SANTA_START + body + FI_TO_SANTA_END;
        }
        else if(message.startsWith(FI_FROM_SANTA_START) && message.endsWith(FI_FROM_SANTA_END)){
            body = message.substring(FI_FROM_SANTA_START.length(), message.length() - FI_FROM_SANTA_END.length());
            
            translated = Z_START + body + Z_END;     
        }
        else{
            throw new IllegalArgumentException(
                "Formato de mensaje no reconocido: " + message);
        }
        
        return translated;
    }
}
