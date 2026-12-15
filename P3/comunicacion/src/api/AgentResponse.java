/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package api;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import entorno.Main;
import java.util.ArrayList;


/**
 * Clase para representar la respuesta de DBA_LAB con la info de un agente
 */
public class AgentResponse {
    public String roleCode;
    public int agentID;
    public boolean isDefault;
    public ArrayList<String> actionCodes;
    public ArrayList<String> sensorCodes;
    
    public AgentResponse(String roleCode){
        this.roleCode = roleCode;
        this.actionCodes = new ArrayList<>();
        this.sensorCodes = new ArrayList<>();
        this.isDefault = false;
        agentID = -1;
    }
    
    public AgentResponse(String roleCode, String json){
        this(roleCode);
        
        this.update(json);
    }
    
    private void update(String jsonResponse) {
        if (jsonResponse == null || jsonResponse.isBlank()) {
            return;
        }

        try {
            JsonObject json = JsonParser.parseString(jsonResponse).getAsJsonObject();

            // Comprobamos que exista el vector "agents" y que sea un JsonArray válido
            if (json.has("agents") && !json.get("agents").isJsonNull() && json.get("agents").isJsonArray()) {
                JsonArray agentsArray = json.getAsJsonArray("agents");
                
                for (JsonElement agentElement : agentsArray){
                    if (!agentElement.isJsonNull() && agentElement.isJsonObject()) {
                        JsonObject agentNode = agentElement.getAsJsonObject();
                        
                        if(agentNode.has("roleCode") && !agentNode.get("roleCode").isJsonNull() && agentNode.get("roleCode").getAsString().equals(this.roleCode)){
                            if (agentNode.has("agentTypeId") && !agentNode.get("agentTypeId").isJsonNull()) {
                                this.agentID = agentNode.get("agentTypeId").getAsInt();
                            }

                            if (agentNode.has("isDefault") && !agentNode.get("isDefault").isJsonNull()) {
                                this.isDefault = agentNode.get("isDefault").getAsBoolean();
                            }

                            if (agentNode.has("actionCodes") && !agentNode.get("actionCodes").isJsonNull() && agentNode.get("actionCodes").isJsonArray()) {
                                JsonArray actionsArray = agentNode.getAsJsonArray("actionCodes");
                                for (JsonElement actionElem : actionsArray) {
                                    if (!actionElem.isJsonNull()) {
                                        this.actionCodes.add(actionElem.getAsString());
                                    }
                                }
                            }

                            if (agentNode.has("sensorCodes") && !agentNode.get("sensorCodes").isJsonNull() && agentNode.get("sensorCodes").isJsonArray()) {
                                JsonArray sensorsArray = agentNode.getAsJsonArray("sensorCodes");
                                for (JsonElement sensorElem : sensorsArray) {
                                    if (!sensorElem.isJsonNull()) {
                                       this.sensorCodes.add(sensorElem.getAsString());
                                    }
                                }
                            }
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
