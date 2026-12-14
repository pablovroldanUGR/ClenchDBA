package Agents;

import api.AgentResponse;
import entorno.Environment;
import entorno.Main;
import jade.core.Agent;
import jade.lang.acl.ACLMessage;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public abstract class BasicAgent extends Agent{
    public AgentResponse AgentData;
    public Environment environment;
    public String name = "[AGENT]";
    
    public void printMessage(String msg) {
        Main.printGUI(name + msg);
    }

    public void debug(String message) {
        String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss.SSS"));
        printMessage("[DEBUG][" + time + "] " + message);
    }

    public void sendWithDebug(ACLMessage message) {
        debugMessage("ENVIO", message);
        send(message);
    }

    public ACLMessage receiveWithDebug(String expectedMessage) {
        // Si no aparece RECIBIDO después de esta línea, seguimos esperando un mensaje.
        debug("ESPERANDO: " + expectedMessage + "; runId="
                + (environment == null ? "sin entorno" : environment.getRunId())
                + "; estado=" + (environment == null ? "sin entorno" : environment.runStatus));
        ACLMessage message = blockingReceive();
        debugMessage("RECIBIDO (" + expectedMessage + ")", message);
        return message;
    }

    private void debugMessage(String event, ACLMessage message) {
        if (message == null) {
            debug(event + ": mensaje null");
            return;
        }
        StringBuilder receivers = new StringBuilder();
        var iterator = message.getAllReceiver();
        while (iterator.hasNext()) {
            if (receivers.length() > 0) {
                receivers.append(", ");
            }
            receivers.append(iterator.next());
        }
        debug(event + ": performativa=" + ACLMessage.getPerformative(message.getPerformative())
                + "; emisor=" + message.getSender() + "; destinatarios=[" + receivers + "]"
                + "; conversacion=" + message.getConversationId()
                + "; contenido=" + message.getContent());
    }
    
    @Override
    protected void takeDown(){
        
        try{
            Main.printGUI(this.name + " Finalizado. Estado: " + this.environment.runStatus);
        }
        catch (Exception e){
            Main.printGUI(this.name + "[ERROR]: No se pudo cerrar la run: " + e.getMessage());
        }
    }
}
