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
        
        checkObjective();
        confirmObjective();
    }
    
    private void checkObjective(){
        ACLMessage request = rudolph.blockingReceive();
        
        
        checkMessage(request);
        
        
        if(this.currentObjective.kind.equals("FIRST")){
            environment.getFirstObjective();
        }
        
        this.currentObjective = environment.getCurrentObjective();
        
        ACLMessage reply = request.createReply();
        reply.setPerformative(ACLMessage.INFORM_REF);
        reply.setContent(this.currentObjective.toString());
        
        rudolph.send(reply);
        
    }
    
    private void confirmObjective(){
        ACLMessage request = rudolph.blockingReceive();
        
        
        checkMessage(request, CONFIRM_REQUEST);
        
        RunStatus successfull = environment.confirmRescue(this.currentObjective.id);
        
        if (successfull == RunStatus.ACTIVE){
            ACLMessage reply = request.createReply();
            reply.setPerformative(ACLMessage.INFORM_REF);
            // El buscador espera esta respuesta antes de pedir el siguiente objetivo.
            rudolph.send(reply);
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
