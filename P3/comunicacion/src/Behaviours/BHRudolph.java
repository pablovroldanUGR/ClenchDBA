/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Behaviours;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import api.ConexAPI;
import api.ResponseLAB;

/**
 *
 * @author yeray
 */
public class BHRudolph extends CyclicBehaviour{
    
    private final ConexAPI api = new ConexAPI();

    public void action(){
        ACLMessage request = myAgent.blockingReceive(
                MessageTemplate.MatchPerformative(ACLMessage.QUERY_REF));
        
        ACLMessage reply = request.createReply();
        
        try{
            String[] fields = request.getContent().split(";", -1);
            
            if (fields.length < 2) {
                throw new IllegalArgumentException("Petición incompleta");
            }

            int rudolphId = Integer.parseInt(System.getenv("DBA_RUDOLPH_TYPE_ID"));
            int runId = Integer.parseInt(fields[1]);
            
            switch(fields[0]){
                case "OBJETIVO" -> {
                    ResponseLAB target = api.getSensor(
                            runId, "grid.rescue.objective", rudolphId);
                    
                    if(target == null || target.value == null || target.value.size() < 2){
                        reply.setPerformative(ACLMessage.FAILURE);
                        reply.setContent("No se puede consultar el objetivo");
                    }
                    else{
                        reply.setPerformative(ACLMessage.INFORM_REF);
                        
                        int row = Integer.parseInt(target.value.get(1).getSecond()) + 1;
                        int col = Integer.parseInt(target.value.get(0).getSecond()) + 1;
                        
                        String type;
                        
                        if("CABIN".equalsIgnoreCase(target.objectivePhase))
                            type = "CABANIA";
                        else
                            type = "OBJETIVO";
                        
                        reply.setContent(type + ";" + row + ";" + col);
                    }
                }
                
                case "ALCANZADO" -> {
                    if (fields.length < 5) {
                        throw new IllegalArgumentException(
                                "Formato: ALCANZADO;runId;fila;columna;objectiveId[;kind]");
                    }

                    int row = Integer.parseInt(fields[2]);
                    int col = Integer.parseInt(fields[3]);
                    int objectiveId = Integer.parseInt(fields[4]);
                    String kind;
                    
                    if(fields.length > 5 && !fields[5].isBlank())
                        kind = fields[5];
                    else
                        kind = null;

                    ResponseLAB result = api.executeAction(
                            runId,
                            rudolphId,
                            "CONFIRM",
                            kind,
                            objectiveId
                    );

                    if (result == null) {
                        reply.setPerformative(ACLMessage.FAILURE);
                        reply.setContent("No se pudo confirmar la recogida");
                    } else {
                        boolean confirmed = "APPLIED".equalsIgnoreCase(result.actionStatus)
                                && result.runStatus == common.RunStatus.ACTIVE;
                        reply.setPerformative(ACLMessage.INFORM_REF);
                        reply.setContent("ALCANZADO;" + confirmed + ";"
                                + result.reasonCodeAction);
                    }
                }
                
                default -> {
                    reply.setPerformative(ACLMessage.NOT_UNDERSTOOD);
                    reply.setContent("Operación desconocida");
                }
            }
        }catch (Exception e) {
            reply.setPerformative(ACLMessage.FAILURE);
            reply.setContent("Error procesando la petición: " + e.getMessage());
        }
        
        myAgent.send(reply);
    }
}
