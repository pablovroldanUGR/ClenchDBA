/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Behaviours;

import Agents.AgentSearcher;
import common.RunStatus;
import entorno.EnviromentChristmasRescue;
import jade.core.behaviours.OneShotBehaviour;
import jade.lang.acl.ACLMessage;

public class BHObjectiveConfirm extends OneShotBehaviour{
    
    private AgentSearcher searcher;
    private EnviromentChristmasRescue environment;

    private ACLMessage msg;
    
    @Override
    public void action(){
        try {
            searcher = (AgentSearcher) myAgent;
            this.environment = (EnviromentChristmasRescue) searcher.environment;
            confirmObjective();
            waitConfirmation();
        } catch (Exception e) {
            searcher.printMessage("Error en el comportamiento: " + e.getMessage());
            searcher.doDelete();
        }
    }
    
    private void confirmObjective(){
        msg = new ACLMessage(ACLMessage.QUERY_REF);
        
        msg.addReceiver(searcher.rudolph);
        msg.setConversationId(AgentSearcher.CONVERSATION_ID_RUDOLPH);
        msg.setContent(searcher.wrapSearcherMessage("supuestamente he llegado, mira aveh"));

        searcher.send(msg);
    }
    
    private void waitConfirmation(){
        ACLMessage reply = searcher.blockingReceive();
        
        if (reply.getConversationId().equals(AgentSearcher.CONVERSATION_ID_RUDOLPH) && reply.getPerformative() == ACLMessage.INFORM_REF) {
            String content = reply.getContent();
            try {
                RunStatus runStatusRudolph = RunStatus.valueOf(content);

                if (runStatusRudolph != RunStatus.ACTIVE) {
                    searcher.printMessage("La run no está activa. Estado recibido: " + runStatusRudolph);
                    searcher.doDelete();
                }
            } catch (IllegalArgumentException | NullPointerException e) {
                searcher.printMessage("Rudolph devolvió un estado no válido: " + reply.getContent());
                searcher.doDelete();

            }
        }
    }
}   
