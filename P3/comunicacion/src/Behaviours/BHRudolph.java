package Behaviours;

import Agents.AgentRudolph;
import Agents.AgentSearcher;
import common.ChristmasObjective;
import common.RunStatus;
import entorno.EnviromentChristmasRescue;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;

public class BHRudolph extends CyclicBehaviour {
    // Para confirmar mensaje de buscador pidiendo confirmación de llegada a objetivo
    private static final String CONFIRM_REQUEST = "supuestamente he llegado, mira aveh";

    private EnviromentChristmasRescue environment;
    private AgentRudolph rudolph;
    
    private ChristmasObjective currentObjective = new ChristmasObjective();

    @Override
    public void action() {
        rudolph = (AgentRudolph) myAgent;
        environment = (EnviromentChristmasRescue) rudolph.environment;
        rudolph.debug("BHRudolph: comienza el ciclo de petición y confirmación de objetivo.");
        
        checkObjective();
        confirmObjective();
    }
    
    private void checkObjective(){
        ACLMessage request = rudolph.receiveWithDebug("QUERY_REF del buscador pidiendo un objetivo");
        
        
        checkMessage(request);
        
        
        if(this.currentObjective.kind.equals("FIRST")){
            rudolph.debug("ENTORNO -> getFirstObjective(): activar el primer reno.");
            environment.getFirstObjective();
            rudolph.debug("ENTORNO <- getFirstObjective(): estado=" + environment.runStatus);
        }
        
        rudolph.debug("ENTORNO -> getCurrentObjective(): consultar el objetivo activo.");
        this.currentObjective = environment.getCurrentObjective();
        rudolph.debug("ENTORNO <- getCurrentObjective(): " + currentObjective
                + "; estado=" + environment.runStatus);
        
        ACLMessage reply = request.createReply();
        reply.setPerformative(ACLMessage.INFORM_REF);
        reply.setContent(this.currentObjective.toString());
        
        rudolph.sendWithDebug(reply);
        
    }
    
    private void confirmObjective(){
        ACLMessage request = rudolph.receiveWithDebug("QUERY_REF del buscador confirmando su llegada al reno");
        
        
        checkMessage(request, CONFIRM_REQUEST);
        
        rudolph.debug("ENTORNO -> confirmRescue(" + currentObjective.id + "): kind="
                + currentObjective.kind + "; posicion del objetivo=" + currentObjective.pos);
        RunStatus successfull = environment.confirmRescue(this.currentObjective.id);
        rudolph.debug("ENTORNO <- confirmRescue(" + currentObjective.id + "): estado=" + successfull);
        
        if (successfull == RunStatus.ACTIVE){
            ACLMessage reply = request.createReply();
            reply.setPerformative(ACLMessage.INFORM_REF);
            // El buscador espera esta respuesta antes de pedir el siguiente objetivo.
            rudolph.sendWithDebug(reply);
            rudolph.debug("BHRudolph: confirmación enviada; termina el ciclo actual.");
        }
        else{
            rudolph.printMessage("Tipo de mensaje de buscador incorrecto. (confirmObjective, BHRudolph)");
            try{
                environment.closeRun();
            }
            catch (Exception e){
                rudolph.printMessage("[ERROR]: Error al cerrar la run (cerrada porque buscador ha pedido siguiente objetivo sin estar en uno)");
                rudolph.doDelete();
            }
        }
    }
    
    private void checkMessage(ACLMessage msg){
        
        if (msg.getConversationId().equals(AgentSearcher.CONVERSATION_ID_RUDOLPH) && msg.getPerformative() == ACLMessage.QUERY_REF) {
            String content = msg.getContent();
            
            currentObjective.fromString(content);
            rudolph.debug("Petición de objetivo interpretada: " + currentObjective);
        }
        else{
            rudolph.printMessage("Tipo de mensaje de buscador incorrecto. (checkMessage, BHRudolph)");
            try{
                environment.closeRun();
            }
            catch (Exception e){
                rudolph.printMessage("[ERROR]: Error al cerrar la run (cerrada por performativa de buscador->rudolph incorrecta)");
                rudolph.doDelete();
            }
        }
    }
    
    private void checkMessage(ACLMessage msg, String expectedContent){
        
        if (msg.getConversationId().equals(AgentSearcher.CONVERSATION_ID_RUDOLPH) && msg.getPerformative() == ACLMessage.QUERY_REF) {
            String content = msg.getContent();
            
            if(!content.equals(expectedContent)){
                rudolph.printMessage("Contenido del mensaje del buscador incorrecto. Esperaba: " + expectedContent);
                rudolph.printMessage("Contenido encontrado: " + content);
                try{
                    environment.closeRun();
                }
                catch (Exception e){
                    rudolph.printMessage("[ERROR]: Error al cerrar la run (cerrada por performativa de buscador->rudolph incorrecta)");
                    rudolph.doDelete();
                }
            }
        }
        else{
            rudolph.printMessage("Tipo de mensaje de buscador incorrecto. (checkMessage, BHRudolph)");
            try{
                environment.closeRun();
            }
            catch (Exception e){
                rudolph.printMessage("[ERROR]: Error al cerrar la run (cerrada por performativa de buscador->rudolph incorrecta)");
                rudolph.doDelete();
            }
        }
    }
}
