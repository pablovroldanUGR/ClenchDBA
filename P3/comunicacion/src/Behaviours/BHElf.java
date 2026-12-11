/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Behaviours;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import common.RunStatus;
import java.util.*;
import entorno.Main;
import jade.core.AID;

/**
 *
 * @author yeray
 */
public class BHElf extends CyclicBehaviour {
    
    private int searcherId = Integer.parseInt(System.getenv("DBA_SEARCHER_TYPE_ID"));
    private int conversationId = -1;
    
    private static final String Z_START = "Bro ";
    private static final String Z_END = " En Plan";
    private static final String FI_TO_SANTA_START = "Rakas Joulupukki ";
    private static final String FI_TO_SANTA_END = " Kiitos";
    
    private static final String FI_FROM_SANTA_START = "Hyvää joulua";
    private static final String FI_FROM_SANTA_END = "Nähdään pian";
    
    
    @Override
    public void action(){
         ACLMessage request = myAgent.blockingReceive();
         
         if(request == null){
             block();
             return;
         }
        
         String translated = translate(request.getContent());
        
        ACLMessage reply = request.createReply();
        reply.setPerformative(ACLMessage.INFORM);
        reply.setContent(translated);
        myAgent.send(reply);
    }
    
    private String translate(String message){
        String translated;
        
        if(message.startsWith(Z_START) && message.endsWith(Z_END)){
            String body = message.substring(Z_START.length(), message.length() - Z_END.length());
            
            translated = FI_TO_SANTA_START + body + FI_TO_SANTA_END;
        }
        else if(message.startsWith(FI_FROM_SANTA_START) && message.endsWith(FI_FROM_SANTA_END)){
            String body = message.substring(FI_FROM_SANTA_START.length(), message.length() - FI_FROM_SANTA_END.length());
            
            translated = Z_START + body + Z_END;     
        }
        else{
            throw new IllegalArgumentException("Formato de mensaje no reconocido: " + message);
        }
        
        return translated;
    }
}
