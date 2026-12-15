package api;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import common.RunStatus;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import common.Pair;
import entorno.Main;

// Importante cargar datos nuevos al hacer una acción.
public class ResponseLAB {
    // Respuesta de DBA_LAB a sensores
    public String sensorId;
    public Map<String, String> value;
    
    // Respuesta de DBA_LAB a acciones
    public int actionId;
    public String actionStatus;
    public String reasonCodeAction;
    public String inputActionCode;
    
    // Respuesta de control de DBA_LAB
    public int runId;
    public RunStatus runStatus;
    public Boolean isAlive;
    public String objectivePhase;
    public int remainingObjectives;
    public String reasonCode;
    
    // Datos de los agentes
    public HashMap<String, AgentResponse> agents;
    
    public ResponseLAB(){
        // Sensores
        this.sensorId = "";
        this.value = new HashMap<>();
        
        // Acciones
        this.actionId = -1;
        this.actionStatus = "";
        this.reasonCodeAction = "";
        this.inputActionCode = null;
        
        // Control
        this.runId = -1;
        this.runStatus = null;
        this.isAlive = false;
        this.objectivePhase = "";
        this.remainingObjectives = -1;
        this.reasonCode = "";
        
        // Agentes
        this.agents = new HashMap<>();
    }
     
    public ResponseLAB(String response){
        this();
        update(response);
    }
            
            
    // Actualiza el control y devuelve el JSON con los datos particulares del problema.
    public void update(String jsonResponse) {
        if (jsonResponse == null || jsonResponse.isBlank()) {
            return;
        }

        try {
            JsonObject json = JsonParser.parseString(jsonResponse).getAsJsonObject();
            JsonObject controlNode;
            
            // SECCIÓN DE CONTROL (raíz o dentro de "control")
            if (json.has("control") && !json.get("control").isJsonNull()) {
                controlNode = json.getAsJsonObject("control");
            } else {
                controlNode = json;
            }
            
            if (controlNode.has("runId") && !controlNode.get("runId").isJsonNull()) {
                this.runId = controlNode.get("runId").getAsInt();
            }

            if (controlNode.has("runStatus") && !controlNode.get("runStatus").isJsonNull()) {
                this.runStatus = RunStatus.valueOf(controlNode.get("runStatus").getAsString());
            }

            if (controlNode.has("isAlive") && !controlNode.get("isAlive").isJsonNull()) {
                this.isAlive = controlNode.get("isAlive").getAsBoolean();
            }

            if (controlNode.has("objectivePhase") && !controlNode.get("objectivePhase").isJsonNull()) {
                this.objectivePhase = controlNode.get("objectivePhase").getAsString();
            } else {
                this.objectivePhase = null;
            }

            if (controlNode.has("remainingObjectives") && !controlNode.get("remainingObjectives").isJsonNull()) {
                this.remainingObjectives = controlNode.get("remainingObjectives").getAsInt();
            }

            if (controlNode.has("reasonCode") && !controlNode.get("reasonCode").isJsonNull()) {
                this.reasonCode = controlNode.get("reasonCode").getAsString();
            } else {
                this.reasonCode = null;
            }
            
            // SECCIÓN DE SENSORES ("sensorId" y objeto "value")
            if (json.has("sensorId") && !json.get("sensorId").isJsonNull()) {
                this.sensorId = json.get("sensorId").getAsString();
            }
            
            if (json.has("value") && !json.get("value").isJsonNull()) {
                controlNode = json.getAsJsonObject("value");
                this.value.clear();
                String valStr = "";
                    for (String key : controlNode.keySet()) {
                        if(controlNode.get(key).isJsonNull()){
                            valStr = null;
                        } else{
                            valStr = controlNode.get(key).getAsString();
                        }
                        this.value.put(key, valStr);
                    }
            }
            
            // SECCIÓN DE ACCIONES ("actionId", "actionStatus", "reasonCodeAction")
            if (json.has("actionId") && !json.get("actionId").isJsonNull()) {
                this.actionId = json.get("actionId").getAsInt();
            }
            
            if (json.has("actionStatus") && !json.get("actionStatus").isJsonNull()) {
                this.actionStatus = json.get("actionStatus").getAsString();
            }

            if (json.has("input") && json.get("input").isJsonObject()) {
                JsonObject input = json.getAsJsonObject("input");
                if (input.has("actionCode") && !input.get("actionCode").isJsonNull()) {
                    this.inputActionCode = input.get("actionCode").getAsString();
                }
            }
            
            if (json.has("reasonCode") && !json.get("reasonCode").isJsonNull()) {
                this.reasonCodeAction = json.get("reasonCode").getAsString();
            }

        } catch (Exception e) {
            Main.printConsole("[API][ERROR] No se pudo interpretar la respuesta: " + e.getMessage());
            return;
        }
    }
    
    /**
     * Función para formatear los datos de los agentes
     */
    public void updateAgents(String jsonResponse){
        if (jsonResponse == null || jsonResponse.isBlank()) {
            return;
        }

        try {
            JsonObject json = JsonParser.parseString(jsonResponse).getAsJsonObject();

            // Comprobamos que exista el vector "agents" y que sea un JsonArray válido
            if (json.has("agents") && !json.get("agents").isJsonNull() && json.get("agents").isJsonArray()) {
                JsonArray agentsArray = json.getAsJsonArray("agents");
                String currentRoleCode = "";
                
                this.agents.clear();
                for (JsonElement agentElement : agentsArray){
                    currentRoleCode = "";
                    
                    if (!agentElement.isJsonNull() && agentElement.isJsonObject()) {
                        JsonObject agentNode = agentElement.getAsJsonObject();
                        
                        if(agentNode.has("roleCode") && !agentNode.get("roleCode").isJsonNull()){
                            currentRoleCode = agentNode.get("roleCode").getAsString();
                            
                            this.agents.put(currentRoleCode, new AgentResponse(currentRoleCode, jsonResponse));
                        }
                    }
                }
            }

        } catch (Exception e) {
            Main.printConsole("[API][ERROR] No se pudo interpretar la respuesta: " + e.getMessage());
            return;
        }
    }
}
