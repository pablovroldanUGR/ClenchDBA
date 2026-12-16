package Behaviours;

import Agents.AgentSearcher;
import entorno.EnviromentChristmasRescue;
import jade.core.behaviours.OneShotBehaviour;
import jade.lang.acl.ACLMessage;

public class BHSearcherGetObjective extends OneShotBehaviour {

    private AgentSearcher searcher;
    private EnviromentChristmasRescue environment;

    @Override
    public void action() {

        try {
            searcher = (AgentSearcher) myAgent;
            this.environment = (EnviromentChristmasRescue) searcher.environment;
            getObjective();
        } catch (Exception e) {
            searcher.printMessage("Error en el comportamiento: " + e.getMessage());
            searcher.doDelete();
        }
    }

    private void getObjective() {
        ACLMessage message = new ACLMessage(ACLMessage.QUERY_REF);

        message.addReceiver(searcher.rudolph);
        message.setConversationId(AgentSearcher.CONVERSATION_ID_RUDOLPH);
        message.setContent(this.searcher.currentObjective.toString());

        searcher.send(message);

        ACLMessage reply = searcher.blockingReceive();

        if (!checkMessage(reply)) {
            return;
        }

        this.searcher.searching = !this.searcher.currentObjective.kind.equals("CABIN");
        searcher.printMessage("Objetivo recibido: " + this.searcher.currentObjective.toString() + ". Gracias Rodolfo");
    }

    private boolean checkMessage(ACLMessage reply) {
        if (reply.getConversationId().equals(AgentSearcher.CONVERSATION_ID_RUDOLPH) && reply.getPerformative() == ACLMessage.INFORM_REF) {
            String content = reply.getContent();
            this.searcher.currentObjective.fromString(content);
            return true;
        } else if (reply.getConversationId().equals(AgentSearcher.CONVERSATION_ID_RUDOLPH)
                && reply.getPerformative() == ACLMessage.FAILURE) {
            searcher.printMessage(reply.getContent());
            searcher.searching = false;
            searcher.doDelete();
            return false;
        } else {
            searcher.printMessage("Respuesta de Rudolph incorrecta. (BHSearcherGetObjective)");
            searcher.searching = false;
            try {
                environment.closeRun();
            } catch (Exception e) {
                searcher.printMessage("[ERROR]: Error al cerrar la run (cerrada por performativa de rudolph->buscador incorrecta)");
            }
            searcher.doDelete();
            return false;
        }
    }
}
