package Behaviours;

import Agents.AgentSearcher;
import common.RunStatus;
import entorno.EnviromentChristmasRescue;
import jade.core.behaviours.OneShotBehaviour;
import jade.lang.acl.ACLMessage;

public class BHSearcherGetObjective extends OneShotBehaviour {

    private AgentSearcher searcher;
    private EnviromentChristmasRescue environment;

    private ACLMessage msg;

    @Override
    public void action() {
        try {
            searcher = (AgentSearcher) myAgent;
            this.environment = (EnviromentChristmasRescue) searcher.environment;
            if (this.searcher.needConfirm) {
                confirmDeliver();
                this.searcher.needConfirm = false;
            }
            getObjective();
        } catch (Exception e) {
            searcher.printMessage("Error en el comportamiento: " + e.getMessage());
            searcher.doDelete();
        }
    }
    
    
    // Le pide a rudolph que active la busqueda y se queda esperando
    // Comprueba estado de la run para saber si ha ido bien (se lo podria pasar rudolph
    private void confirmDeliver() {
        ACLMessage message = new ACLMessage(ACLMessage.QUERY_REF);

        message.addReceiver(searcher.rudolph);
        message.setConversationId(AgentSearcher.CONVERSATION_ID_RUDOLPH);
        message.setContent(searcher.wrapSearcherMessage("Santa ma disho que busque, confirma"));

        searcher.send(message);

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
    
    // Le pide el siguiente objetivo a Rudolph
    // Rudlph de momento no me la pasa nada. Opciones: Rudolplh le manda el objetivo o el Buscador lo obtiene del entorno
    private void getObjective() {
        ACLMessage message = new ACLMessage(ACLMessage.QUERY_REF);

        message.addReceiver(searcher.rudolph);
        message.setConversationId(AgentSearcher.CONVERSATION_ID_RUDOLPH);
        message.setContent(searcher.wrapSearcherMessage("Dame el siguiente objetivo"));

        searcher.send(message);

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
