/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Behaviours;
import common.Pair;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import api.ConexAPI;
import api.ResponseLAB;
import jade.tools.introspector.gui.MyDialog;

/**
 *
 * @author yeray
 */
public class BHRudolph extends CyclicBehaviour{
    
    
    private final ConexAPI api = new ConexAPI();
    private Pair objPos = new Pair(-1,-1);
    
    public void action(){
        ACLMessage request = myAgent.blockingReceive(MessageTemplate.
                MatchPerformative(ACLMessage.QUERY_REF));
        
        if (request == null){
            block();
            return;
        }
        
        ACLMessage reply = request.createReply();
        
        try{
            String[] fields = request.getContent().split(";");
            int runId = Integer.parseInt(fields[1]);
            
            switch(fields[0]){
                case "OBJETIVO" -> {
                    ResponseLAB target = api.getSensor(runId, "grid.target");
                    
                    if(target == null || target.value == null || target.value.size() < 2){
                        reply.setPerformative(ACLMessage.FAILURE);
                        reply.setContent("No se puede consultar el objetivo");
                    }
                    else{
                        reply.setPerformative(ACLMessage.INFORM_REF);
                        
                        int row = Integer.parseInt(target.value.get(1).getSecond()) + 1;
                        int col = Integer.parseInt(target.value.get(0).getSecond()) + 1;
                        
                        String tipo;
                        
                        if(target.remainingObjectives == 0)
                            tipo = "CABANIA";
                        else
                            tipo = "OBJETIVO";
                        
                        reply.setContent(tipo + ";" + row + ";" + col);
                    }
                }
                
                case "ALCANZADO" -> {
                    int row = Integer.parseInt(fields[2]);
                    int col = Integer.parseInt(fields[3]);
                    
                    boolean confirmed = false;
                    
                    //boolean confirmed = llamadaAPI ---> Descomentar y completar cuando se haga
                    
                    reply.setPerformative(ACLMessage.INFORM_REF);
                    reply.setContent("ALCANZADO;" + confirmed);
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
    
    
    //private boolean confirmArrival(int runId, int row, int col){}
    
}
